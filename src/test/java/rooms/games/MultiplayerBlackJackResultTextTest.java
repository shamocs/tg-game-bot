package rooms.games;

import games.Card;
import games.Deck;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import rooms.PlayerResult;
import rooms.PlayerView;
import rooms.RoomUpdate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Проверяет, что игроки видят, кто выиграл:
 * общий блок «Итоги» и личный результат в конце партии.
 */
@DisplayName("MultiplayerBlackJack: объявление победителя")
class MultiplayerBlackJackResultTextTest {

    private static final long P1 = 111L;
    private static final long P2 = 222L;

    @Test
    @DisplayName("В общем тексте есть победитель и проигравший")
    void broadcastAnnouncesWinnerAndLoser() {
        TestRoomContext room = twoPlayers();
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        game.start(room);

        MultiplayerBlackJackState state = state(room);
        setHand(state, P1, 10, 10);      // 20
        setHand(state, P2, 10, 5);       // 15
        setDealer(state, 10, 8);         // 18

        game.move(room, P1, "хватит");
        RoomUpdate finish = game.move(room, P2, "хватит");

        assertTrue(finish.finished());
        assertEquals(PlayerResult.WIN, finish.results().get(P1));
        assertEquals(PlayerResult.LOSS, finish.results().get(P2));

        assertTrue(finish.broadcast().contains("🏆 Итоги:"), finish.broadcast());
        assertTrue(finish.broadcast().contains("Егор: 20 очков — победа"), finish.broadcast());
        assertTrue(finish.broadcast().contains("Данил: 15 очков — поражение"), finish.broadcast());
    }

    @Test
    @DisplayName("Личное сообщение победителя и проигравшего")
    void personalMessagesAnnounceOwnResult() {
        TestRoomContext room = twoPlayers();
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        game.start(room);

        MultiplayerBlackJackState state = state(room);
        setHand(state, P1, 10, 10);
        setHand(state, P2, 10, 5);
        setDealer(state, 10, 8);

        game.move(room, P1, "хватит");
        RoomUpdate finish = game.move(room, P2, "хватит");

        assertTrue(finish.personal().get(P1).contains("🎉 Вы выиграли!"), finish.personal().get(P1));
        assertTrue(finish.personal().get(P2).contains("😞 Вы проиграли."), finish.personal().get(P2));
    }

    @Test
    @DisplayName("Ничья объявляется и в общем, и в личном тексте")
    void drawIsAnnounced() {
        TestRoomContext room = twoPlayers();
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        game.start(room);

        MultiplayerBlackJackState state = state(room);
        setHand(state, P1, 10, 8);       // 18
        setHand(state, P2, 10, 9);       // 19
        setDealer(state, 10, 8);         // 18

        game.move(room, P1, "хватит");
        RoomUpdate finish = game.move(room, P2, "хватит");

        assertEquals(PlayerResult.DRAW, finish.results().get(P1));
        assertTrue(finish.broadcast().contains("ничья"), finish.broadcast());
        assertTrue(finish.personal().get(P1).contains("🤝 Ничья."), finish.personal().get(P1));
    }

    @Test
    @DisplayName("Перебор показывается как поражение")
    void bustIsShownAsLoss() {
        TestRoomContext room = twoPlayers();
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        game.start(room);

        MultiplayerBlackJackState state = state(room);
        setHand(state, P1, 10, 9);       // 19
        setHand(state, P2, 10, 10);      // 20
        setDealer(state, 10, 8);         // 18
        state.deck = deckAlways(5);      // 19 + 5 = 24

        RoomUpdate afterBust = game.move(room, P1, "взять");
        assertFalse(afterBust.finished());

        RoomUpdate finish = game.move(room, P2, "хватит");

        assertEquals(PlayerResult.LOSS, finish.results().get(P1));
        assertTrue(finish.broadcast().contains("перебор — поражение"), finish.broadcast());
        assertTrue(finish.personal().get(P1).contains("Вы проиграли"), finish.personal().get(P1));
    }

    @Test
    @DisplayName("Пока партия идёт, блока итогов нет")
    void noResultsBeforeFinish() {
        TestRoomContext room = twoPlayers();
        MultiplayerBlackJack game = new MultiplayerBlackJack();

        RoomUpdate start = game.start(room);

        assertFalse(start.broadcast().contains("Итоги"), start.broadcast());
        assertFalse(start.broadcast().contains("победа"), start.broadcast());
    }

    // ------------------------------------------------------------------

    private static TestRoomContext twoPlayers() {
        return new TestRoomContext("ROOM", "blackjack", List.of(
                new PlayerView(P1, "Егор", true),
                new PlayerView(P2, "Данил", true)
        ));
    }

    private static MultiplayerBlackJackState state(TestRoomContext room) {
        return (MultiplayerBlackJackState) room.getGameState();
    }

    private static void setHand(MultiplayerBlackJackState state, long id, int... points) {
        PlayerHand hand = state.hands.get(id);
        hand.getCards().clear();
        for (int point : points) {
            hand.addCard(card(point));
        }
    }

    private static void setDealer(MultiplayerBlackJackState state, int... points) {
        state.dealerCards.clear();
        for (int point : points) {
            state.dealerCards.add(card(point));
        }
    }

    private static Card card(int points) {
        String rank = points == 11 ? "A" : points == 10 ? "10" : String.valueOf(points);
        return new Card(rank, "♠", points);
    }

    private static Deck deckAlways(int points) {
        return new Deck() {
            @Override
            public Card draw() {
                return card(points);
            }
        };
    }
}