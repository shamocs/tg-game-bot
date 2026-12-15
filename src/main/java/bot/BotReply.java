package bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.util.List;

/**
 * Ответ бота: текст, вложения и клавиатура.
 * Заменяет собой простую строку там, где нужны картинки.
 */
public record BotReply(
        String text,
        List<BotAttachment> attachments,
        InlineKeyboardMarkup keyboard
) {
    public BotReply {
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }

    public static BotReply text(String text) {
        return new BotReply(text, List.of(), null);
    }

    public static BotReply of(String text, List<BotAttachment> attachments) {
        return new BotReply(text, attachments, null);
    }

    public BotReply withKeyboard(InlineKeyboardMarkup keyboard) {
        return new BotReply(text, attachments, keyboard);
    }

    public boolean hasAttachments() {
        return !attachments.isEmpty();
    }
}
