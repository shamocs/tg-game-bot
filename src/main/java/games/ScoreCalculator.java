package games;

import java.util.List;

/**
 * Подсчёт очков руки в блэкджеке.
 * Общий для игры и для подсказки: туз 11, при переборе понижается до 1.
 */
public final class ScoreCalculator {

    private ScoreCalculator() {}

    public static int score(List<Card> cards) {
        if (cards == null || cards.isEmpty()) {
            return 0;
        }
        int sum = 0;
        int aces = 0;
        for (Card card : cards) {
            sum += card.getPoints();
            if (card.getPoints() == 11) {
                aces++;
            }
        }
        while (sum > 21 && aces > 0) {
            sum -= 10;
            aces--;
        }
        return sum;
    }
}
