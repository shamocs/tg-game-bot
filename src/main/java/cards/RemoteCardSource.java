package cards;

import games.Card;

/**
 * Карты из внешнего Deck of Cards API.
 */
public final class RemoteCardSource implements CardSource {

    private final DeckOfCardsClient client;

    public RemoteCardSource(DeckOfCardsClient client) {
        this.client = client;
    }

    public RemoteCardSource() {
        this(new HttpDeckOfCardsClient());
    }

    @Override
    public String name() {
        return "внешняя";
    }

    @Override
    public Card draw() {
        Card card = client.drawRemote();
        if (card == null) {
            throw new IllegalStateException("Внешний источник вернул null");
        }
        return card;
    }

    @Override
    public void reset() {
        // Внешний API выдаёт карты из новой колоды на каждый запрос,
        // поэтому сбрасывать нечего.
    }
}
