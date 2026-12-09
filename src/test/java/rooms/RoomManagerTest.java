package rooms;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RoomManager: создание и поиск комнат")
class RoomManagerTest {

    private static final long HOST_ID = 111L;
    private static final long GUEST_ID = 222L;
    private static final String GAME_ID = "blackjack";

    private RoomManager manager;

    @BeforeEach
    void setUp() {
        manager = new RoomManager();
    }

    // проверяет, что create создаёт комнату с хостом и возвращает её
    @Test
    void createReturnsRoomWithHost() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        assertNotNull(room);
        assertEquals(GAME_ID, room.gameId());
        assertEquals(HOST_ID, room.hostId());
        assertEquals(RoomPhase.LOBBY, room.phase());
        assertTrue(room.hasPlayer(HOST_ID));
        assertEquals(1, manager.roomCount());
    }

    // проверяет, что созданная комната находится по своему коду
    @Test
    void createdRoomIsFoundByCode() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        Room found = manager.findByCode(room.code());

        assertSame(room, found);
    }

    // проверяет, что код комнаты длиной 5 и в верхнем регистре
    @Test
    void generatedCodeHasExpectedFormat() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        assertEquals(5, room.code().length());
        assertEquals(room.code().toUpperCase(), room.code());
    }

    // проверяет, что две комнаты получают разные коды
    @Test
    void twoRoomsGetDifferentCodes() {
        Room first = manager.create(HOST_ID, "Егор", GAME_ID);
        Room second = manager.create(GUEST_ID, "Данил", GAME_ID);

        assertNotEquals(first.code(), second.code());
        assertEquals(2, manager.roomCount());
    }

    // проверяет поиск по коду в нижнем регистре и с пробелами
    @Test
    void findByCodeIsCaseInsensitiveAndTrims() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        String code = room.code();

        assertSame(room, manager.findByCode("  " + code.toLowerCase() + "  "));
    }

    // проверяет, что несуществующий код даёт null
    @Test
    void findByCodeReturnsNullForUnknown() {
        assertNull(manager.findByCode("ZZZZZ"));
    }

    // проверяет, что null-код не роняет поиск
    @Test
    void findByCodeHandlesNull() {
        assertNull(manager.findByCode(null));
    }

    // проверяет, что созданная комната находится по игроку
    @Test
    void createdRoomIsFoundByPlayer() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        Room found = manager.findByPlayer(HOST_ID);

        assertSame(room, found);
    }

    // проверяет, что неизвестный игрок не находится
    @Test
    void findByPlayerReturnsNullForUnknown() {
        manager.create(HOST_ID, "Егор", GAME_ID);

        assertNull(manager.findByPlayer(GUEST_ID));
    }

    // проверяет, что истёкшая комната не находится и удаляется из реестра
    @Test
    void expiredRoomIsNotFoundAndDropped() throws Exception {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        ageRoom(room, Duration.ofHours(2));

        assertNull(manager.findByPlayer(HOST_ID), "истёкшая комната не должна находиться");
        assertEquals(0, manager.roomCount(), "истёкшая комната удаляется");
        assertNull(manager.findByCode(room.code()), "по коду её тоже больше нет");
    }

    // сдвигает время последней активности комнаты в прошлое
    private static void ageRoom(Room room, Duration by) throws Exception {
        Field field = Room.class.getDeclaredField("lastActivity");
        field.setAccessible(true);
        field.set(room, Instant.now().minus(by));
    }

    // ---- выход из комнаты ----

    // проверяет, что выход из лобби удаляет игрока совсем
    @Test
    void leaveInLobbyRemovesPlayer() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        addPlayer(room, GUEST_ID, "Данил");

        manager.leave(GUEST_ID);

        assertFalse(room.hasPlayer(GUEST_ID), "в лобби игрок удаляется из списка");
        assertNull(manager.findByPlayer(GUEST_ID));
        assertEquals(1, room.activeCount());
    }

    // проверяет, что при выходе хоста хост переходит первому активному
    @Test
    void leaveHostTransfersHostToFirstActive() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        addPlayer(room, GUEST_ID, "Данил");
        addPlayer(room, 333L, "Олег");

        manager.leave(HOST_ID);

        assertEquals(GUEST_ID, room.hostId(), "хост переходит первому вошедшему из оставшихся");
        assertFalse(room.hasPlayer(HOST_ID));
    }

    // проверяет, что уход последнего игрока удаляет комнату
    @Test
    void leaveLastPlayerDropsRoom() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        manager.leave(HOST_ID);

        assertEquals(0, manager.roomCount(), "пустая комната удаляется");
        assertNull(manager.findByCode(room.code()));
    }

    // проверяет, что выход во время партии не удаляет игрока, а гасит флаг
    @Test
    void leaveDuringGameMarksPlayerInactive() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        addPlayer(room, GUEST_ID, "Данил");
        room.setPhase(RoomPhase.PLAYING);

        manager.leave(GUEST_ID);

        assertTrue(room.hasPlayer(GUEST_ID), "в партии игрок остаётся в списке");
        assertFalse(room.players().get(1).active(), "но помечается вышедшим");
        assertEquals(1, manager.roomCount(), "комната продолжает жить");
        assertEquals(1, room.activeCount());
    }

    // проверяет, что когда в партии вышли все, комната удаляется
    @Test
    void leaveAllDuringGameDropsRoom() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        addPlayer(room, GUEST_ID, "Данил");
        room.setPhase(RoomPhase.PLAYING);

        manager.leave(HOST_ID);
        manager.leave(GUEST_ID);

        assertEquals(0, manager.roomCount(), "комната без активных игроков удаляется");
    }

    // проверяет, что выход игрока не в комнате ничего не ломает
    @Test
    void leaveUnknownPlayerDoesNothing() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        assertDoesNotThrow(() -> manager.leave(999L));

        assertEquals(1, manager.roomCount());
        assertEquals(HOST_ID, room.hostId());
    }

    // проверяет, что cleanupExpired удаляет только истёкшие комнаты
    @Test
    void cleanupExpiredRemovesOnlyExpiredRooms() throws Exception {
        Room oldRoom = manager.create(HOST_ID, "Егор", GAME_ID);
        Room freshRoom = manager.create(GUEST_ID, "Данил", GAME_ID);
        ageRoom(oldRoom, Duration.ofHours(2));

        manager.cleanupExpired();

        assertEquals(1, manager.roomCount(), "свежая комната должна остаться");
        assertNull(manager.findByCode(oldRoom.code()), "истёкшая комната удалена");
        assertSame(freshRoom, manager.findByCode(freshRoom.code()));
        assertNull(manager.findByPlayer(HOST_ID), "привязка игрока истёкшей комнаты убрана");
        assertSame(freshRoom, manager.findByPlayer(GUEST_ID));
    }

    // ---- вход в комнату ----

    // проверяет, что join добавляет игрока и привязывает его к комнате
    @Test
    void joinAddsPlayerAndBindsIt() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        JoinResult result = manager.join(room.code(), GUEST_ID, "Данил");

        assertEquals(JoinStatus.OK, result.status());
        assertSame(room, result.room());
        assertTrue(room.hasPlayer(GUEST_ID));
        assertEquals(2, room.activeCount());
        assertSame(room, manager.findByPlayer(GUEST_ID), "игрок привязан к комнате");
    }

    // проверяет, что код можно вводить в нижнем регистре и с пробелами
    @Test
    void joinAcceptsCodeInAnyCase() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);

        JoinResult result = manager.join("  " + room.code().toLowerCase() + " ", GUEST_ID, "Данил");

        assertEquals(JoinStatus.OK, result.status());
    }

    // проверяет, что несуществующий код даёт NOT_FOUND
    @Test
    void joinUnknownCodeReturnsNotFound() {
        JoinResult result = manager.join("ZZZZZ", GUEST_ID, "Данил");

        assertEquals(JoinStatus.NOT_FOUND, result.status());
        assertNull(result.room());
    }

    // проверяет, что пустой код не роняет join
    @Test
    void joinBlankCodeReturnsNotFound() {
        assertEquals(JoinStatus.NOT_FOUND, manager.join("   ", GUEST_ID, "Данил").status());
        assertEquals(JoinStatus.NOT_FOUND, manager.join(null, GUEST_ID, "Данил").status());
    }

    // проверяет, что пятый игрок получает отказ
    @Test
    void joinFullRoomReturnsFull() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        manager.join(room.code(), 222L, "Игрок 2");
        manager.join(room.code(), 333L, "Игрок 3");
        manager.join(room.code(), 444L, "Игрок 4");

        JoinResult result = manager.join(room.code(), 555L, "Игрок 5");

        assertEquals(JoinStatus.FULL, result.status());
        assertSame(room, result.room(), "комната возвращается, чтобы показать 4/4");
        assertFalse(room.hasPlayer(555L), "пятый игрок не добавлен");
    }

    // проверяет, что повторный вход в ту же комнату игнорируется
    @Test
    void joinSameRoomTwiceReturnsAlreadyInRoom() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        manager.join(room.code(), GUEST_ID, "Данил");

        JoinResult result = manager.join(room.code(), GUEST_ID, "Данил");

        assertEquals(JoinStatus.ALREADY_IN_ROOM, result.status());
        assertSame(room, result.room());
        assertEquals(2, room.playerList().size(), "игрок не задвоился");
    }

    // проверяет, что нельзя состоять в двух комнатах одновременно
    @Test
    void joinWhileInAnotherRoomIsRejected() {
        Room first = manager.create(HOST_ID, "Егор", GAME_ID);
        Room second = manager.create(333L, "Олег", GAME_ID);
        manager.join(first.code(), GUEST_ID, "Данил");

        JoinResult result = manager.join(second.code(), GUEST_ID, "Данил");

        assertEquals(JoinStatus.ALREADY_IN_ROOM, result.status());
        assertSame(first, result.room(), "возвращается текущая комната игрока");
        assertFalse(second.hasPlayer(GUEST_ID));
    }

    // проверяет, что в идущую партию новых игроков не пускают
    @Test
    void joinAfterGameStartedIsRejected() {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        room.setPhase(RoomPhase.PLAYING);

        JoinResult result = manager.join(room.code(), GUEST_ID, "Данил");

        assertEquals(JoinStatus.GAME_ALREADY_STARTED, result.status());
        assertFalse(room.hasPlayer(GUEST_ID));
    }

    // проверяет, что истёкшая комната не принимает игроков и удаляется
    @Test
    void joinExpiredRoomReturnsNotFound() throws Exception {
        Room room = manager.create(HOST_ID, "Егор", GAME_ID);
        ageRoom(room, Duration.ofHours(2));

        JoinResult result = manager.join(room.code(), GUEST_ID, "Данил");

        assertEquals(JoinStatus.NOT_FOUND, result.status());
        assertEquals(0, manager.roomCount(), "истёкшая комната вычищена");
    }

    // Добавляет игрока в комнату через публичный join.
    private void addPlayer(Room room, long chatId, String name) {
        JoinResult result = manager.join(room.code(), chatId, name);
        assertEquals(JoinStatus.OK, result.status(), "подготовка теста: игрок должен войти");
    }
    // проверяет, что нормализация кода не зависит от регистра
    @Test
    void normalizeCodeUppercasesAndTrims() {
        assertEquals("ABC12", RoomManager.normalizeCode("  abc12 "));
        assertNull(RoomManager.normalizeCode(null));
    }
}
