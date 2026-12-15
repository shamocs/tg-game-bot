package commands;

import bot.BotAttachment;
import bot.BotReply;
import bot.Database;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import stats.StatLine;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@DisplayName("StatsCommand: текст и график")
class StatsCommandTest {

    private static final long USER = 111L;

    private Database database;
    private StatsCommand command;

    @BeforeEach
    void setUp() {
        database = mock(Database.class);
        command = new StatsCommand(database);
    }

    @Test
    @DisplayName("Имя команды — /stats")
    void nameIsStats() {
        assertEquals("/stats", command.getName());
    }

    @Test
    @DisplayName("Без данных график не строится")
    void noChartWithoutStats() {
        when(database.getStatsText(USER)).thenReturn("Статистики пока нет");
        when(database.getStats(USER)).thenReturn(Map.of());

        BotReply reply = command.reply(USER, "");

        assertEquals("Статистики пока нет", reply.text());
        assertFalse(reply.hasAttachments());
    }

    @Test
    @DisplayName("С данными приходит PNG-график")
    void chartIsAttached() {
        when(database.getStatsText(USER)).thenReturn("Всего: 7 игр");
        when(database.getStats(USER)).thenReturn(Map.of("blackjack", new StatLine(4, 2, 1)));

        BotReply reply = command.reply(USER, "");

        assertEquals("Всего: 7 игр", reply.text());
        assertEquals(1, reply.attachments().size());
        BotAttachment chart = reply.attachments().get(0);
        assertEquals(BotAttachment.Kind.BYTES, chart.kind());
        assertTrue(chart.bytes().length > 0, "PNG не должен быть пустым");
    }

    @Test
    @DisplayName("execute возвращает текст, не ломая график")
    void executeReturnsText() {
        when(database.getStatsText(USER)).thenReturn("Всего: 7 игр");
        when(database.getStats(USER)).thenReturn(Map.of("blackjack", new StatLine(4, 2, 1)));

        assertEquals("Всего: 7 игр", command.execute(USER, ""));
    }
}
