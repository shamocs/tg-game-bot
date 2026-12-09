package commands;

import botservices.OutgoingMessage;
import botservices.RoomService;

import java.util.List;

/** /leave — выйти из комнаты. */
public class LeaveRoomCommand implements RoomAwareCommand {

    private final RoomService roomService;

    public LeaveRoomCommand(RoomService roomService) {
        this.roomService = roomService;
    }

    @Override
    public String getName() {
        return "/leave";
    }

    @Override
    public String getHelp() {
        return "🎮 *Выйти из комнаты:* /leave\n"
                + "Во время партии выход засчитывается как поражение.";
    }

    @Override
    public List<OutgoingMessage> run(long chatId, String arg, String displayName) {
        return roomService.leave(chatId);
    }

    @Override
    public String execute(long chatId, String arg) {
        List<OutgoingMessage> out = run(chatId, arg, "Игрок");
        return out.isEmpty() ? "" : out.get(0).text();
    }
}
