package commands;

import botservices.OutgoingMessage;
import botservices.RoomService;

import java.util.List;

/** /room — показать текущую комнату. */
public class RoomInfoCommand implements RoomAwareCommand {

    private final RoomService roomService;

    public RoomInfoCommand(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public String getName() {
        return "/room";
    }

    @Override
    public String getHelp() {
        return "🎮 *Комната:* /room\nПоказывает код, игру, статус и участников.";
    }

    @Override
    public List<OutgoingMessage> run(long chatId, String arg, String displayName) {
        return roomService.info(chatId);
    }

    @Override
    public String execute(long chatId, String arg) {
        List<OutgoingMessage> out = run(chatId, arg, "Игрок");
        return out.isEmpty() ? "" : out.get(0).text();
    }
}
