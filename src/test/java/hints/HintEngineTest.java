package hints;

import games.Card;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HintEngine: совет по ходу")
class HintEngineTest {

    private final HintEngine engine = new HintEngine();

    private static Card card(String rank, String suit, int points) {
        return new Card(rank, suit, points);
    }

    @Test
    @DisplayName("Много очков — совет хватит")
    void standsOnTwenty() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("10", "♥", 10)),
                card("5", "♦", 5));

        assertEquals("хватит", hint.advice());
    }

    @Test
    @DisplayName("Мало очков — совет взять")
    void hitsOnFive() {
        Hint hint = engine.hint(
                List.of(card("2", "♠", 2), card("3", "♥", 3)),
                card("10", "♦", 10));

        assertEquals("взять", hint.advice());
        assertEquals(0, hint.bustChancePercent());
    }

    @Test
    @DisplayName("21 — всегда хватит")
    void standsOnTwentyOne() {
        Hint hint = engine.hint(
                List.of(card("A", "♠", 11), card("10", "♥", 10)),
                card("5", "♦", 5));

        assertEquals("хватит", hint.advice());
    }

    @Test
    @DisplayName("12 против 4 — стой, хотя перебор всего около трети")
    void standsOnTwelveAgainstFour() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("2", "♥", 2)),
                card("4", "♦", 4));

        assertEquals("хватит", hint.advice());
        assertTrue(hint.bustChancePercent() < 50, "перебор меньше 50%, но совет — стой");
        assertTrue(hint.reason().contains("слаб"),
                "причина должна объяснять слабую карту дилера: " + hint.reason());
    }

    @Test
    @DisplayName("12 против 2 — берём, слабая карта дилера тут не спасает")
    void hitsOnTwelveAgainstTwo() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("2", "♥", 2)),
                card("2", "♦", 2));

        assertEquals("взять", hint.advice());
    }

    @Test
    @DisplayName("16 против 5 — стоим")
    void standsOnSixteenAgainstFive() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("6", "♥", 6)),
                card("5", "♦", 5));

        assertEquals("хватит", hint.advice());
    }

    @Test
    @DisplayName("16 против 10 — берём")
    void hitsOnSixteenAgainstTen() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("6", "♥", 6)),
                card("10", "♦", 10));

        assertEquals("взять", hint.advice());
    }

    @Test
    @DisplayName("Против слабой карты дилера стоит с 12")
    void standsOnTwelveAgainstWeakDealer() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("2", "♥", 2)),
                card("6", "♦", 6));

        assertEquals("хватит", hint.advice());
    }

    @Test
    @DisplayName("Против сильной карты дилера берёт с 12")
    void hitsOnTwelveAgainstStrongDealer() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("2", "♥", 2)),
                card("10", "♦", 10));

        assertEquals("взять", hint.advice());
    }

    @Test
    @DisplayName("Процент перебора всегда в диапазоне 0..100")
    void percentIsInRange() {
        Hint hint = engine.hint(
                List.of(card("10", "♠", 10), card("6", "♥", 6)),
                card("9", "♦", 9));

        assertTrue(hint.bustChancePercent() >= 0 && hint.bustChancePercent() <= 100);
    }
}
