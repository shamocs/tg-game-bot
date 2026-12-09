package commands;

import botservices.OutgoingMessage;
import botservices.RoomService;

import java.util.List;

/** /begin — начать партию в комнате (только хозяин). */
public class BeginRoomCommand implements RoomAwareCommand {

    private final RoomService roomService;

    public BeginRoomCommand(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public String getName() {
        return "/begin";
    }

    @Override
    public String getHelp() {
        return "🎮 *Начать игру:* /begin\nТолько хозяин комнаты и минимум 2 игрока.";
    }

    @Override
    public List<OutgoingMessage> run(long chatId, String arg, String displayName) {
        return roomService.begin(chatId);
    }

    @Override
    public String execute(long chatId, String arg) {
        List<OutgoingMessage> out = run(chatId, arg, "Игрок");
        return out.isEmpty() ? "" : out.get(0).text();
    }
}
