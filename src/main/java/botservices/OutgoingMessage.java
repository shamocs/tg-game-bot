package botservices;

/**
 * Одно исходящее сообщение: кому и что отправить.
 * Позволяет сервисам вернуть несколько сообщений разным игрокам,
 * не зная ничего про Telegram.
 */
public record OutgoingMessage(long chatId, String text) {}
