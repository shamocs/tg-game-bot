package bot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BotReply: текст, вложения, клавиатура")
class BotReplyTest {

    @Test
    @DisplayName("text создаёт ответ без вложений")
    void textHasNoAttachments() {
        BotReply reply = BotReply.text("привет");

        assertEquals("привет", reply.text());
        assertTrue(reply.attachments().isEmpty());
        assertFalse(reply.hasAttachments());
        assertNull(reply.keyboard());
    }

    @Test
    @DisplayName("null-вложения превращаются в пустой список")
    void nullAttachmentsBecomeEmpty() {
        BotReply reply = new BotReply("текст", null, null);

        assertNotNull(reply.attachments());
        assertTrue(reply.attachments().isEmpty());
    }

    @Test
    @DisplayName("Вложения сохраняются в порядке добавления")
    void keepsAttachmentOrder() {
        BotAttachment first = BotAttachment.imageUrl("https://a");
        BotAttachment second = BotAttachment.imageUrl("https://b");

        BotReply reply = BotReply.of("карты", List.of(first, second));

        assertEquals(List.of(first, second), reply.attachments());
        assertTrue(reply.hasAttachments());
    }

    @Test
    @DisplayName("Список вложений нельзя изменить снаружи")
    void attachmentsAreImmutable() {
        List<BotAttachment> source = new ArrayList<>();
        source.add(BotAttachment.imageUrl("https://a"));

        BotReply reply = BotReply.of("текст", source);
        source.add(BotAttachment.imageUrl("https://b"));

        assertEquals(1, reply.attachments().size());
        assertThrows(UnsupportedOperationException.class,
                () -> reply.attachments().add(BotAttachment.imageUrl("https://c")));
    }

    @Test
    @DisplayName("withKeyboard добавляет клавиатуру, не теряя вложения")
    void withKeyboardKeepsAttachments() {
        BotAttachment attachment = BotAttachment.imageUrl("https://a");
        InlineKeyboardMarkup keyboard = new InlineKeyboardMarkup();

        BotReply reply = BotReply.of("текст", List.of(attachment)).withKeyboard(keyboard);

        assertEquals("текст", reply.text());
        assertEquals(List.of(attachment), reply.attachments());
        assertSame(keyboard, reply.keyboard());
    }
}
