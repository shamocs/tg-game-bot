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
    @DisplayName("Лимит по умолчанию — 10")
    void defaultLimitIsTen() {
        assertEquals(10, TopCommand.DEFAULT_LIMIT);
    }
}
