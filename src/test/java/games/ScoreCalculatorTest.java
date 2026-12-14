package games;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScoreCalculatorTest {

    private static Card card(String rank, int points) {
        return new Card(rank, "♠️", points);
    }

    private static List<Card> hand(Card... cards) {
        return new ArrayList<>(List.of(cards));
    }

    @Test
    void emptyHandIsZero() {
        assertEquals(0, ScoreCalculator.score(List.of()));
        assertEquals(0, ScoreCalculator.score(null));
    }

    @Test
    void simpleHand() {
        assertEquals(17, ScoreCalculator.score(hand(card("10", 10), card("7", 7))));
        assertEquals(20, ScoreCalculator.score(hand(card("A", 11), card("9", 9))));
    }

    @Test
    void aceIsElevenUntilBust() {
        assertEquals(21, ScoreCalculator.score(hand(card("A", 11), card("K", 10))));
        assertEquals(12, ScoreCalculator.score(hand(card("A", 11), card("A", 11))));
        assertEquals(13, ScoreCalculator.score(hand(card("A", 11), card("A", 11), card("A", 11))));
    }

    @Test
    void bustStaysAboveTwentyOne() {
        assertEquals(25, ScoreCalculator.score(hand(card("10", 10), card("10", 10), card("5", 5))));
        assertEquals(23, ScoreCalculator.score(hand(card("K", 10), card("Q", 10), card("3", 3))));
    }
}
