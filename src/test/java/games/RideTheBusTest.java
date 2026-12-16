package games;

import botservices.GameSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RideTheBus: этапы, краевые случаи и некорректный ввод")
class RideTheBusTest {

    private RideTheBus bus;
    private static final long USER_1 = 111L;
    private static final long USER_2 = 222L;

    // Создаем сессии, которые требует твой прод-код
    private GameSession session1;
    private GameSession session2;

    @BeforeEach
    void setUp() {
        bus = new RideTheBus();
        session1 = new GameSession(USER_1);
        session2 = new GameSession(USER_2);
    }

    // ---------- helper для подмены колоды ----------
    @SuppressWarnings("unchecked")
    private void setNextCards(long userId, Card... cards) throws Exception {
        Field gamesField = RideTheBus.class.getDeclaredField("games");
        gamesField.setAccessible(true);
        Map<Long, Object> games = (Map<Long, Object>) gamesField.get(bus);
        Object state = games.get(userId);

        Field deckField = state.getClass().getDeclaredField("deck");
        deckField.setAccessible(true);
        List<Card> deck = (List<Card>) deckField.get(state);

        deck.clear();
        deck.addAll(Arrays.asList(cards));
    }

    // --- Базовые проверки ---

    @Test
    @DisplayName("start() инициализирует игру и возвращает правила 1-го этапа")
    void startInitializesGame() {
        String result = bus.start(session1); // Передаем сессию
        assertTrue(result.contains("Этап 1/4"));
        assertTrue(result.contains("red или black"));
    }

    @Test
    @DisplayName("Ход без старта игры возвращает ошибку")
    void moveWithoutStartReturnsError() {
        String result = bus.move(session1, "red"); // Передаем сессию
        assertEquals("Игра не начата. Введи /play, чтобы начать.", result);
    }

    @Test
    @DisplayName("Некорректный ввод на этапе 1 не пропускает дальше")
    void invalidInputStage1() {
        bus.start(session1);
        String result = bus.move(session1, "зеленая");
        assertEquals("Введи red или black.", result);
    }

    // --- Этап 1: Red / Black ---

    @Test
    @DisplayName("Угадал цвет: переход на этап 2")
    void correctRedBlackAdvances() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("5", "♥", 5)); // Красная

        String result = bus.move(session1, "red");
        assertTrue(result.contains("✅ Верно! Карта: 5♥"));
        assertTrue(result.contains("Этап 2/4"));
    }

    @Test
    @DisplayName("Не угадал цвет: вылет")
    void incorrectRedBlackLoses() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("5", "♥", 5)); // Красная

        String result = bus.move(session1, "black");
        assertTrue(result.contains("❌ Вылет на этапе 1/4"));
        assertTrue(result.contains("Ты проиграл"));
    }

    // --- Этап 2: Higher / Lower ---

    @Test
    @DisplayName("Угадал higher: переход на этап 3")
    void correctHigherAdvances() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("5", "♥", 5),   // этап 1
                new Card("10", "♠", 10)  // этап 2
        );
        bus.move(session1, "red");

        String result = bus.move(session1, "higher");
        assertTrue(result.contains("✅ Верно! Карта: 10♠"));
        assertTrue(result.contains("Этап 3/4"));
    }

    @Test
    @DisplayName("Не угадал higher: вылет на этапе 2")
    void incorrectHigherLoses() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("5", "♥", 5),   // этап 1
                new Card("10", "♠", 10)  // этап 2
        );
        bus.move(session1, "red");

        String result = bus.move(session1, "lower");
        assertTrue(result.contains("❌ Вылет на этапе 2/4"));
        assertTrue(result.contains("Ты проиграл"));
    }

    // --- Этап 3: Inside / Outside ---

    @Test
    @DisplayName("Угадал outside: переход на этап 4")
    void correctOutsideAdvances() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("5", "♥", 5),   // этап 1
                new Card("10", "♠", 10), // этап 2
                new Card("K", "♦", 13)   // этап 3 (снаружи 5 и 10)
        );
        bus.move(session1, "red");
        bus.move(session1, "higher");

        String result = bus.move(session1, "outside");
        assertTrue(result.contains("✅ Верно! Карта: K♦"));
        assertTrue(result.contains("Этап 4/4"));
    }

    @Test
    @DisplayName("Не угадал inside: вылет на этапе 3")
    void incorrectInsideLoses() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("5", "♥", 5),   // этап 1
                new Card("10", "♠", 10), // этап 2
                new Card("K", "♦", 13)   // этап 3 (снаружи 5 и 10)
        );
        bus.move(session1, "red");
        bus.move(session1, "higher");

        String result = bus.move(session1, "inside");
        assertTrue(result.contains("❌ Вылет на этапе 3/4"));
        assertTrue(result.contains("Ты проиграл"));
    }

    // --- Этап 4: Suit ---

    @Test
    @DisplayName("Угадал масть: победа")
    void correctSuitWins() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("2", "♥", 2),
                new Card("5", "♠", 5),
                new Card("K", "♦", 13),
                new Card("A", "♣", 11) // этап 4
        );
        bus.move(session1, "red");
        bus.move(session1, "higher");
        bus.move(session1, "outside");

        String result = bus.move(session1, "clubs");
        assertTrue(result.contains("Все 4 этапа пройдены. Ты выиграл!"),
                "победа должна содержать слово для учёта статистики");
    }

    @Test
    @DisplayName("Не угадал масть: вылет")
    void incorrectSuitLoses() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("2", "♥", 2),
                new Card("5", "♠", 5),
                new Card("K", "♦", 13),
                new Card("A", "♣", 11) // этап 4 (♣)
        );
        bus.move(session1, "red");
        bus.move(session1, "higher");
        bus.move(session1, "outside");

        String result = bus.move(session1, "hearts");
        assertTrue(result.contains("❌ Вылет на этапе 4/4"));
        assertTrue(result.contains("Ты проиграл"));
    }

    // --- Завершение и изоляция ---

    @Test
    @DisplayName("Ход после окончания игры возвращает сообщение об окончании")
    void moveAfterFinishedReturnsGameOver() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("5", "♥", 5));
        bus.move(session1, "black"); // Вылет на этапе 1

        String result = bus.move(session1, "red");
        assertEquals("Игра окончена. Введи /cancel, чтобы выйти.", result);
    }

    @Test
    @DisplayName("Изоляция: партии двух пользователей независимы")
    void usersAreIsolated() {
        bus.start(session1);
        bus.start(session2);

        String res1 = bus.move(session1, "black"); // рандомно
        String res2 = bus.move(session2, "зеленый"); // точно ошибка ввода

        assertEquals("Введи red или black.", res2, "user2 должен быть на этапе 1");
    }

    @SuppressWarnings("unchecked")
    private void setStage(long userId, int stage) throws Exception {
        Field gamesField = RideTheBus.class.getDeclaredField("games");
        gamesField.setAccessible(true);
        Map<Long, Object> games = (Map<Long, Object>) gamesField.get(bus);
        Object state = games.get(userId);
        Field stageField = state.getClass().getDeclaredField("stage");
        stageField.setAccessible(true);
        stageField.setInt(state, stage);
    }

    @Test
    @DisplayName("Некорректный ввод на этапе 2")
    void invalidInputStage2() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("5", "♥", 5));
        bus.move(session1, "red");

        assertEquals("Введи higher или lower.", bus.move(session1, "вверх"));
    }

    @Test
    @DisplayName("Некорректный ввод на этапе 3")
    void invalidInputStage3() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("5", "♥", 5), new Card("10", "♠", 10));
        bus.move(session1, "red");
        bus.move(session1, "higher");

        assertEquals("Введи inside или outside.", bus.move(session1, "сбоку"));
    }

    @Test
    @DisplayName("Некорректный ввод на этапе 4")
    void invalidInputStage4() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("2", "♥", 2),
                new Card("5", "♠", 5),
                new Card("K", "♦", 13),
                new Card("A", "♣", 11));
        bus.move(session1, "red");
        bus.move(session1, "higher");
        bus.move(session1, "outside");

        assertEquals("Введи hearts, diamonds, clubs или spades.", bus.move(session1, "spade"));
    }

    @Test
    @DisplayName("null на первом этапе считается ошибкой ввода")
    void nullInputStage1() {
        bus.start(session1);

        assertEquals("Введи red или black.", bus.move(session1, null));
    }

    @Test
    @DisplayName("Карта того же значения пропускается на этапе 2")
    void duplicateValueIsSkipped() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("5", "♥", 5),
                new Card("5", "♠", 5),
                new Card("10", "♦", 10));
        bus.move(session1, "red");

        String result = bus.move(session1, "higher");

        assertTrue(result.contains("✅ Верно! Карта: 10♦"), result);
        assertTrue(result.contains("Этап 3/4"), result);
    }

    @Test
    @DisplayName("Чёрная карта на первом этапе")
    void blackCardWinsFirstStage() throws Exception {
        bus.start(session1);
        setNextCards(USER_1, new Card("7", "♣", 7));

        String result = bus.move(session1, "black");

        assertTrue(result.contains("✅ Верно!"), result);
    }

    @Test
    @DisplayName("Масть можно ввести символом")
    void suitSymbolIsAccepted() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("2", "♥", 2),
                new Card("5", "♠", 5),
                new Card("K", "♦", 13),
                new Card("A", "♣", 11));
        bus.move(session1, "red");
        bus.move(session1, "higher");
        bus.move(session1, "outside");

        String result = bus.move(session1, "♣");

        assertTrue(result.contains("Ты выиграл!"), result);
    }

    @Test
    @DisplayName("Картинки имеют правильный вес")
    void faceCardsHaveValue() throws Exception {
        bus.start(session1);
        setNextCards(USER_1,
                new Card("J", "♥", 10),
                new Card("Q", "♠", 10));
        bus.move(session1, "red");

        String result = bus.move(session1, "higher");

        assertTrue(result.contains("✅ Верно! Карта: Q♠"), result);
    }

    @Test
    @DisplayName("Неизвестный этап даёт ошибку состояния")
    void unknownStageReturnsError() throws Exception {
        bus.start(session1);
        setStage(USER_1, 4);

        String result = bus.move(session1, "red");

        assertEquals("Ошибка состояния, начни заново: /cancel → /play", result);
    }
}