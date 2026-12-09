package botservices;

import rooms.Room;
import rooms.RoomPhase;
import rooms.RoomPlayer;

/**
 * Тексты для комнат. Отдельно от логики — чтобы их было легко менять и тестировать.
 */
public final class RoomTexts {

    private RoomTexts() {}

    /** Лобби: код, игра, участники, подсказки. */
    public static String lobby(Room room) {
        StringBuilder sb = new StringBuilder();
        sb.append("🎮 Комната ").append(room.code()).append("\n");
        sb.append("Игра: ").append(room.gameId()).append("\n");

        if (room.phase() == RoomPhase.PLAYING) {
            sb.append("Статус: партия идёт\n");
        } else if (room.phase() == RoomPhase.FINISHED) {
            sb.append("Статус: партия завершена\n");
        } else {
            sb.append("Статус: ожидание игроков\n");
        }

        sb.append("Игроки (").append(room.activeCount()).append("/").append(4).append("):\n");
        int index = 1;
        for (RoomPlayer player : room.playerList()) {
            if (!player.isActive()) {
                continue;
            }
            sb.append(index++).append(". ").append(player.displayName());
            if (player.chatId() == room.hostId()) {
                sb.append(" 👑");
            }
            sb.append("\n");
        }

        if (room.phase() == RoomPhase.LOBBY) {
            sb.append("\n/begin — начать игру (хозяину)\n");
            sb.append("/join ").append(room.code()).append(" — пригласить друга\n");
        }
        sb.append("/leave — выйти из комнаты");
        return sb.toString();
    }

    public static String lobbyWithKeyboardHint(Room room) {
        return lobby(room);
    }
}
