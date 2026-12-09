package rooms.games;

import rooms.PlayerView;
import rooms.RoomContext;

import java.util.ArrayList;
import java.util.List;

public class TestRoomContext implements RoomContext {

    private final String code;
    private final String gameId;
    private final List<PlayerView> players;
    private Object gameState;
    public final List<String> logs = new ArrayList<>();

    public TestRoomContext(String code, String gameId, List<PlayerView> players) {
        this.code = code;
        this.gameId = gameId;
        this.players = new ArrayList<>(players);
    }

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
        return players;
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
        logs.add(actorId + ": " + text);
    }
}