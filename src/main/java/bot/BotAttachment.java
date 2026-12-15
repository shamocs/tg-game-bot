package bot;

/**
 * Вложение к сообщению: картинка по URL или готовые байты.
 */
public record BotAttachment(Kind kind, String url, byte[] bytes, String caption) {

    public enum Kind { URL, BYTES }

    public BotAttachment {
        if (kind == null) {
            throw new IllegalArgumentException("kind must not be null");
        }
        if (kind == Kind.URL && (url == null || url.isBlank())) {
            throw new IllegalArgumentException("URL attachment requires url");
        }
        if (kind == Kind.BYTES && (bytes == null || bytes.length == 0)) {
            throw new IllegalArgumentException("BYTES attachment requires bytes");
        }
    }

    /** Картинка по ссылке; Telegram скачает её сам. */
    public static BotAttachment imageUrl(String url) {
        return new BotAttachment(Kind.URL, url, null, null);
    }

    /** Картинка по ссылке с подписью. */
    public static BotAttachment imageUrl(String url, String caption) {
        return new BotAttachment(Kind.URL, url, null, caption);
    }

    /** Готовая картинка, например отрендеренный график. */
    public static BotAttachment imageBytes(byte[] bytes, String caption) {
        return new BotAttachment(Kind.BYTES, null, bytes, caption);
    }

    public BotAttachment withCaption(String caption) {
        return new BotAttachment(kind, url, bytes, caption);
    }
}
