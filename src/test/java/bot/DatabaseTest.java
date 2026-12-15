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
import java.util.Map;

import stats.StatLine;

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

    // проверяет, что после роста побед игрок поднимается на первое место и получает пометку (ты)
    @Test
    void getTopTextReflectsStateChangeAndReordersLeaders() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        // первый запрос: лидирует игрок 222, запросивший 111 — второй
        // второй запрос: 111 отыграл три победы и вышел на первое место
        when(resultSet.next()).thenReturn(true, true, false, true, true, false);
        when(resultSet.getLong("chat_id")).thenReturn(222L, 111L, 111L, 222L);
        when(resultSet.getInt("wins")).thenReturn(5, 3, 6, 5);
        when(resultSet.getInt("games_played")).thenReturn(6, 4, 7, 6);

        String before = db.getTopText(111L, 10);
        String after = db.getTopText(111L, 10);

        assertTrue(before.contains("1. Игрок #1 — 5 побед (6 игр)\n"));
        assertTrue(before.contains("2. Игрок #2 — 3 победы (4 игры) (ты)"));
        assertTrue(after.contains("1. Игрок #1 — 6 побед (7 игр) (ты)"));
        assertTrue(after.contains("2. Игрок #2 — 5 побед (6 игр)"));
        assertFalse(after.contains("2. Игрок #2 — 5 побед (6 игр) (ты)"));
        assertTrue(after.indexOf("6 побед") < after.indexOf("5 побед"));
        assertFalse(after.contains("222"));
        assertFalse(after.contains("111"));
    }

    // проверяет, что изменившиеся победы и игры попадают в вывод без смены порядка
    @Test
    void getTopTextShowsUpdatedNumbersWithoutOrderChange() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, true, false, true, true, false);
        when(resultSet.getLong("chat_id")).thenReturn(111L, 222L, 111L, 222L);
        when(resultSet.getInt("wins")).thenReturn(3, 2, 4, 2);
        when(resultSet.getInt("games_played")).thenReturn(4, 3, 5, 4);

        String before = db.getTopText(111L, 10);
        String after = db.getTopText(111L, 10);

        assertTrue(before.contains("1. Игрок #1 — 3 победы (4 игры) (ты)"));
        assertTrue(before.contains("2. Игрок #2 — 2 победы (3 игры)"));
        assertTrue(after.contains("1. Игрок #1 — 4 победы (5 игр) (ты)"));
        assertTrue(after.contains("2. Игрок #2 — 2 победы (4 игры)"));
        assertFalse(after.contains("3 победы (4 игры)"));
        assertFalse(after.contains("2 победы (3 игры)"));
        assertTrue(after.indexOf("4 победы") < after.indexOf("2 победы"));
    }

    // проверяет, что пометка (ты) переезжает вместе с игроком при смене лидера
    @Test
    void getTopTextKeepsRequesterMarkerWhenLeaderChanges() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, true, false, true, true, false);
        when(resultSet.getLong("chat_id")).thenReturn(111L, 222L, 222L, 111L);
        when(resultSet.getInt("wins")).thenReturn(7, 5, 8, 7);
        when(resultSet.getInt("games_played")).thenReturn(8, 6, 9, 8);

        String before = db.getTopText(111L, 10);
        String after = db.getTopText(111L, 10);

        assertTrue(before.contains("1. Игрок #1 — 7 побед (8 игр) (ты)\n"));
        assertFalse(before.contains("2. Игрок #2 — 5 побед (6 игр) (ты)"));
        assertTrue(after.contains("1. Игрок #1 — 8 побед (9 игр)\n"));
        assertFalse(after.contains("1. Игрок #1 — 8 побед (9 игр) (ты)"));
        assertTrue(after.contains("2. Игрок #2 — 7 побед (8 игр) (ты)"));
    }

    // проверяет, что getStats отдаёт сырые цифры для графика
    @Test
    void getStatsReturnsRawNumbers() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(resultSet.next()).thenReturn(true, false);
        when(resultSet.getString("game_id")).thenReturn("blackjack");
        when(resultSet.getInt("wins")).thenReturn(4);
        when(resultSet.getInt("losses")).thenReturn(2);
        when(resultSet.getInt("draws")).thenReturn(1);

        Map<String, StatLine> stats = db.getStats(111L);

        assertEquals(1, stats.size());
        assertEquals(new StatLine(4, 2, 1), stats.get("blackjack"));
    }

    // проверяет, что ошибка чтения статистики даёт пустую карту
    @Test
    void getStatsReturnsEmptyMapOnError() throws SQLException {
        Database db = createDatabaseWithMockedConnection();
        when(connection.prepareStatement(anyString())).thenThrow(new SQLException("DB down"));

        Map<String, StatLine> stats = db.getStats(111L);

        assertTrue(stats.isEmpty());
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
