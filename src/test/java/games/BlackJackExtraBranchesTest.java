package games;

import botservices.GameSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlackJackExtraBranchesTest {

    private BlackJack game;
    private GameSession session;

    @BeforeEach
    void setUp() {
        game = new BlackJack();
        session = new GameSession(1L);
    }

    private BlackJackState start() {
        game.start(session);
        return (BlackJackState) session.getGameContext();
    }

    private static void setPlayer(BlackJackState state, Card... cards) {
        state.playerCards.clear();
        for (Card card : cards) {
            state.playerCards.add(card);
        }
    }

    private static void setDealer(BlackJackState state, Card... cards) {
        state.dealerCards.clear();
        for (Card card : cards) {
            state.dealerCards.add(card);
        }
    }

    private static void setDeck(BlackJackState state, Card... cards) {
        state.deck = new Deck();
        state.deck.cards.clear();
        for (Card card : cards) {
            state.deck.cards.add(card);
        }
    }

    @Test
    void moveWithoutGameShowsError() {
        assertEquals("Ошибка: игра не найдена.", game.move(session, "взять"));
    }

    @Test
    void hitWithoutBustAsksAgain() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("2", "♥", 2));
        setDeck(state, new Card("5", "♦", 5));

        String result = game.move(session, "взять");

        assertTrue(result.contains("17"));
        assertTrue(result.contains("Ещё 'взять' или 'хватит'?"));
    }

    @Test
    void hitWithBustLoses() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("K", "♥", 10));
        setDeck(state, new Card("5", "♦", 5));

        String result = game.move(session, "взять");

        assertTrue(result.contains("Перебор! Ты проиграл."));
    }

    @Test
    void dealerBustWins() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("8", "♥", 8));
        setDealer(state, new Card("10", "♣", 10), new Card("6", "♦", 6));
        setDeck(state, new Card("10", "♦", 10));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Дилер перебрал! Ты выиграл!"));
    }

    @Test
    void playerTwentyOneWins() {
        BlackJackState state = start();
        setPlayer(state, new Card("A", "♠", 11), new Card("K", "♥", 10));
        setDealer(state, new Card("10", "♣", 10), new Card("8", "♦", 8));
        setDeck(state, new Card("2", "♦", 2));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Ты выиграл!"));
    }

    @Test
    void dealerWithMorePointsWins() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("6", "♥", 6));
        setDealer(state, new Card("10", "♣", 10), new Card("8", "♦", 8));
        setDeck(state, new Card("2", "♦", 2));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Дилер выиграл."));
    }

    @Test
    void dealerTwentyOneWins() {
        BlackJackState state = start();
        setPlayer(state, new Card("K", "♠", 10), new Card("Q", "♥", 10));
        setDealer(state, new Card("A", "♣", 11), new Card("K", "♦", 10));
        setDeck(state, new Card("2", "♦", 2));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Дилер выиграл."));
    }

    @Test
    void equalPointsIsDraw() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("8", "♥", 8));
        setDealer(state, new Card("10", "♣", 10), new Card("8", "♦", 8));
        setDeck(state, new Card("2", "♦", 2));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Ничья."));
    }

    @Test
    void dealerDrawsUntilSeventeen() {
        BlackJackState state = start();
        setPlayer(state, new Card("10", "♠", 10), new Card("9", "♥", 9));
        setDealer(state, new Card("10", "♣", 10), new Card("6", "♦", 6));
        setDeck(state, new Card("2", "♦", 2));

        String result = game.move(session, "хватит");

        assertTrue(result.contains("Карты дилера"));
        assertTrue(result.contains("18"));
    }
}
