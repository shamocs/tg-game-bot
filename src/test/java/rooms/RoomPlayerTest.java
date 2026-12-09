package rooms;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RoomPlayer: имя, идентификатор, флаг активности")
class RoomPlayerTest {

    private static final long CHAT_ID = 111L;
    private static final Instant JOINED_AT = Instant.parse("2026-12-09T12:00:00Z");

    // проверяет, что обычное имя сохраняется и обрезаются пробелы
    @Test
    void keepsNameAndTrimsSpaces() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "  Егор  ", JOINED_AT);

        assertEquals("Егор", player.displayName());
    }

    // проверяет, что null заменяется на "Игрок" и не роняет конструктор
    @Test
    void replacesNullName() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, null, JOINED_AT);

        assertEquals("Игрок", player.displayName());
    }

    // проверяет, что пустая строка заменяется на "Игрок"
    @Test
    void replacesEmptyName() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "", JOINED_AT);

        assertEquals("Игрок", player.displayName());
    }

    // проверяет, что строка из пробелов заменяется на "Игрок"
    @Test
    void replacesBlankName() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "     ", JOINED_AT);

        assertEquals("Игрок", player.displayName());
    }

    // проверяет сохранение идентификатора и времени входа
    @Test
    void keepsChatIdAndJoinedAt() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "Данил", JOINED_AT);

        assertEquals(CHAT_ID, player.chatId());
        assertEquals(JOINED_AT, player.joinedAt());
    }

    // проверяет, что по умолчанию игрок активен
    @Test
    void isActiveByDefault() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "Егор", JOINED_AT);

        assertTrue(player.isActive());
    }

    // проверяет переключение флага активности
    @Test
    void canBeMarkedInactiveAndBack() {
        RoomPlayer player = new RoomPlayer(CHAT_ID, "Егор", JOINED_AT);

        player.setActive(false);
        assertFalse(player.isActive(), "после выхода игрок неактивен");

        player.setActive(true);
        assertTrue(player.isActive(), "флаг можно вернуть обратно");
    }
}
