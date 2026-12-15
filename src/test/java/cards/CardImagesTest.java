package cards;

import games.Card;
import games.Deck;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardImagesTest {

    private static final String BASE = "https://deckofcardsapi.com/static/img/";

    @Test
    void buildsUrlFromCard() {
        assertEquals(BASE + "AS.png", CardImages.url(new Card("A", "♠️", 11)));
        assertEquals(BASE + "AH.png", CardImages.url(new Card("A", "♥️", 11)));
        assertEquals(BASE + "JD.png", CardImages.url(new Card("J", "♦️", 10)));
        assertEquals(BASE + "QC.png", CardImages.url(new Card("Q", "♣️", 10)));
    }

    @Test
    void tenIsEncodedAsZero() {
        assertEquals(BASE + "0S.png", CardImages.url("10", "♠️"));
        assertEquals(BASE + "0H.png", CardImages.url("10", "♥️"));
    }

    @Test
    void acceptsSuitWithoutVariationSelector() {
        assertEquals(BASE + "2S.png", CardImages.url("2", "♠"));
        assertEquals(BASE + "9H.png", CardImages.url("9", "♥"));
    }

    @Test
    void returnsNullForUnknownCombination() {
        assertNull(CardImages.url("11", "♠️"));
        assertNull(CardImages.url("A", "★"));
        assertNull(CardImages.url(new Card("A", "★", 11)));
        assertNull(CardImages.url((Card) null));
        assertNull(CardImages.url(null, "♠️"));
        assertNull(CardImages.url("A", null));
    }

    @Test
    void everyDeckCardHasImage() {
        Deck deck = new Deck();
        for (int i = 0; i < deck.cards.size(); i++) {
            Card card = deck.cards.get(i);
            assertTrue(CardImages.url(card) != null, "нет картинки для " + card);
        }
    }

    @Test
    void backUrlIsKnown() {
        assertEquals(BASE + "back.png", CardImages.backUrl());
    }
}
