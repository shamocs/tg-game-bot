package cards;

import games.Card;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HttpDeckOfCardsClientTest {

    @Test
    void parsesCardFromApiResponse() {
        String json = "{\"success\": true, \"cards\": [{" +
                "\"code\": \"0H\", \"image\": \"https://deckofcardsapi.com/static/img/0H.png\"," +
                "\"value\": \"10\", \"suit\": \"HEARTS\"}], \"deck_id\": \"x\"}";

        Card card = HttpDeckOfCardsClient.parse(json);

        assertEquals("10", card.getRank());
        assertEquals("♥️", card.getSuit());
        assertEquals(10, card.getPoints());
    }

    @Test
    void mapsFaceCardsAndAces() {
        assertEquals("A", HttpDeckOfCardsClient.parse(response("\"ACE\"", "\"SPADES\"")).getRank());
        assertEquals(11, HttpDeckOfCardsClient.parse(response("\"ACE\"", "\"SPADES\"")).getPoints());

        Card jack = HttpDeckOfCardsClient.parse(response("\"JACK\"", "\"DIAMONDS\""));
        assertEquals("J", jack.getRank());
        assertEquals("♦️", jack.getSuit());
        assertEquals(10, jack.getPoints());

        assertEquals("Q", HttpDeckOfCardsClient.parse(response("\"QUEEN\"", "\"CLUBS\"")).getRank());
        assertEquals("K", HttpDeckOfCardsClient.parse(response("\"KING\"", "\"HEARTS\"")).getRank());
    }

    @Test
    void failsOnBrokenResponse() {
        assertThrows(IllegalStateException.class, () -> HttpDeckOfCardsClient.parse("{}"));
        assertThrows(IllegalStateException.class, () -> HttpDeckOfCardsClient.parse(null));
        assertThrows(IllegalStateException.class,
                () -> HttpDeckOfCardsClient.parse(response("\"ACE\"", "\"STARS\"")));
        assertThrows(IllegalStateException.class,
                () -> HttpDeckOfCardsClient.parse(response("\"11\"", "\"SPADES\"")));
    }

    private static String response(String value, String suit) {
        return "{\"success\": true, \"cards\": [{\"value\": " + value + ", \"suit\": " + suit + "}]}";
    }

    @Test
    void parsesNumberCards() {
        Card two = HttpDeckOfCardsClient.parse(response("\"2\"", "\"SPADES\""));
        assertEquals("2", two.getRank());
        assertEquals(2, two.getPoints());

        Card seven = HttpDeckOfCardsClient.parse(response("\"7\"", "\"HEARTS\""));
        assertEquals("7", seven.getRank());
        assertEquals(7, seven.getPoints());
    }

    @Test
    void brokenUrlFailsWithoutNetwork() {
        HttpDeckOfCardsClient client = new HttpDeckOfCardsClient("not a url");

        assertThrows(IllegalStateException.class, client::drawRemote);
    }
}
