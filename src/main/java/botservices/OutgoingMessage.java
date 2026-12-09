package botservices;

/**
 * Одно исходящее сообщение: кому и что отправить.
 * Позволяет сервисам вернуть несколько сообщений разным игрокам,
 * не зная ничего про Telegram.
 *
 * @param moveKeyboard true — к сообщению нужно прикрепить клавиатуру хода
 *                     (игрок сейчас ходит)
 */
public record OutgoingMessage(long chatId, String text, boolean moveKeyboard) {

    public OutgoingMessage(long chatId, String text) {
        this(chatId, text, false);
    }
}