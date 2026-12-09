package botservices;

import bot.Database;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import rooms.PlayerResult;
import rooms.Room;
import rooms.RoomContext;
import rooms.RoomGame;
import rooms.RoomManager;
import rooms.RoomPhase;
import rooms.RoomUpdate;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("RoomService: создание, вход, старт, ходы, выход")
class RoomServiceTest {

    private static final long HOST = 111L;
    private static final long GUEST = 222L;
    private static final long THIRD = 333L;
    private static final String GAME = "blackjack";

    private Database database;
    private SessionManager sessions;
    private FakeRoomGame game;
    private RoomService service;

    @BeforeEach
    void setUp() {
        database = mock(Database.class);
        sessions = new SessionManager();
        game = new FakeRoomGame();

        GameService games = new GameService() {
            @Override
            public RoomGame roomGame(String gameId) {
                return game;
            }
        };

        service = new RoomService(new RoomManager(), games, sessions, database);
    }

    // ---- создание ----

    @Test
    @DisplayName("create создаёт комнату, переводит в IN_ROOM и отдаёт лобби")
    void createStartsRoom() {
        List<OutgoingMessage> out = service.create(HOST, "Егор", "");

        assertEquals(1, out.size());
        assertTrue(out.get(0).text().contains("Комната"));
        assertTrue(out.get(0).text().contains("blackjack"));
        assertEquals(BotState.IN_ROOM, sessions.get(HOST).getState());
        assertNotNull(sessions.get(HOST).getRoomCode());
    }

    @Test
    @DisplayName("create с неизвестной игрой не создаёт комнату")
    void createRejectsUnknownGame() {
        List<OutgoingMessage> out = service.create(HOST, "Егор", "poker");

        assertTrue(out.get(0).text().contains("Неизвестная игра"));
        assertNull(sessions.get(HOST));
    }

    @Test
    @DisplayName("Повторный create говорит, что игрок уже в комнате")
    void createTwiceIsRejected() {
        service.create(HOST, "Егор", "");

        List<OutgoingMessage> out = service.create(HOST, "Егор", "");

        assertTrue(out.get(0).text().contains("уже в комнате"));
    }

    // ---- вход ----

    @Test
    @DisplayName("join добавляет игрока и уведомляет остальных")
    void joinAddsPlayerAndNotifiesOthers() {
        String code = service.create(HOST, "Егор", "").get(0).text();
        code = extractCode(code);

        List<OutgoingMessage> out = service.join(GUEST, "Данил", code);

        assertEquals(BotState.IN_ROOM, sessions.get(GUEST).getState());
        assertTrue(out.stream().anyMatch(m -> m.chatId() == GUEST));
        assertTrue(out.stream().anyMatch(m -> m.chatId() == HOST && m.text().contains("вошёл")));
    }

    @Test
    @DisplayName("join по несуществующему коду возвращает понятный текст")
    void joinUnknownCode() {
        List<OutgoingMessage> out = service.join(GUEST, "Данил", "ZZZZZ");

        assertTrue(out.get(0).text().contains("не найдена"));
        assertNull(sessions.get(GUEST));
    }

    @Test
    @DisplayName("join в полную комнату отклоняется")
    void joinFullRoom() {
        String code = extractCode(service.create(HOST, "Егор", "").get(0).text());
        service.join(GUEST, "Данил", code);
        service.join(THIRD, "Олег", code);
        service.join(444L, "Иван", code);

        List<OutgoingMessage> out = service.join(555L, "Пятый", code);

        assertTrue(out.get(0).text().contains("заполнена"));
    }

    // ---- старт ----

    @Test
    @DisplayName("begin не-хозяином отклоняется")
    void beginByNonHost() {
        String code = extractCode(service.create(HOST, "Егор", "").get(0).text());
        service.join(GUEST, "Данил", code);

        List<OutgoingMessage> out = service.begin(GUEST);

        assertTrue(out.get(0).text().contains("только хозяин"));
    }

    @Test
    @DisplayName("begin с одним игроком отклоняется")
    void beginWithOnePlayer() {
        service.create(HOST, "Егор", "");

        List<OutgoingMessage> out = service.begin(HOST);

        assertTrue(out.get(0).text().contains("минимум 2"));
    }

    @Test
    @DisplayName("begin хозяином запускает игру и рассылает всем")
    void beginStartsGame() {
        String code = extractCode(service.create(HOST, "Егор", "").get(0).text());
        service.join(GUEST, "Данил", code);
        game.next = new RoomUpdate("Партия началась", Map.of(), HOST, false, Map.of());

        List<OutgoingMessage> out = service.begin(HOST);

        assertTrue(out.stream().anyMatch(m -> m.chatId() == HOST && m.text().equals("Партия началась")));
        assertTrue(out.stream().anyMatch(m -> m.chatId() == GUEST && m.text().equals("Партия началась")));
    }

    // ---- ходы ----

    @Test
    @DisplayName("move в лобби отклоняется")
    void moveInLobbyIsRejected() {
        service.create(HOST, "Егор", "");

        List<OutgoingMessage> out = service.move(HOST, "взять");

        assertTrue(out.get(0).text().contains("недоступно"));
    }

    @Test
    @DisplayName("move в партии доставляет общий и личный текст")
    void moveDeliversMessages() {
        startTwoPlayerGame();
        game.next = new RoomUpdate("Егор взял карту", Map.of(HOST, "Твои карты: 20"), HOST, false, Map.of());

        List<OutgoingMessage> out = service.move(HOST, "взять");

        assertTrue(out.stream().anyMatch(m -> m.chatId() == GUEST && m.text().equals("Егор взял карту")));
        assertTrue(out.stream().anyMatch(m -> m.chatId() == HOST && m.text().equals("Твои карты: 20")));
    }

    // ---- статистика ----

    @Test
    @DisplayName("Результаты партии пишутся в БД по одному разу на игрока")
    void resultsAreRecordedOnce() {
        startTwoPlayerGame();
        game.next = new RoomUpdate("Итоги", Map.of(),
                null, true, Map.of(HOST, PlayerResult.WIN, GUEST, PlayerResult.LOSS));

        service.move(HOST, "хватит");

        verify(database).recordResult(HOST, GAME, Database.GameResult.WIN);
        verify(database).recordResult(GUEST, GAME, Database.GameResult.LOSS);
    }

    @Test
    @DisplayName("Повторная доставка того же результата не дублирует запись")
    void repeatedResultsAreNotDuplicated() {
        startTwoPlayerGame();
        RoomUpdate update = new RoomUpdate("Итоги", Map.of(),
                null, true, Map.of(HOST, PlayerResult.WIN));

        game.next = update;
        service.move(HOST, "хватит");
        service.move(HOST, "хватит");

        verify(database, times(1)).recordResult(eq(HOST), eq(GAME), any());
    }

    @Test
    @DisplayName("Ничья маппится в DRAW")
    void drawIsMapped() {
        startTwoPlayerGame();
        game.next = new RoomUpdate("Итоги", Map.of(), null, true, Map.of(HOST, PlayerResult.DRAW));

        service.move(HOST, "хватит");

        verify(database).recordResult(HOST, GAME, Database.GameResult.DRAW);
    }

    // ---- выход ----

    @Test
    @DisplayName("leave из лобби убирает игрока и уведомляет остальных")
    void leaveLobbyNotifiesOthers() {
        String code = extractCode(service.create(HOST, "Егор", "").get(0).text());
        service.join(GUEST, "Данил", code);

        List<OutgoingMessage> out = service.leave(GUEST);

        assertTrue(out.stream().anyMatch(m -> m.chatId() == GUEST && m.text().contains("вышел")));
        assertTrue(out.stream().anyMatch(m -> m.chatId() == HOST && m.text().contains("Данил")));
        assertNull(sessions.get(GUEST), "сессия выхода удалена");
    }

    @Test
    @DisplayName("leave во время партии засчитывает поражение")
    void leaveDuringGameCountsLoss() {
        startTwoPlayerGame();
        game.next = new RoomUpdate(null, Map.of(GUEST, "Ты вышел. Засчитано поражение."),
                HOST, false, Map.of(GUEST, PlayerResult.LOSS));

        List<OutgoingMessage> out = service.leave(GUEST);

        verify(database).recordResult(GUEST, GAME, Database.GameResult.LOSS);
        assertTrue(out.stream().anyMatch(m -> m.chatId() == GUEST && m.text().contains("поражение")));
    }

    @Test
    @DisplayName("leave вне комнаты сообщает об этом")
    void leaveWithoutRoom() {
        List<OutgoingMessage> out = service.leave(HOST);

        assertTrue(out.get(0).text().contains("не в комнате"));
    }

    // ---- вспомогательное ----

    private void startTwoPlayerGame() {
        String code = extractCode(service.create(HOST, "Егор", "").get(0).text());
        service.join(GUEST, "Данил", code);
        game.next = new RoomUpdate("Начали", Map.of(), HOST, false, Map.of());
        service.begin(HOST);
    }

    private static String extractCode(String lobbyText) {
        // "🎮 Комната ABC12" — берём второе слово первой строки
        String firstLine = lobbyText.split("\n")[0];
        return firstLine.replace("🎮", "").replace("Комната", "").trim();
    }

    /** Заглушка движка: возвращает заранее заданный RoomUpdate. */
    private static final class FakeRoomGame implements RoomGame {
        RoomUpdate next = new RoomUpdate(null, Map.of(), null, false, Map.of());

        @Override public String gameId() { return GAME; }
        @Override public RoomUpdate start(RoomContext room) { return next; }
        @Override public RoomUpdate move(RoomContext room, long playerId, String input) { return next; }
        @Override public RoomUpdate leave(RoomContext room, long playerId) { return next; }
    }
}
