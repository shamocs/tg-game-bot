package rooms;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Room: участники, фазы, лог действий")
class RoomTest {

    private static final String CODE = "ABC12";
    private static final String GAME_ID = "blackjack";
    private static final long HOST_ID = 111L;
    private static final long GUEST_ID = 222L;

    private Room room;

    @BeforeEach
    void setUp() {
        room = new Room(CODE, GAME_ID, HOST_ID, "Егор");
    }

    // проверяет начальное состояние комнаты
    @Test
    void constructorInitializesLobbyWithHost() {
        assertEquals(CODE, room.code());
        assertEquals(GAME_ID, room.gameId());
        assertEquals(HOST_ID, room.hostId());
        assertEquals(RoomPhase.LOBBY, room.phase());
        assertTrue(room.hasPlayer(HOST_ID));
        assertEquals(1, room.activeCount());
    }

    // проверяет, что players() отдаёт снимки в порядке входа
    @Test
    void playersReturnsViewsInJoinOrder() {
        room.addPlayer(GUEST_ID, "Данил");

        List<PlayerView> views = room.players();

        assertEquals(2, views.size());
        assertEquals(HOST_ID, views.get(0).chatId());
        assertEquals("Егор", views.get(0).displayName());
        assertEquals(GUEST_ID, views.get(1).chatId());
        assertEquals("Данил", views.get(1).displayName());
        assertTrue(views.get(1).active());
    }

    // проверяет, что players() нельзя изменить снаружи
    @Test
    void playersReturnsImmutableCopy() {
        List<PlayerView> views = room.players();

        assertThrows(UnsupportedOperationException.class,
                () -> views.add(new PlayerView(999L, "Кто-то", true)));
    }

    // проверяет, что вышедший игрок остаётся в списке, но помечен неактивным
    @Test
    void markLeftKeepsPlayerButDeactivates() {
        room.addPlayer(GUEST_ID, "Данил");

        room.markLeft(GUEST_ID);

        List<PlayerView> views = room.players();
        assertEquals(2, views.size(), "игрок должен остаться в комнате");
        assertFalse(views.get(1).active(), "вышедший игрок неактивен");
        assertEquals(1, room.activeCount());
    }

    // проверяет, что markLeft не падает на неизвестном игроке
    @Test
    void markLeftIgnoresUnknownPlayer() {
        assertDoesNotThrow(() -> room.markLeft(999L));
        assertEquals(1, room.activeCount());
    }

    // проверяет, что removePlayer удаляет игрока и сообщает о пустой комнате
    @Test
    void removePlayerReportsEmptiness() {
        room.addPlayer(GUEST_ID, "Данил");

        assertFalse(room.removePlayer(GUEST_ID), "в комнате ещё есть хост");
        assertFalse(room.hasPlayer(GUEST_ID));

        assertTrue(room.removePlayer(HOST_ID), "комната опустела");
        assertTrue(room.playerList().isEmpty());
    }

    // проверяет подсчёт активных игроков
    @Test
    void activeCountIgnoresLeftPlayers() {
        room.addPlayer(GUEST_ID, "Данил");
        room.addPlayer(333L, "Олег");

        room.markLeft(GUEST_ID);

        assertEquals(2, room.activeCount(), "хост и Олег активны");
    }

    // проверяет лимит в 4 игрока
    @Test
    void isFullAtFourPlayers() {
        assertFalse(room.isFull());

        room.addPlayer(222L, "Данил");
        room.addPlayer(333L, "Олег");
        assertFalse(room.isFull(), "3 из 4 — не полная");

        room.addPlayer(444L, "Иван");
        assertTrue(room.isFull(), "4 из 4 — полная");
    }

    // проверяет, что журнал хранит записи в порядке добавления
    @Test
    void logActionAppendsEntries() {
        room.logAction(HOST_ID, "вошёл");
        room.logAction(GUEST_ID, "вышел");

        List<RoomAction> actions = room.actions();

        assertEquals(2, actions.size());
        assertEquals("вошёл", actions.get(0).text());
        assertEquals(HOST_ID, actions.get(0).actorId());
        assertEquals("вышел", actions.get(1).text());
    }

    // проверяет, что журнал не растёт больше 50 записей
    @Test
    void logActionKeepsLastFiftyEntries() {
        for (int i = 0; i < 60; i++) {
            room.logAction(HOST_ID, "шаг " + i);
        }

        List<RoomAction> actions = room.actions();

        assertEquals(50, actions.size(), "журнал должен быть ограничен 50 записями");
        assertEquals("шаг 10", actions.get(0).text(), "старые записи вытесняются");
        assertEquals("шаг 59", actions.get(49).text());
    }

    // проверяет сохранение игрового состояния движка
    @Test
    void storesGameState() {
        Object state = new Object();

        room.setGameState(state);

        assertSame(state, room.getGameState());
    }

    // проверяет, что touch обновляет время последней активности
    @Test
    void touchUpdatesLastActivity() throws InterruptedException {
        Instant before = room.lastActivity();

        Thread.sleep(5);
        room.touch();

        assertTrue(room.lastActivity().isAfter(before),
                "touch должен сдвигать время активности вперёд");
    }

    // проверяет передачу хоста
    @Test
    void hostCanBeTransferred() {
        room.setHostId(GUEST_ID);

        assertEquals(GUEST_ID, room.hostId());
    }

    // проверяет смену фазы
    @Test
    void phaseCanBeChanged() {
        room.setPhase(RoomPhase.PLAYING);
        assertEquals(RoomPhase.PLAYING, room.phase());

        room.setPhase(RoomPhase.FINISHED);
        assertEquals(RoomPhase.FINISHED, room.phase());
    }
}
