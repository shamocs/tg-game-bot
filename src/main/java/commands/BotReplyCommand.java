package commands;

import bot.BotReply;

/**
 * Команда, которая умеет вернуть не только текст, но и вложения.
 */
public interface BotReplyCommand extends Command {

    BotReply reply(long chatId, String arg);
}
