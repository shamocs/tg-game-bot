package cards;

import games.Card;
import games.Deck;

/**
 * Локальная колода на основе {@link Deck}. При опустении создаёт новую.
 */
public final class LocalCardSource implements CardSource {

    private Deck deck;

    public LocalCardSource() {
        this.deck = newDeck();
    }

    @Override
    public String name() {
        return "локальная";
    }

    @Override
    public Card draw() {
        if (deck.isEmpty()) {
            deck = newDeck();
        }
        return deck.draw();
    }

    @Override
    public void reset() {
        deck = newDeck();
    }

    private static Deck newDeck() {
        Deck deck = new Deck();
        deck.shuffle();
        return deck;
    }
}
