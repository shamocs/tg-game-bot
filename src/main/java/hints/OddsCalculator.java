package hints;

import games.Card;
import games.Deck;
import games.ScoreCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * Считает вероятность перебора при доборе одной карты
 * по оставшейся колоде с учётом известных карт.
 */
public final class OddsCalculator {

    private OddsCalculator() {}

    /**
     * @param hand       карты игрока
     * @param knownCards карты игрока и открытая карта дилера
     * @return вероятность перебора в процентах, 0..100
     */
    public static int bustChancePercent(List<Card> hand, List<Card> knownCards) {
        List<Card> remaining = new ArrayList<>(new Deck().cards);
        for (Card known : knownCards) {
            removeOne(remaining, known);
        }
        if (remaining.isEmpty()) {
            return 0;
        }

        int bust = 0;
        for (Card card : remaining) {
            List<Card> next = new ArrayList<>(hand);
            next.add(card);
            if (ScoreCalculator.score(next) > 21) {
                bust++;
            }
        }
        return (int) Math.round(100.0 * bust / remaining.size());
    }

    private static void removeOne(List<Card> cards, Card target) {
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            if (card.getRank().equals(target.getRank())
                    && card.getSuit().equals(target.getSuit())) {
                cards.remove(i);
                return;
            }
        }
    }
}
