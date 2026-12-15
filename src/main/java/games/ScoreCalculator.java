package games;

import java.util.List;

public final class ScoreCalculator {

    private ScoreCalculator() {
    }

    public static int score(List<Card> cards) {
        if (cards == null || cards.isEmpty()) {
            return 0;
        }

        int score = 0;
        int aces = 0;

        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            score = score + card.getPoints();
            if (card.getPoints() == 11) {
                aces = aces + 1;
            }
        }

        while (score > 21 && aces > 0) {
            score = score - 10;
            aces = aces - 1;
        }

        return score;
    }
}
