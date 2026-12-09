package commands;

import botservices.OutgoingMessage;

import java.util.List;

/**
 * Команда комнаты: может вернуть несколько сообщений разным игрокам.
 * CommandHandler рассылает их сам.
 */
public interface RoomAwareCommand extends Command {

    List<OutgoingMessage> run(long chatId, String arg, String displayName);
}
