package rooms;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Комната мультиплеера.
 * Реализует RoomContext — это единственный интерфейс, который видит игровой движок (B).
 */
public class Room implements RoomContext {

    private static final int MAX_PLAYERS = 4;
    private static final int MAX_ACTIONS = 50;

    private final String code;
    private final String gameId;
    private final Instant createdAt;

    /** Порядок входа сохраняется: LinkedHashMap. */
    private final Map<Long, RoomPlayer> playersById = new LinkedHashMap<>();

    private final List<RoomAction> actions = new ArrayList<>();

    /** Защита от повторной записи статистики. */
    private final Set<Long> recordedResults = new HashSet<>();

    private long hostId;
    private RoomPhase phase = RoomPhase.LOBBY;
    private Object gameState;
    private Instant lastActivity;

    public Room(String code, String gameId, long hostId, String hostName) {
        this.code = code;
        this.gameId = gameId;
        this.hostId = hostId;
        this.createdAt = Instant.now();
        this.lastActivity = this.createdAt;
        addPlayer(hostId, hostName);
    }

    // ------------------------------------------------------------------
    // RoomContext: то, что видит игровой движок
    // ------------------------------------------------------------------

    @Override
    public String code() {
        return code;
    }

    @Override
    public String gameId() {
        return gameId;
    }

    @Override
    public List<PlayerView> players() {
        List<PlayerView> result = new ArrayList<>();
        for (RoomPlayer player : playersById.values()) {
            result.add(new PlayerView(
                    player.chatId(),
                    player.displayName(),
                    player.isActive()
            ));
        }
        return List.copyOf(result);
    }

    @Override
    public Object getGameState() {
        return gameState;
    }

    @Override
    public void setGameState(Object state) {
        this.gameState = state;
    }

    @Override
    public void logAction(long actorId, String text) {
        actions.add(new RoomAction(Instant.now(), actorId, text));
        if (actions.size() > MAX_ACTIONS) {
            actions.remove(0);
        }
        touch();
    }

    // ------------------------------------------------------------------
    // Доменные методы для RoomManager
    // ------------------------------------------------------------------

    public String getCode()    { return code; }
    public String getGameId()  { return gameId; }

    public long hostId()       { return hostId; }
    public void setHostId(long hostId) { this.hostId = hostId; }

    public RoomPhase phase()   { return phase; }
    public void setPhase(RoomPhase phase) { this.phase = phase; }

    public Instant createdAt()      { return createdAt; }
    public Instant lastActivity()   { return lastActivity; }
    public void touch()             { this.lastActivity = Instant.now(); }

    public Set<Long> recordedResults() { return recordedResults; }

    /** Копия журнала действий, старые записи первыми. */
    public List<RoomAction> actions() { return List.copyOf(actions); }

    public boolean hasPlayer(long chatId) {
        return playersById.containsKey(chatId);
    }

    public int activeCount() {
        int count = 0;
        for (RoomPlayer player : playersById.values()) {
            if (player.isActive()) {
                count++;
            }
        }
        return count;
    }

    public boolean isFull() {
        return playersById.size() >= MAX_PLAYERS;
    }

    public void addPlayer(long chatId, String displayName) {
        playersById.put(chatId, new RoomPlayer(chatId, displayName, Instant.now()));
        touch();
    }

    /**
     * Игрок вышел во время партии: остаётся в списке, но active = false.
     * Нужно, чтобы движок знал, что игрок вышел, и не раздавал ему карты.
     */
    public void markLeft(long chatId) {
        RoomPlayer player = playersById.get(chatId);
        if (player != null) {
            player.setActive(false);
        }
        touch();
    }

    /**
     * Удаляет игрока совсем (выход из лобби).
     *
     * @return true, если комната опустела
     */
    public boolean removePlayer(long chatId) {
        playersById.remove(chatId);
        touch();
        return playersById.isEmpty();
    }

    /** Копия участников в порядке входа. */
    public List<RoomPlayer> playerList() {
        return List.copyOf(playersById.values());
    }
}
