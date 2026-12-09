package botservices;

import games.BlackJack;
import games.Game;
import games.RideTheBus;
import rooms.RoomGame;
import rooms.games.MultiplayerBlackJack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class GameService {
    private final Map<String, Game> games = new LinkedHashMap<>();
    private final Map<String, RoomGame> roomGames = new LinkedHashMap<>();

    public GameService() {
        games.put("blackjack", new BlackJack());
        games.put("ride the bus", new RideTheBus());
        roomGames.put("blackjack", new MultiplayerBlackJack());
    }

    public String getGamesList() {
        String result = "";
        int i = 1;
        for (String gameId : games.keySet()) {
            result = result + i + ") " + gameId + "\n";
            i += 1;
        }
        return result;
    }

    public Set<String> gameIds() {
        return games.keySet();
    }

    public boolean hasGame(String gameId) {
        return games.containsKey(gameId);
    }

    /** Мультиплеерная реализация игры или null, если её нет. */
    public RoomGame roomGame(String gameId) {
        return roomGames.get(gameId);
    }

    public String startGame(String gameId, GameSession session) {
        Game g = games.get(gameId);
        if (g == null) return "Неизвестная игра";
        return g.start(session);
    }

    public String handleMove(String gameId, GameSession session, String text) {
        Game g = games.get(gameId);
        if (g == null) return "Неизвестная игра";
        return g.move(session, text);
    }
}
