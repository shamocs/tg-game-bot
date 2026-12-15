package hints;

import games.Card;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OddsCalculator: вероятность перебора")
class OddsCalculatorTest {

    private static Card card(String rank, String suit, int points) {
        return new Card(rank, suit, points);
    }

    @Test
    @DisplayName("С 5 очками перебор невозможен")
    void noBustOnFive() {
        List<Card> hand = List.of(card("2", "♠", 2), card("3", "♥", 3));

        int chance = OddsCalculator.bustChancePercent(hand, hand);

        assertEquals(0, chance);
    }

    @Test
    @DisplayName("С 20 очками почти любая карта даёт перебор")
    void highBustOnTwenty() {
        List<Card> hand = List.of(card("10", "♠", 10), card("10", "♥", 10));
        List<Card> known = List.of(hand.get(0), hand.get(1), card("5", "♦", 5));

        int chance = OddsCalculator.bustChancePercent(hand, known);

        assertTrue(chance > 90, "ожидалось >90, было " + chance);
    }

    @Test
    @DisplayName("С 16 очками перебор примерно на половине карт")
    void mediumBustOnSixteen() {
        List<Card> hand = List.of(card("10", "♠", 10), card("6", "♥", 6));
        List<Card> known = List.of(hand.get(0), hand.get(1), card("A", "♦", 11));

        int chance = OddsCalculator.bustChancePercent(hand, known);

        assertTrue(chance >= 40 && chance <= 70, "ожидалось 40..70, было " + chance);
    }

    @Test
    @DisplayName("Известные карты уменьшают колоду, но результат остаётся в 0..100")
    void chanceIsAlwaysInRange() {
        List<Card> hand = List.of(card("10", "♠", 10), card("7", "♥", 7));
        List<Card> known = List.of(hand.get(0), hand.get(1), card("9", "♦", 9));

        int chance = OddsCalculator.bustChancePercent(hand, known);

        assertTrue(chance >= 0 && chance <= 100);
    }
}
