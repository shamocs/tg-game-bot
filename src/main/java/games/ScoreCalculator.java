package games;

import java.util.List;

/**
 * Подсчёт очков руки в блэкджеке. Общий для игры и подсказки.
 */
public final class ScoreCalculator {

    private ScoreCalculator() {
    }

    /** Очки руки: туз 11, при переборе понижается до 1. */
    public static int score(List<Card> cards) {
        if (cards == null || cards.isEmpty()) {
            return 0;
        }
        int score = 0;
        int aces = 0;
        for (Card card : cards) {
            score += card.getPoints();
            if (card.getPoints() == 11) {
                aces++;
            }
        }
        while (score > 21 && aces > 0) {
            score -= 10;
            aces--;
        }
        return score;
    }
}
