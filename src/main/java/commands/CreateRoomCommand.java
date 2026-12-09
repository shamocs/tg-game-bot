package commands;

import botservices.OutgoingMessage;
import botservices.RoomService;

import java.util.List;

/** /create [игра] — создать комнату и стать хозяином. */
public class CreateRoomCommand implements RoomAwareCommand {

    private final RoomService roomService;

    public CreateRoomCommand(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public String getName() {
        return "/create";
    }

    @Override
    public String getHelp() {
        return "🎮 *Создать комнату:* /create [игра]\n"
                + "По умолчанию — blackjack. Ты станешь хозяином комнаты.";
    }

    @Override
    public List<OutgoingMessage> run(long chatId, String arg, String displayName) {
        return roomService.create(chatId, displayName, arg);
    }

    @Override
    public String execute(long chatId, String arg) {
        List<OutgoingMessage> out = run(chatId, arg, "Игрок");
        return out.isEmpty() ? "" : out.get(0).text();
    }
}
