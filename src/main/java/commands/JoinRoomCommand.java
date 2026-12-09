package commands;

import botservices.OutgoingMessage;
import botservices.RoomService;

import java.util.List;

/** /join КОД — войти в комнату по коду. */
public class JoinRoomCommand implements RoomAwareCommand {

    private final RoomService roomService;

    public JoinRoomCommand(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public String getName() {
        return "/join";
    }

    @Override
    public String getHelp() {
        return "🎮 *Войти в комнату:* /join КОД\n"
                + "Код выдаёт хозяин комнаты. Регистр не важен.";
    }

    @Override
    public List<OutgoingMessage> run(long chatId, String arg, String displayName) {
        return roomService.join(chatId, displayName, arg);
    }

    @Override
    public String execute(long chatId, String arg) {
        List<OutgoingMessage> out = run(chatId, arg, "Игрок");
        return out.isEmpty() ? "" : out.get(0).text();
    }
}
