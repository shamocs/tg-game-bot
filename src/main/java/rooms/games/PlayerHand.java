package rooms.games;

import games.Card;

import java.util.ArrayList;
import java.util.List;

public class PlayerHand {
    private final List<Card> cards = new ArrayList<>();
    private HandStatus status = HandStatus.ACTIVE;

    public List<Card> getCards() {
        return cards;
    }

    public HandStatus getStatus() {
        return status;
    }

    public void setStatus(HandStatus status) {
        this.status = status;
    }

    public void addCard(Card card) {
        cards.add(card);
    }
}