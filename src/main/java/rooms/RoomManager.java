package rooms;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Реестр комнат в памяти.
 * Правила: максимум 4 игрока, одна комната на игрока, TTL 1 час.
 */
public class RoomManager {

    private static final int MAX_PLAYERS = 4;
    private static final Duration TTL = Duration.ofHours(1);

    private final Map<String, Room> roomsByCode = new HashMap<>();
    private final Map<Long, String> codeByPlayer = new HashMap<>();
    private final RoomCodeGenerator codes = new RoomCodeGenerator();

    /**
     * Создаёт комнату и делает игрока хостом.
     * Если игрок уже в комнате — сначала нужно выйти (см. leave).
     */
    public Room create(long hostId, String hostName, String gameId) {
        if (codeByPlayer.containsKey(hostId)) {
            leave(hostId);
        }
        String code = codes.next(roomsByCode.keySet());
        Room room = new Room(code, gameId, hostId, hostName);
        roomsByCode.put(code, room);
        codeByPlayer.put(hostId, code);
        return room;
    }

    /**
     * Вход в комнату по коду.
     * Код регистронезависимый.
     */
    public JoinResult join(String code, long chatId, String displayName) {
        String normalized = normalizeCode(code);
        if (normalized == null || normalized.isEmpty()) {
            return new JoinResult(JoinStatus.NOT_FOUND, null);
        }

        // Игрок уже где-то состоит — вторую комнату не даём.
        Room current = findByPlayer(chatId);
        if (current != null) {
            return new JoinResult(JoinStatus.ALREADY_IN_ROOM, current);
        }

        Room room = roomsByCode.get(normalized);
        if (room == null) {
            return new JoinResult(JoinStatus.NOT_FOUND, null);
        }

        // Комната могла истечь, хотя игрок в ней не состоял.
        if (isExpired(room)) {
            dropRoom(normalized);
            return new JoinResult(JoinStatus.NOT_FOUND, null);
        }

        // Вход только в лобби: в партию и после неё новых игроков не пускаем.
        if (room.phase() != RoomPhase.LOBBY) {
            return new JoinResult(JoinStatus.GAME_ALREADY_STARTED, room);
        }

        if (room.isFull()) {
            return new JoinResult(JoinStatus.FULL, room);
        }

        room.addPlayer(chatId, displayName);
        codeByPlayer.put(chatId, normalized);
        return new JoinResult(JoinStatus.OK, room);
    }

    /** Поиск комнаты по коду; код нормализуется. Возвращает null, если комнаты нет. */
    public Room findByCode(String code) {
        return roomsByCode.get(normalizeCode(code));
    }

    /** trim + верхний регистр; null остаётся null. */
    static String normalizeCode(String code) {
        if (code == null) {
            return null;
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }

    /** Комната, в которой сейчас находится игрок, или null. */
    public Room findByPlayer(long chatId) {
        String code = codeByPlayer.get(chatId);
        if (code == null) {
            return null;
        }
        Room room = roomsByCode.get(code);
        if (room == null) {
            codeByPlayer.remove(chatId);
            return null;
        }
        if (isExpired(room)) {
            dropRoom(code);
            return null;
        }
        return room;
    }

    /** Комната живёт TTL с последней активности. */
    private boolean isExpired(Room room) {
        return room.lastActivity().plus(TTL).isBefore(Instant.now());
    }

    /** Удаляет комнату и все привязки игроков к ней. */
    private void dropRoom(String code) {
        Room removed = roomsByCode.remove(code);
        if (removed != null) {
            for (RoomPlayer player : removed.playerList()) {
                codeByPlayer.remove(player.chatId());
            }
        }
    }

    /**
     * Выход игрока.
     * В лобби — удаление, в партии — markLeft. Хост передаётся первому активному.
     */
    public void leave(long chatId) {
        Room room = findByPlayer(chatId);
        if (room == null) {
            return;
        }

        String code = room.code();
        codeByPlayer.remove(chatId);

        if (room.phase() == RoomPhase.LOBBY) {
            room.removePlayer(chatId);
        } else {
            room.markLeft(chatId);
        }

        if (room.activeCount() == 0) {
            dropRoom(code);
            return;
        }

        if (room.hostId() == chatId) {
            transferHost(room);
        }
    }

    /** Передаёт хост первому активному участнику в порядке входа. */
    private void transferHost(Room room) {
        for (RoomPlayer player : room.playerList()) {
            if (player.isActive()) {
                room.setHostId(player.chatId());
                return;
            }
        }
    }

    /** Удаляет комнаты, у которых истёк TTL. */
    public void cleanupExpired() {
        List<String> expired = new ArrayList<>();
        for (Room room : roomsByCode.values()) {
            if (isExpired(room)) {
                expired.add(room.code());
            }
        }
        for (String code : expired) {
            dropRoom(code);
        }
    }

    public int roomCount() {
        return roomsByCode.size();
    }

    int maxPlayers() {
        return MAX_PLAYERS;
    }
}
