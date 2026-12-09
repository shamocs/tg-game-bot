package commands;

import bot.Database;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("TopCommand: имя, справка, делегирование в БД")
class TopCommandTest {

    private static final long USER_ID = 111L;

    private Database database;
    private TopCommand top;

    @BeforeEach
    void setUp() {
        database = mock(Database.class);
        top = new TopCommand(database);
    }

    @Test
    @DisplayName("getName возвращает /top")
    void nameIsTop() {
        assertEquals("/top", top.getName());
    }

    @Test
    @DisplayName("getHelp не пустой и упоминает таблицу лидеров")
    void helpMentionsLeaderboard() {
        String help = top.getHelp();

        assertNotNull(help);
        assertFalse(help.isBlank());
        assertTrue(help.toLowerCase().contains("лидер"));
    }

    @Test
    @DisplayName("execute передаёт chatId и лимит 10 в Database.getTopText")
    void executeDelegatesToDatabase() {
        when(database.getTopText(USER_ID, TopCommand.DEFAULT_LIMIT)).thenReturn("leaderboard");

        String result = top.execute(USER_ID, "");

        assertEquals("leaderboard", result);
        verify(database).getTopText(USER_ID, TopCommand.DEFAULT_LIMIT);
    }

    @Test
    @DisplayName("execute передаёт именно chatId запросившего пользователя")
    void executePassesRequesterChatId() {
        when(database.getTopText(222L, TopCommand.DEFAULT_LIMIT)).thenReturn("leaderboard");

        top.execute(222L, "");

        verify(database).getTopText(222L, TopCommand.DEFAULT_LIMIT);
    }

    @Test
    @DisplayName("Аргумент /top игнорируется — лимит всегда 10")
    void argumentIsIgnored() {
        when(database.getTopText(USER_ID, TopCommand.DEFAULT_LIMIT)).thenReturn("leaderboard");

        String result = top.execute(USER_ID, "5");

        assertEquals("leaderboard", result);
        verify(database).getTopText(USER_ID, TopCommand.DEFAULT_LIMIT);
    }

    @Test
    @DisplayName("execute возвращает fallback-текст из Database как есть")
    void executeReturnsDatabaseFallback() {
        String fallback = "Не удалось загрузить таблицу лидеров.";
        when(database.getTopText(USER_ID, TopCommand.DEFAULT_LIMIT)).thenReturn(fallback);

        assertEquals(fallback, top.execute(USER_ID, ""));
    }

    @Test
    @DisplayName("Повторный execute возвращает обновлённый топ после изменения состояния")
    void executeReturnsUpdatedLeaderboardAfterStateChange() {
        String before = "🏆 Таблица лидеров (топ-10):\n\n"
                + "1. Игрок #1 — 5 побед (6 игр)\n"
                + "2. Игрок #2 — 3 победы (4 игры) (ты)\n";
        String after = "🏆 Таблица лидеров (топ-10):\n\n"
                + "1. Игрок #1 — 6 побед (7 игр) (ты)\n"
                + "2. Игрок #2 — 5 побед (6 игр)\n";
        when(database.getTopText(USER_ID, TopCommand.DEFAULT_LIMIT)).thenReturn(before, after);

        String first = top.execute(USER_ID, "");
        String second = top.execute(USER_ID, "");

        assertEquals(before, first);
        assertEquals(after, second);
        assertNotEquals(first, second);
        assertTrue(second.indexOf("6 побед") < second.indexOf("5 побед"));
        assertTrue(second.contains("(ты)"));
        verify(database, times(2)).getTopText(USER_ID, TopCommand.DEFAULT_LIMIT);
    }

    @Test
    @DisplayName("После изменения состояния запрос идёт от имени того же пользователя")
    void repeatedExecuteKeepsRequesterChatId() {
        when(database.getTopText(USER_ID, TopCommand.DEFAULT_LIMIT))
                .thenReturn("до изменения", "после изменения");

        top.execute(USER_ID, "");
        String updated = top.execute(USER_ID, "");

        assertEquals("после изменения", updated);
        verify(database, times(2)).getTopText(USER_ID, TopCommand.DEFAULT_LIMIT);
    }

    @Test
    @DisplayName("Лимит по умолчанию — 10")
    void defaultLimitIsTen() {
        assertEquals(10, TopCommand.DEFAULT_LIMIT);
    }
}
