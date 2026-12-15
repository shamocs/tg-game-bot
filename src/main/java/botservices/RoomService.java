package botservices;

import bot.Database;
import commands.CommandRegistry;
import commands.HelpCommand;
import rooms.JoinResult;
import rooms.JoinStatus;
import rooms.PlayerResult;
import rooms.Room;
import rooms.RoomGame;
import rooms.RoomManager;
import rooms.RoomPhase;
import rooms.RoomPlayer;
import rooms.RoomUpdate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Связка комнат с ботом: создание, вход, старт, ходы, выход.
 *
 * Возвращает список исходящих сообщений вместо прямой отправки —
 * так логика остаётся тестируемой без Telegram.
 */
public class RoomService {

    private static final String DEFAULT_GAME = "blackjack";

    private final RoomManager rooms;
    private final GameService games;
    private final SessionManager sessions;
    private final Database database;

    public RoomService(RoomManager rooms, GameService games, SessionManager sessions, Database database) {
        this.rooms = rooms;
        this.games = games;
        this.sessions = sessions;
        this.database = database;
    }

    // ------------------------------------------------------------------
    // Команды
    // ------------------------------------------------------------------

    public List<OutgoingMessage> create(long chatId, String displayName, String arg) {
        Room current = rooms.findByPlayer(chatId);
        if (current != null) {
            return one(chatId, "Ты уже в комнате " + current.code() + ". Сначала /leave.");
        }

        String gameId = resolveGameId(arg);
        if (gameId == null) {
            return one(chatId, "Неизвестная игра: " + arg + "\nДоступные:\n" + games.getGamesList());
        }
        if (games.roomGame(gameId) == null) {
            return one(chatId, "Для игры «" + gameId + "» мультиплеер пока недоступен.");
        }

        Room room = rooms.create(chatId, displayName, gameId);
        enterRoom(chatId, room.code());
        return toActive(room, RoomTexts.lobby(room));
    }

    public List<OutgoingMessage> join(long chatId, String displayName, String code) {
        JoinResult result = rooms.join(code, chatId, displayName);

        switch (result.status()) {
            case OK:
                Room room = result.room();
                enterRoom(chatId, room.code());
                List<OutgoingMessage> out = new ArrayList<>();
                out.add(new OutgoingMessage(chatId, RoomTexts.lobby(room)));
                out.addAll(toOthers(room, chatId, displayName + " вошёл в комнату."));
                return out;
            case FULL:
                return one(chatId, "Комната заполнена (4/4).");
            case ALREADY_IN_ROOM:
                return one(chatId, "Ты уже в комнате " + result.room().code() + ". Сначала /leave.");
            case GAME_ALREADY_STARTED:
                return one(chatId, "В этой комнате уже идёт игра. Дождись её окончания.");
            case NOT_FOUND:
            default:
                return one(chatId, "Комната не найдена или уже истекла.");
        }
    }

    public List<OutgoingMessage> begin(long chatId) {
        Room room = rooms.findByPlayer(chatId);
        if (room == null) {
            return one(chatId, "Ты не в комнате. /create или /join КОД");
        }
        if (room.phase() == RoomPhase.PLAYING) {
            return one(chatId, "Партия уже идёт.");
        }
        if (room.phase() == RoomPhase.FINISHED) {
            return one(chatId, "Партия завершена. /leave, чтобы выйти.");
        }
        if (room.hostId() != chatId) {
            return one(chatId, "Начать игру может только хозяин комнаты.");
        }
        if (room.activeCount() < 2) {
            return one(chatId, "Нужно минимум 2 игрока.");
        }

        RoomGame game = games.roomGame(room.gameId());
        if (game == null) {
            return one(chatId, "Для этой игры мультиплеер недоступен.");
        }

        room.setPhase(RoomPhase.PLAYING);
        return deliver(room, game.start(room));
    }

    public List<OutgoingMessage> info(long chatId) {
        Room room = rooms.findByPlayer(chatId);
        if (room == null) {
            return one(chatId, "Ты не в комнате. /create или /join КОД");
        }
        return one(chatId, RoomTexts.lobby(room));
    }

    public List<OutgoingMessage> leave(long chatId) {
        Room room = rooms.findByPlayer(chatId);
        if (room == null) {
            return one(chatId, "Ты не в комнате.");
        }

        String name = nameOf(room, chatId);
        String code = room.code();
        List<OutgoingMessage> out = new ArrayList<>();

        if (room.phase() == RoomPhase.PLAYING) {
            RoomGame game = games.roomGame(room.gameId());
            if (game != null) {
                out.addAll(deliver(room, game.leave(room, chatId)));
            }
        }

        rooms.leave(chatId);
        sessions.remove(chatId);
        out.add(new OutgoingMessage(chatId, "Ты вышел из комнаты."));


        Room stillAlive = rooms.findByCode(code);
        if (stillAlive != null) {
            out.addAll(toActive(stillAlive, name + " вышел из комнаты."));
        }
        return out;
    }

    /** Ход в партии: текст от игрока. */
    public List<OutgoingMessage> move(long chatId, String text) {
        Room room = rooms.findByPlayer(chatId);
        if (room == null) {
            return one(chatId, "Ты не в комнате. /create или /join КОД");
        }
        if (room.phase() != RoomPhase.PLAYING) {
            return one(chatId, "Сейчас это действие недоступно. /room — комната, /leave — выйти.");
        }

        RoomGame game = games.roomGame(room.gameId());
        if (game == null) {
            return one(chatId, "Для этой игры мультиплеер недоступен.");
        }
        return deliver(room, game.move(room, chatId, text));
    }

    // ------------------------------------------------------------------
    // Внутреннее
    // ------------------------------------------------------------------

    /** Рассылает RoomUpdate: общий текст активным, личные — адресатам. */
    private List<OutgoingMessage> deliver(Room room, RoomUpdate update) {
        List<OutgoingMessage> out = new ArrayList<>();

        if (update.broadcast() != null && !update.broadcast().isBlank()) {
            out.addAll(toActive(room, update.broadcast()));
        }
        for (Map.Entry<Long, String> entry : update.personal().entrySet()) {
            boolean current = update.currentPlayerId() != null
                    && update.currentPlayerId().equals(entry.getKey());
            out.add(new OutgoingMessage(entry.getKey(), entry.getValue(), current));
        }

        recordResults(room, update.results());

        if (update.finished() && room.phase() == RoomPhase.PLAYING) {
            room.setPhase(RoomPhase.FINISHED);
        }
        return out;
    }

    /** Статистика пишется ровно один раз на игрока за комнату. */
    private void recordResults(Room room, Map<Long, PlayerResult> results) {
        for (Map.Entry<Long, PlayerResult> entry : results.entrySet()) {
            long playerId = entry.getKey();
            if (room.recordedResults().add(playerId)) {
                database.recordResult(playerId, room.gameId(), toDatabaseResult(entry.getValue()));
            }
        }
    }

    private static Database.GameResult toDatabaseResult(PlayerResult result) {
        switch (result) {
            case WIN:
                return Database.GameResult.WIN;
            case DRAW:
                return Database.GameResult.DRAW;
            case LOSS:
            default:
                return Database.GameResult.LOSS;
        }
    }

    private void enterRoom(long chatId, String code) {
        sessions.transition(chatId, BotState.IN_ROOM);
        GameSession session = sessions.get(chatId);
        if (session != null) {
            session.setRoomCode(code);
        }
    }

    private String resolveGameId(String arg) {
        String normalized = arg == null ? "" : arg.trim().toLowerCase(Locale.ROOT);
        String gameId;
        if (normalized.isEmpty() || normalized.equals("1")) {
            gameId = DEFAULT_GAME;
        } else if (normalized.equals("2")) {
            gameId = "ride the bus";
        } else {
            gameId = normalized;
        }
        return games.hasGame(gameId) ? gameId : null;
    }

    private static String nameOf(Room room, long chatId) {
        for (RoomPlayer player : room.playerList()) {
            if (player.chatId() == chatId) {
                return player.displayName();
            }
        }
        return "Игрок";
    }

    private static List<OutgoingMessage> one(long chatId, String text) {
        return List.of(new OutgoingMessage(chatId, text));
    }

    private static List<OutgoingMessage> toActive(Room room, String text) {
        List<OutgoingMessage> out = new ArrayList<>();
        for (RoomPlayer player : room.playerList()) {
            if (player.isActive()) {
                out.add(new OutgoingMessage(player.chatId(), text));
            }
        }
        return out;
    }

    private static List<OutgoingMessage> toOthers(Room room, long exceptChatId, String text) {
        List<OutgoingMessage> out = new ArrayList<>();
        for (RoomPlayer player : room.playerList()) {
            if (player.isActive() && player.chatId() != exceptChatId) {
                out.add(new OutgoingMessage(player.chatId(), text));
            }
        }
        return out;
    }
}
