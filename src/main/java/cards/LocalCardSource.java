package cards;

import games.Card;
import games.Deck;

public final class LocalCardSource implements CardSource {

    private Deck deck;

    public LocalCardSource() {
        this.deck = createDeck();
    }

    @Override
    public String name() {
        return "локальная";
    }

    @Override
    public Card draw() {
        if (deck.isEmpty()) {
            deck = createDeck();
        }
        return deck.draw();
    }

    @Override
    public void reset() {
        deck = createDeck();
    }

    private static Deck createDeck() {
        Deck deck = new Deck();
        deck.shuffle();
        return deck;
    }
}
