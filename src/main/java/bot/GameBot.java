package bot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

public class GameBot extends TelegramLongPollingBot {
    private final CommandHandler handler = new CommandHandler(this);

    @Override
    public String getBotUsername() {
        return "MMgames26_bot";
    }

    @Override
    public String getBotToken() {
        return System.getenv("BOT_TOKEN");
    }

    @Override
    public void onUpdateReceived(Update update) {
        handler.handle(update);
    }

    public void sendText(long chatId, String text) {
        sendText(chatId, text, null);
    }

    public void sendText(long chatId, String text, InlineKeyboardMarkup markup) {
        SendMessage message = new SendMessage(String.valueOf(chatId), text);
        if (markup != null) {
            message.setReplyMarkup(markup);
        }
        System.out.println("[" + chatId + "] отправлено: " + message.getText());
        try {
            execute(message);
        } catch (TelegramApiException e) {
            System.err.println("Ошибка отправки сообщения: " + e.getMessage());
        }
    }

    public void answerCallback(String callbackId) {
        AnswerCallbackQuery answer = new AnswerCallbackQuery(callbackId);
        try {
            execute(answer);
        } catch (TelegramApiException e) {
            System.err.println(e.getMessage());
        }
    }
}