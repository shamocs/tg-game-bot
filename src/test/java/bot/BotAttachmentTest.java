package bot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BotAttachment: вложение к сообщению")
class BotAttachmentTest {

    @Test
    @DisplayName("imageUrl создаёт вложение-ссылку")
    void imageUrlCreatesUrlAttachment() {
        BotAttachment attachment = BotAttachment.imageUrl("https://example.com/card.png");

        assertEquals(BotAttachment.Kind.URL, attachment.kind());
        assertEquals("https://example.com/card.png", attachment.url());
        assertNull(attachment.bytes());
    }

    @Test
    @DisplayName("imageBytes создаёт вложение из байтов с подписью")
    void imageBytesCreatesBytesAttachment() {
        byte[] png = {1, 2, 3};

        BotAttachment attachment = BotAttachment.imageBytes(png, "график");

        assertEquals(BotAttachment.Kind.BYTES, attachment.kind());
        assertArrayEquals(png, attachment.bytes());
        assertEquals("график", attachment.caption());
        assertNull(attachment.url());
    }

    @Test
    @DisplayName("URL без ссылки запрещён")
    void urlAttachmentRequiresUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> new BotAttachment(BotAttachment.Kind.URL, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new BotAttachment(BotAttachment.Kind.URL, "  ", null, null));
    }

    @Test
    @DisplayName("BYTES без данных запрещены")
    void bytesAttachmentRequiresData() {
        assertThrows(IllegalArgumentException.class,
                () -> new BotAttachment(BotAttachment.Kind.BYTES, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new BotAttachment(BotAttachment.Kind.BYTES, null, new byte[0], null));
    }

    @Test
    @DisplayName("Тип вложения обязателен")
    void kindIsRequired() {
        assertThrows(IllegalArgumentException.class,
                () -> new BotAttachment(null, "https://x", null, null));
    }
}
