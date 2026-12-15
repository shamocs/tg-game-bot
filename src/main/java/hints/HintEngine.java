package hints;

import games.Card;
import games.ScoreCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * Подсказывает ход в блэкджеке по текущей руке и открытой карте дилера.
 * Ничего не меняет в игре.
 */
public final class HintEngine {

    public Hint hint(List<Card> playerCards, Card dealerUpCard) {
        int score = ScoreCalculator.score(playerCards);

        List<Card> known = new ArrayList<>(playerCards);
        if (dealerUpCard != null) {
            known.add(dealerUpCard);
        }
        int bustChance = OddsCalculator.bustChancePercent(playerCards, known);

        return new Hint(advice(score, bustChance, dealerUpCard), bustChance);
    }

    private String advice(int score, int bustChance, Card dealerUpCard) {
        if (score >= 21) {
            return "хватит";
        }
        if (score <= 11) {
            return "взять";
        }
        // Дилер слабый (2–6): игрок стоит уже с 12.
        if (dealerUpCard != null) {
            int up = dealerUpCard.getPoints();
            if (up >= 2 && up <= 6 && score >= 12) {
                return "хватит";
            }
        }
        return bustChance >= 50 ? "хватит" : "взять";
    }
}
