package hints;

import games.Card;
import games.ScoreCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * Подсказывает ход в блэкджеке по текущей руке и открытой карте дилера.
 * Используется упрощённая базовая стратегия для «жёстких» рук: без удвоения и сплита.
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

        return decide(score, bustChance, dealerUpCard);
    }

    private Hint decide(int score, int bustChance, Card dealerUpCard) {
        int up = dealerUpCard == null ? 0 : dealerUpCard.getPoints();

        if (score >= 17) {
            return new Hint("хватит", bustChance, "у тебя " + score + " — добирать рискованно");
        }
        if (score <= 11) {
            return new Hint("взять", bustChance, "перебор невозможен");
        }
        if (score >= 13) {
            return weakDealer(up)
                    ? new Hint("хватит", bustChance, "у дилера слабая карта (" + up + ") — скорее всего переберёт")
                    : new Hint("взять", bustChance, "у дилера сильная карта (" + up + ") — нужно рискнуть");
        }
        // Ровно 12: стоим только против 4–6.
        if (up >= 4 && up <= 6) {
            return new Hint("хватит", bustChance, "12 против слабой карты дилера (" + up + ") — стой");
        }
        return new Hint("взять", bustChance, "12 против карты " + up + " лучше добрать");
    }

    /** Дилер слабый, если открыта 2–6: у него высокий шанс перебора. */
    private boolean weakDealer(int up) {
        return up >= 2 && up <= 6;
    }
}
