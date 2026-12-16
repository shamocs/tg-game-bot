package rooms.games;

import games.Card;
import games.Deck;
import org.junit.jupiter.api.Test;
import rooms.PlayerResult;
import rooms.PlayerView;
import rooms.RoomUpdate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultiplayerBlackJackTest {

    @Test
    void startDealsCardsAndSetsFirstTurn() {
        long p1 = 1;
        long p2 = 2;
        long p3 = 3;

        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext(
                "ROOM1",
                "blackjack",
                List.of(
                        new PlayerView(p1, "Саня", true),
                        new PlayerView(p2, "Петя", true),
                        new PlayerView(p3, "Наблюдатель", false)
                )
        );

        RoomUpdate update = game.start(room);

        assertFalse(update.finished());
        assertEquals(p1, update.currentPlayerId());
        assertTrue(update.results().isEmpty());
        assertNotNull(update.broadcast());
        assertTrue(update.broadcast().contains("Саня"));
        assertTrue(update.broadcast().contains("Петя"));
        assertFalse(update.broadcast().contains("Наблюдатель"));

        assertTrue(update.personal().containsKey(p1));
        assertTrue(update.personal().containsKey(p2));
        assertFalse(update.personal().containsKey(p3));

        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        assertEquals(2, state.turnOrder.size());
        assertEquals(2, state.hands.get(p1).getCards().size());
        assertEquals(2, state.hands.get(p2).getCards().size());
        assertEquals(2, state.dealerCards.size());
    }

    @Test
    void wrongTurnAndInvalidInputDoNotAdvanceTurn() {
        long p1 = 1;
        long p2 = 2;

        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext(
                "ROOM2",
                "blackjack",
                List.of(
                        new PlayerView(p1, "Игрок 1", true),
                        new PlayerView(p2, "Игрок 2", true)
                )
        );
        game.start(room);

        // Ходит p1, но пытается сходить p2
        RoomUpdate wrongPlayer = game.move(room, p2, "взять");
        assertFalse(wrongPlayer.finished());
        assertEquals(p1, wrongPlayer.currentPlayerId());
        assertTrue(wrongPlayer.personal().get(p2).contains("Сейчас ход игрока Игрок 1"));

        // p1 пишет непонятную команду
        RoomUpdate badCommand = game.move(room, p1, "прыгнуть");
        assertFalse(badCommand.finished());
        assertEquals(p1, badCommand.currentPlayerId());
        assertTrue(badCommand.personal().get(p1).contains("взять"));
        assertTrue(badCommand.personal().get(p1).contains("хватит"));
    }

    @Test
    void standAndHitUntilBustThenDealerPlays() {
        long p1 = 1;
        long p2 = 2;

        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext(
                "ROOM3",
                "blackjack",
                List.of(
                        new PlayerView(p1, "Игрок 1", true),
                        new PlayerView(p2, "Игрок 2", true)
                )
        );
        game.start(room);

        // Подменим состояние так, чтобы у p2 был почти перебор и колода гарантированно дала перебор
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        state.hands.get(p2).getCards().clear();
        state.hands.get(p2).addCard(new Card("10", "♠", 10));
        state.hands.get(p2).addCard(new Card("9", "♥", 9)); // 19 очков

        state.deck = new Deck() {
            @Override
            public Card draw() {
                return new Card("5", "♦", 5); // 19 + 5 = 24 -> перебор
            }
        };

        // p1 останавливается -> ход переходит p2
        RoomUpdate afterFirst = game.move(room, p1, "хватит");
        assertFalse(afterFirst.finished());
        assertEquals(p2, afterFirst.currentPlayerId());
        assertEquals(HandStatus.STOOD, state.hands.get(p1).getStatus());

        // p2 берёт карту -> перебор -> партия заканчивается, ходит дилер, выдаются итоги
        RoomUpdate afterSecond = game.move(room, p2, "взять");
        assertTrue(afterSecond.finished());
        assertNull(afterSecond.currentPlayerId());
        assertEquals(HandStatus.BUST, state.hands.get(p2).getStatus());
        assertTrue(state.dealerPlayed);
        assertEquals(PlayerResult.LOSS, afterSecond.results().get(p2));
        assertTrue(afterSecond.results().containsKey(p1));
    }

    @Test
    void playerLeaveMarksLossAndFinishesWhenAllLeave() {
        long p1 = 1;
        long p2 = 2;

        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext(
                "ROOM4",
                "blackjack",
                List.of(
                        new PlayerView(p1, "Игрок 1", true),
                        new PlayerView(p2, "Игрок 2", true)
                )
        );
        game.start(room);

        // Выходит текущий ходящий (p1) -> ход переходит p2, p1 получает LOSS
        RoomUpdate leaveOne = game.leave(room, p1);
        assertFalse(leaveOne.finished());
        assertEquals(p2, leaveOne.currentPlayerId());
        assertEquals(PlayerResult.LOSS, leaveOne.results().get(p1));

        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        assertEquals(HandStatus.LEFT, state.hands.get(p1).getStatus());

        // Выходит второй игрок (p2) -> активных больше нет, партия завершается
        RoomUpdate leaveTwo = game.leave(room, p2);
        assertTrue(leaveTwo.finished());
        assertNull(leaveTwo.currentPlayerId());
        assertEquals(PlayerResult.LOSS, leaveTwo.results().get(p2));
    }

    @Test
    void personalMessagesDoNotLeakOtherPlayersCards() {
        long alice = 10;
        long bob = 20;

        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext(
                "ROOM5",
                "blackjack",
                List.of(
                        new PlayerView(alice, "Алиса", true),
                        new PlayerView(bob, "Боб", true)
                )
        );
        RoomUpdate start = game.start(room);

        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        state.hands.get(alice).getCards().clear();
        state.hands.get(alice).addCard(new Card("K", "♠", 10));
        state.hands.get(alice).addCard(new Card("7", "♠", 7));

        state.hands.get(bob).getCards().clear();
        state.hands.get(bob).addCard(new Card("2", "♣", 2));
        state.hands.get(bob).addCard(new Card("3", "♣", 3));

        // Пересоберём персональные сообщения через ход
        RoomUpdate afterMove = game.move(room, alice, "хватит");
        String bobPersonal = afterMove.personal().get(bob);

        assertNotNull(bobPersonal);
        assertTrue(bobPersonal.contains("2♣") || bobPersonal.contains("2"));
        assertFalse(bobPersonal.contains("K♠"));
        assertFalse(bobPersonal.contains("7♠"));

        String hiddenDealerCard = state.dealerCards.get(1).toString();
        assertFalse(start.broadcast().contains(hiddenDealerCard));
    }

    @Test
    void moveWithoutStartedGameReportsError() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("EMPTY", "blackjack",
                List.of(new PlayerView(1, "Игрок", true)));

        RoomUpdate update = game.move(room, 1, "взять");

        assertFalse(update.finished());
        assertTrue(update.personal().get(1L).contains("недоступно"));
    }

    @Test
    void moveAfterFinishReportsError() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("FIN", "blackjack",
                List.of(new PlayerView(1, "Игрок", true)));
        game.start(room);
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        state.finished = true;

        RoomUpdate update = game.move(room, 1, "взять");

        assertTrue(update.finished());
        assertTrue(update.personal().get(1L).contains("недоступно"));
    }

    @Test
    void nullInputDoesNotAdvanceTurn() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("NULL", "blackjack",
                List.of(new PlayerView(1, "Игрок", true)));
        game.start(room);

        RoomUpdate update = game.move(room, 1, null);

        assertFalse(update.finished());
        assertEquals(1L, update.currentPlayerId());
        assertTrue(update.personal().get(1L).contains("взять"));
    }

    @Test
    void leaveWithoutStartedGameFinishesWithLoss() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("LEAVE", "blackjack",
                List.of(new PlayerView(1, "Игрок", true)));

        RoomUpdate update = game.leave(room, 1);

        assertTrue(update.finished());
        assertEquals(PlayerResult.LOSS, update.results().get(1L));
    }

    @Test
    void leaveNotCurrentPlayerKeepsGameRunning() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("NOTCUR", "blackjack",
                List.of(
                        new PlayerView(1, "Первый", true),
                        new PlayerView(2, "Второй", true)
                ));
        game.start(room);

        RoomUpdate update = game.leave(room, 2);

        assertFalse(update.finished());
        assertEquals(1L, update.currentPlayerId());
        assertEquals(PlayerResult.LOSS, update.results().get(2L));
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        assertEquals(HandStatus.LEFT, state.hands.get(2L).getStatus());
    }

    @Test
    void leaveUnknownPlayerDoesNotCrash() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("GHOST", "blackjack",
                List.of(new PlayerView(1, "Первый", true)));
        game.start(room);

        RoomUpdate update = game.leave(room, 999);

        assertFalse(update.finished());
        assertEquals(PlayerResult.LOSS, update.results().get(999L));
        assertEquals(1L, update.currentPlayerId());
    }

    @Test
    void unknownCurrentTurnUsesGenericName() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("BOUNDS", "blackjack",
                List.of(new PlayerView(1, "Первый", true)));
        game.start(room);
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        state.currentIndex = 10;

        RoomUpdate update = game.move(room, 1, "хватит");

        assertFalse(update.finished());
        assertTrue(update.personal().get(1L).contains("другого игрока"));
    }

    @Test
    void equalScoresGiveDraw() {
        MultiplayerBlackJack game = new MultiplayerBlackJack();
        TestRoomContext room = new TestRoomContext("DRAW", "blackjack",
                List.of(
                        new PlayerView(1, "Первый", true),
                        new PlayerView(2, "Второй", true)
                ));
        game.start(room);

        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        state.hands.get(1L).getCards().clear();
        state.hands.get(1L).addCard(new Card("10", "♠", 10));
        state.hands.get(1L).addCard(new Card("8", "♥", 8));

        state.hands.get(2L).getCards().clear();
        state.hands.get(2L).addCard(new Card("10", "♣", 10));
        state.hands.get(2L).addCard(new Card("8", "♦", 8));

        state.dealerCards.clear();
        state.dealerCards.add(new Card("10", "♦", 10));
        state.dealerCards.add(new Card("8", "♣", 8));

        game.move(room, 1, "хватит");
        RoomUpdate finish = game.move(room, 2, "хватит");

        assertTrue(finish.finished());
        assertEquals(PlayerResult.DRAW, finish.results().get(1L));
        assertEquals(PlayerResult.DRAW, finish.results().get(2L));
        assertTrue(finish.personal().get(1L).contains("Ничья."));
    }
}