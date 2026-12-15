package cards;

import games.Card;

public final class RemoteCardSource implements CardSource {

    private final DeckOfCardsClient client;

    public RemoteCardSource() {
        this(new HttpDeckOfCardsClient());
    }

    public RemoteCardSource(DeckOfCardsClient client) {
        this.client = client;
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
    }
}
