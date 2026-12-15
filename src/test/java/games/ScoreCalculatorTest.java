package games;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ScoreCalculator: очки руки в блэкджеке")
class ScoreCalculatorTest {

    private static Card card(int points) {
        String rank = points == 11 ? "A" : points == 10 ? "10" : String.valueOf(points);
        return new Card(rank, "♠", points);
    }

    @Test
    @DisplayName("Пустая рука даёт 0")
    void emptyHandIsZero() {
        assertEquals(0, ScoreCalculator.score(List.of()));
        assertEquals(0, ScoreCalculator.score(null));
    }

    @Test
    @DisplayName("Сумма обычных карт")
    void sumsPlainCards() {
        assertEquals(10 + 7, ScoreCalculator.score(List.of(card(10), card(7))));
    }

    @Test
    @DisplayName("Туз считается как 11, если нет перебора")
    void aceCountsElevenWithoutBust() {
        assertEquals(11 + 6, ScoreCalculator.score(List.of(card(11), card(6))));
    }

    @Test
    @DisplayName("Туз понижается до 1 при переборе")
    void aceDropsToOneOnBust() {
        assertEquals(11 + 10 + 10 - 10, ScoreCalculator.score(List.of(card(11), card(10), card(10))));
    }

    @Test
    @DisplayName("Два туза: один 11, второй 1 при необходимости")
    void twoAces() {
        assertEquals(12, ScoreCalculator.score(List.of(card(11), card(11))));
    }
}
