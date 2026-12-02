package bot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DatabaseTest {

    @Mock
    private Connection connection;

    @Mock
    private Statement statement;

    @Mock
    private PreparedStatement preparedStatement;

    @Mock
    private ResultSet resultSet;

    private Database createDatabaseWithMockedConnection() throws SQLException {
        lenient().when(connection.createStatement()).thenReturn(statement);
        lenient().when(connection.prepareStatement(anyString())).thenReturn(preparedStatement);
        lenient().when(preparedStatement.executeQuery()).thenReturn(resultSet);

        return new Database("jdbc:postgresql://localhost:5432/Database", "postgres", "postgres") {
            @Override
            public Connection getConnection() {
                return connection;
            }
        };
    }

    // проверяет что метод getData создает объект базы
    @Test
    void getDataReturnsDatabaseInstance() {
        Database db = Database.getData();
        assertNotNull(db);
    }

    // проверяет что initTable отправляет sql запрос на создание таблицы
    @Test
    void initTableExecutesCreateTableSql() throws SQLException {
        Database db = createDatabaseWithMockedConnection();

        db.initTable();

        verify(statement).execute(argThat(sql ->
                sql != null && sql.contains("CREATE TABLE IF NOT EXISTS player_game_stats")));
    }

    // проверяет что при ошибке sql при создании таблицы летит исключение
    @Test
    void initTableThrowsRuntimeExceptionOnSqlError() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(statement.execute(anyString())).thenThrow(new SQLException("DB down"));

        assertThrows(RuntimeException.class, db::initTable);
    }

    // проверяет запись победы и замену пустого названия игры на unknown
    @Test
    void recordResultWinNormalizesBlankGameId() throws SQLException {
        Database db = createDatabaseWithMockedConnection();

        db.recordResult(111L, "   ", Database.GameResult.WIN);

        verify(preparedStatement).setLong(1, 111L);
        verify(preparedStatement).setString(2, "unknown");
        verify(preparedStatement).setInt(3, 1);
        verify(preparedStatement).setInt(4, 0);
        verify(preparedStatement).setInt(5, 0);
        verify(preparedStatement).executeUpdate();
    }

    // проверяет запись поражения для конкретной игры
    @Test
    void recordResultLossSetsLossFlag() throws SQLException {
        Database db = createDatabaseWithMockedConnection();

        db.recordResult(111L, "blackjack", Database.GameResult.LOSS);

        verify(preparedStatement).setLong(1, 111L);
        verify(preparedStatement).setString(2, "blackjack");
        verify(preparedStatement).setInt(3, 0);
        verify(preparedStatement).setInt(4, 1);
        verify(preparedStatement).setInt(5, 0);
        verify(preparedStatement).executeUpdate();
    }

    // проверяет запись ничьей для конкретной игры
    @Test
    void recordResultDrawSetsDrawFlag() throws SQLException {
        Database db = createDatabaseWithMockedConnection();

        db.recordResult(111L, "ride the bus", Database.GameResult.DRAW);

        verify(preparedStatement).setLong(1, 111L);
        verify(preparedStatement).setString(2, "ride the bus");
        verify(preparedStatement).setInt(3, 0);
        verify(preparedStatement).setInt(4, 0);
        verify(preparedStatement).setInt(5, 1);
        verify(preparedStatement).executeUpdate();
    }

    // проверяет что ошибка записи в базу не роняет программу
    @Test
    void recordResultSwallowsSqlException() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(preparedStatement.executeUpdate()).thenThrow(new SQLException("Write failed"));

        assertDoesNotThrow(() -> db.recordResult(111L, "blackjack", Database.GameResult.WIN));
    }

    // проверяет ответ когда записей в статистике еще нет
    @Test
    void getStatsTextReturnsPromptWhenEmpty() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(false);

        String result = db.getStatsText(111L);

        assertEquals("Статистики пока нет. Сыграй первую партию через /play!", result);
    }

    // проверяет форматирование статистики по играм и общих итогов
    @Test
    void getStatsTextFormatsGamesAndTotals() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getString("game_id")).thenReturn("blackjack");
        when(resultSet.getInt("games_played")).thenReturn(4);
        when(resultSet.getInt("wins")).thenReturn(2);
        when(resultSet.getInt("losses")).thenReturn(1);
        when(resultSet.getInt("draws")).thenReturn(1);

        String result = db.getStatsText(111L);

        assertTrue(result.contains("* blackjack: 4 игр (W: 2 / L: 1 / D: 1)"));
        assertTrue(result.contains("Всего: \n4 игр | Побед: 2 | Поражений: 1 | Ничьих: 1"));
    }

    // проверяет ответ, когда таблица лидеров пуста
    @Test
    void getTopTextReturnsPromptWhenEmpty() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(false);

        String result = db.getTopText(111L, 10);

        assertTrue(result.contains("Пока нет результатов"));
        verify(preparedStatement).setInt(1, 10);
    }

    // проверяет нумерацию, форматирование и пометку текущего игрока
    @Test
    void getTopTextFormatsRowsAndMarksRequester() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, true, false);
        when(resultSet.getLong("chat_id")).thenReturn(111L, 222L);
        when(resultSet.getInt("wins")).thenReturn(5, 3);
        when(resultSet.getInt("games_played")).thenReturn(10, 7);

        String result = db.getTopText(111L, 10);

        assertTrue(result.contains("🏆 Таблица лидеров (топ-10):"));
        assertTrue(result.contains("1. Игрок #1 — 5 побед (10 игр) (ты)"));
        assertTrue(result.contains("2. Игрок #2 — 3 победы (7 игр)"));
        assertFalse(result.contains("2. Игрок #2 — 3 победы (7 игр) (ты)"));
        verify(preparedStatement).setInt(1, 10);
    }

    // проверяет, что запрос агрегирует победы и сортирует по ним
    @Test
    void getTopTextUsesAggregatedOrderedQuery() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(false);

        db.getTopText(111L, 5);

        verify(connection).prepareStatement(argThat(sql ->
                sql != null
                        && sql.contains("GROUP BY chat_id")
                        && sql.contains("SUM(wins)")
                        && sql.contains("ORDER BY SUM(wins) DESC")
                        && sql.contains("LIMIT ?")));
        verify(preparedStatement).setInt(1, 5);
    }

    // проверяет русские формы слов для разных чисел
    @Test
    void getTopTextUsesCorrectPluralForms() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, true, true, false);
        when(resultSet.getLong("chat_id")).thenReturn(111L, 222L, 333L);
        when(resultSet.getInt("wins")).thenReturn(1, 2, 5);
        when(resultSet.getInt("games_played")).thenReturn(1, 2, 11);

        String result = db.getTopText(999L, 10);

        assertTrue(result.contains("1. Игрок #1 — 1 победа (1 игра)"));
        assertTrue(result.contains("2. Игрок #2 — 2 победы (2 игры)"));
        assertTrue(result.contains("3. Игрок #3 — 5 побед (11 игр)"));
        assertFalse(result.contains("(ты)"));
    }

    // проверяет, что ошибка чтения лидерборда не роняет программу
    @Test
    void getTopTextSwallowsSqlException() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(connection.prepareStatement(anyString())).thenThrow(new SQLException("DB down"));

        String result = db.getTopText(111L, 10);

        assertEquals("Не удалось загрузить таблицу лидеров.", result);
    }
}
