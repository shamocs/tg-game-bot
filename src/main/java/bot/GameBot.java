package bot;

import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMediaGroup;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.send.SendPhoto;
import org.telegram.telegrambots.meta.api.objects.InputFile;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.media.InputMedia;
import org.telegram.telegrambots.meta.api.objects.media.InputMediaPhoto;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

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

    /**
     * Отправляет ответ с вложениями: сначала медиа, затем текст.
     * Текст уходит отдельным сообщением, чтобы не упираться в лимит подписи 1024 символа.
     */
    public void send(long chatId, BotReply reply) {
        if (reply == null) {
            return;
        }
        List<BotAttachment> attachments = reply.attachments();
        if (attachments.isEmpty()) {
            if (reply.text() != null && !reply.text().isBlank()) {
                sendText(chatId, reply.text(), reply.keyboard());
            }
            return;
        }

        sendAttachments(chatId, attachments);

        if (reply.text() != null && !reply.text().isBlank()) {
            sendText(chatId, reply.text(), reply.keyboard());
        }
    }

    private void sendAttachments(long chatId, List<BotAttachment> attachments) {
        if (attachments.size() == 1) {
            sendPhoto(chatId, attachments.get(0));
            return;
        }
        // Альбом умеет только ссылки. Байты отправляем по одному.
        if (attachments.stream().allMatch(a -> a.kind() == BotAttachment.Kind.URL)) {
            for (int from = 0; from < attachments.size(); from += 10) {
                int to = Math.min(from + 10, attachments.size());
                List<BotAttachment> chunk = attachments.subList(from, to);
                if (chunk.size() == 1) {
                    sendPhoto(chatId, chunk.get(0));
                } else {
                    sendAlbum(chatId, chunk);
                }
            }
            return;
        }
        for (BotAttachment attachment : attachments) {
            sendPhoto(chatId, attachment);
        }
    }

    private void sendPhoto(long chatId, BotAttachment attachment) {
        InputFile file = attachment.kind() == BotAttachment.Kind.URL
                ? new InputFile(attachment.url())
                : new InputFile(new ByteArrayInputStream(attachment.bytes()), "image.png");
        SendPhoto photo = new SendPhoto(String.valueOf(chatId), file);
        if (attachment.caption() != null && !attachment.caption().isBlank()) {
            photo.setCaption(attachment.caption());
        }
        System.out.println("[" + chatId + "] отправлено фото: " + attachment.kind());
        try {
            execute(photo);
        } catch (TelegramApiException e) {
            System.err.println("Ошибка отправки фото: " + e.getMessage());
        }
    }

    private void sendAlbum(long chatId, List<BotAttachment> attachments) {
        List<InputMedia> media = new ArrayList<>();
        for (BotAttachment attachment : attachments) {
            InputMediaPhoto photo = new InputMediaPhoto(attachment.url());
            if (attachment.caption() != null && !attachment.caption().isBlank()) {
                photo.setCaption(attachment.caption());
            }
            media.add(photo);
        }
        SendMediaGroup group = new SendMediaGroup(String.valueOf(chatId), media);
        System.out.println("[" + chatId + "] отправлен альбом: " + media.size());
        try {
            execute(group);
        } catch (TelegramApiException e) {
            System.err.println("Ошибка отправки альбома: " + e.getMessage());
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