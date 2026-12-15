package rooms.games;

import bot.Keyboards;
import games.Card;
import games.Deck;
import rooms.PlayerResult;
import rooms.PlayerView;
import rooms.RoomContext;
import rooms.RoomGame;
import rooms.RoomUpdate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MultiplayerBlackJack implements RoomGame {

    public MultiplayerBlackJack() {
    }

    public String gameId() {
        return "blackjack";
    }

    public RoomUpdate start(RoomContext room) {
        MultiplayerBlackJackState state = new MultiplayerBlackJackState();
        state.deck = new Deck();
        state.deck.shuffle();

        for (PlayerView pv : room.players()) {
            if (!pv.active()) {
                continue;
            }
            PlayerHand hand = new PlayerHand();
            hand.addCard(state.deck.draw());
            hand.addCard(state.deck.draw());
            state.hands.put(pv.chatId(), hand);
            state.turnOrder.add(pv.chatId());
        }

        state.dealerCards.add(state.deck.draw());
        state.dealerCards.add(state.deck.draw());
        state.currentIndex = 0;
        state.dealerPlayed = false;
        state.finished = false;

        room.setGameState(state);

        Long currentPlayerId = getCurrentPlayerId(state);
        String broadcast = makeBroadcast(room, state, currentPlayerId, Map.of());
        Map<Long, String> personal = makePersonal(room, state, currentPlayerId, null, null, Map.of());

        return new RoomUpdate(broadcast, personal, currentPlayerId, false, Map.of());
    }

    public RoomUpdate move(RoomContext room, long playerId, String input) {
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        if (state == null || state.finished) {
            Map<Long, String> err = new HashMap<>();
            err.put(playerId, "Сейчас это действие недоступно.");
            return new RoomUpdate(null, err, null, state != null && state.finished, Map.of());
        }

        Long currentPlayerId = getCurrentPlayerId(state);
        if (currentPlayerId == null || currentPlayerId != playerId) {
            String currentName = getPlayerName(room, currentPlayerId);
            Map<Long, String> err = new HashMap<>();
            err.put(playerId, "Сейчас ход игрока " + currentName + ".");
            return new RoomUpdate(null, err, currentPlayerId, false, Map.of());
        }

        String cmd = "";
        if (input != null) {
            cmd = input.trim().toLowerCase(Locale.ROOT);
        }

        PlayerHand hand = state.hands.get(playerId);
        String name = getPlayerName(room, playerId);
        String noteForActor = "";

        if (cmd.equals("взять")) {
            Card card = state.deck.draw();
            hand.addCard(card);
            int score = countScore(hand.getCards());
            room.logAction(playerId, name + " взял карту (" + score + ")");

            if (score > 21) {
                hand.setStatus(HandStatus.BUST);
                noteForActor = "Вы взяли " + card + ". Перебор (" + score + ").";
                moveToNextPlayer(state);
            } else {
                noteForActor = "Вы взяли " + card + ". Ваши карты: " + hand.getCards() + " (очки: " + score + ").";
            }
        } else if (cmd.equals("хватит")) {
            hand.setStatus(HandStatus.STOOD);
            int score = countScore(hand.getCards());
            room.logAction(playerId, name + " остановился на " + score);
            noteForActor = "Вы остановились на " + score + " очках.";
            moveToNextPlayer(state);
        } else {
            Map<Long, String> err = new HashMap<>();
            err.put(playerId, "Напиши \"взять\" или \"хватит\".");
            return new RoomUpdate(null, err, currentPlayerId, false, Map.of());
        }

        Map<Long, PlayerResult> results = new HashMap<>();
        checkAndFinishIfNeeded(state, results);

        Long nextPlayerId = getCurrentPlayerId(state);
        String broadcast = makeBroadcast(room, state, nextPlayerId, results);
        Map<Long, String> personal = makePersonal(room, state, nextPlayerId, playerId, noteForActor, results);

        return new RoomUpdate(broadcast, personal, nextPlayerId, state.finished, results);
    }

    public RoomUpdate leave(RoomContext room, long playerId) {
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        Map<Long, PlayerResult> results = new HashMap<>();
        results.put(playerId, PlayerResult.LOSS);

        Map<Long, String> personal = new HashMap<>();
        personal.put(playerId, "Вы вышли. Засчитано поражение.");

        if (state == null) {
            return new RoomUpdate(null, personal, null, true, results);
        }

        Long wasCurrent = getCurrentPlayerId(state);
        PlayerHand hand = state.hands.get(playerId);
        if (hand != null && hand.getStatus() != HandStatus.LEFT) {
            hand.setStatus(HandStatus.LEFT);
        }

        String name = getPlayerName(room, playerId);
        room.logAction(playerId, name + " вышел из партии");

        if (!state.finished && wasCurrent != null && wasCurrent == playerId) {
            moveToNextPlayer(state);
        }

        checkAndFinishIfNeeded(state, results);

        Long nextPlayerId = getCurrentPlayerId(state);
        String broadcast = makeBroadcast(room, state, nextPlayerId, results);
        Map<Long, String> allPersonal = makePersonal(room, state, nextPlayerId, playerId, "Вы вышли. Засчитано поражение.", results);

        return new RoomUpdate(broadcast, allPersonal, nextPlayerId, state.finished, results);
    }

    private void moveToNextPlayer(MultiplayerBlackJackState state) {
        state.currentIndex = state.currentIndex + 1;
        while (state.currentIndex < state.turnOrder.size()) {
            long id = state.turnOrder.get(state.currentIndex);
            PlayerHand h = state.hands.get(id);
            if (h != null && h.getStatus() == HandStatus.ACTIVE) {
                return;
            }
            state.currentIndex = state.currentIndex + 1;
        }
    }

    private Long getCurrentPlayerId(MultiplayerBlackJackState state) {
        if (state.finished) {
            return null;
        }
        if (state.currentIndex < 0 || state.currentIndex >= state.turnOrder.size()) {
            return null;
        }
        long id = state.turnOrder.get(state.currentIndex);
        PlayerHand h = state.hands.get(id);
        if (h == null || h.getStatus() != HandStatus.ACTIVE) {
            return null;
        }
        return id;
    }

    private boolean hasAnyActivePlayer(MultiplayerBlackJackState state) {
        for (PlayerHand h : state.hands.values()) {
            if (h.getStatus() == HandStatus.ACTIVE) {
                return true;
            }
        }
        return false;
    }

    private boolean hasAnyPlayerNotBustOrLeft(MultiplayerBlackJackState state) {
        for (PlayerHand h : state.hands.values()) {
            if (h.getStatus() == HandStatus.ACTIVE || h.getStatus() == HandStatus.STOOD) {
                return true;
            }
        }
        return false;
    }

    private void checkAndFinishIfNeeded(MultiplayerBlackJackState state, Map<Long, PlayerResult> results) {
        if (state.finished) {
            return;
        }

        boolean noActive = !hasAnyActivePlayer(state);
        boolean pastLastTurn = state.currentIndex >= state.turnOrder.size();

        if (!noActive && !pastLastTurn) {
            return;
        }

        if (hasAnyPlayerNotBustOrLeft(state) && !state.dealerPlayed) {
            while (countScore(state.dealerCards) <= 17) {
                state.dealerCards.add(state.deck.draw());
            }
            state.dealerPlayed = true;
        }

        state.finished = true;
        int dealerScore = countScore(state.dealerCards);
        boolean dealerBust = state.dealerPlayed && dealerScore > 21;

        for (Map.Entry<Long, PlayerHand> entry : state.hands.entrySet()) {
            long id = entry.getKey();
            PlayerHand h = entry.getValue();

            if (h.getStatus() == HandStatus.LEFT) {
                continue;
            }
            if (h.getStatus() == HandStatus.BUST) {
                results.put(id, PlayerResult.LOSS);
                continue;
            }
            if (!state.dealerPlayed || dealerBust) {
                results.put(id, PlayerResult.WIN);
                continue;
            }

            int playerScore = countScore(h.getCards());
            if (playerScore > dealerScore) {
                results.put(id, PlayerResult.WIN);
            } else if (playerScore < dealerScore) {
                results.put(id, PlayerResult.LOSS);
            } else {
                results.put(id, PlayerResult.DRAW);
            }
        }
    }

    private String makeBroadcast(RoomContext room, MultiplayerBlackJackState state,
                                 Long currentPlayerId, Map<Long, PlayerResult> results) {
        StringBuilder sb = new StringBuilder();

        if (state.finished && state.dealerPlayed) {
            sb.append("Дилер: ").append(state.dealerCards).append(" (очки: ").append(countScore(state.dealerCards)).append(")\n");
        } else if (!state.dealerCards.isEmpty()) {
            sb.append("Дилер: [").append(state.dealerCards.get(0)).append(", ?]\n");
        }

        sb.append("Игроки:\n");
        for (long id : state.turnOrder) {
            PlayerHand h = state.hands.get(id);
            String name = getPlayerName(room, id);
            sb.append("- ").append(name).append(": ");

            if (h.getStatus() == HandStatus.LEFT) {
                sb.append("вышел");
            } else if (h.getStatus() == HandStatus.BUST) {
                sb.append("перебор (").append(countScore(h.getCards())).append(")");
            } else if (h.getStatus() == HandStatus.STOOD) {
                sb.append("хватит (").append(countScore(h.getCards())).append(")");
            } else {
                sb.append("в игре (карт: ").append(h.getCards().size()).append(")");
            }

            if (!state.finished && currentPlayerId != null && currentPlayerId == id) {
                sb.append(" [ходит]");
            }
            sb.append("\n");
        }

        if (state.finished) {
            sb.append("\n🏆 Итоги:\n");
            for (long id : state.turnOrder) {
                PlayerResult result = results.get(id);
                if (result == null) {
                    continue;
                }
                PlayerHand h = state.hands.get(id);
                sb.append("- ").append(getPlayerName(room, id)).append(": ");
                if (h.getStatus() == HandStatus.BUST) {
                    sb.append("перебор");
                } else if (h.getStatus() == HandStatus.LEFT) {
                    sb.append("вышел");
                } else {
                    sb.append(countScore(h.getCards())).append(" очков");
                }
                sb.append(" — ").append(resultWord(result)).append("\n");
            }
            sb.append("\nПартия завершена.");
            sb.append("\n/room - вернуться в комнату\n/cancel — выход");
        } else if (currentPlayerId != null) {
            sb.append("Сейчас ход ").append(getPlayerName(room, currentPlayerId)).append(".");
        }

        return sb.toString().trim();
    }

    private static String resultWord(PlayerResult result) {
        switch (result) {
            case WIN:
                return "победа";
            case DRAW:
                return "ничья";
            case LOSS:
            default:
                return "поражение";
        }
    }

    private static String personalResult(PlayerResult result) {
        switch (result) {
            case WIN:
                return "Вы выиграли!";
            case DRAW:
                return "Ничья.";
            case LOSS:
            default:
                return "Вы проиграли.";
        }
    }

    private Map<Long, String> makePersonal(
            RoomContext room,
            MultiplayerBlackJackState state,
            Long currentPlayerId,
            Long actorId,
            String actorNote,
            Map<Long, PlayerResult> results
    ) {
        Map<Long, String> map = new HashMap<>();

        for (long id : state.turnOrder) {
            PlayerHand h = state.hands.get(id);
            boolean isActor = actorId != null && actorId == id;

            if (h.getStatus() == HandStatus.LEFT && !isActor) {
                continue;
            }

            StringBuilder sb = new StringBuilder();
            if (isActor && actorNote != null && !actorNote.isEmpty()) {
                sb.append(actorNote).append("\n");
            }

            if (h.getStatus() != HandStatus.LEFT) {
                int score = countScore(h.getCards());
                sb.append("Ваши карты: ").append(h.getCards()).append(" (очки: ").append(score).append(")");

                if (!state.finished && currentPlayerId != null) {
                    if (currentPlayerId == id) {
                        sb.append("\nВаш ход: напиши \"взять\" или \"хватит\".");
                    } else {
                        sb.append("\nСейчас ход ").append(getPlayerName(room, currentPlayerId)).append(".");
                    }
                }
            }

            if (state.finished) {
                PlayerResult result = results.get(id);
                if (result != null) {
                    sb.append("\n").append(personalResult(result));
                }
            }

            map.put(id, sb.toString().trim());
        }

        return map;
    }

    private String getPlayerName(RoomContext room, Long playerId) {
        if (playerId == null) {
            return "другого игрока";
        }
        for (PlayerView pv : room.players()) {
            if (pv.chatId() == playerId) {
                return pv.displayName();
            }
        }
        return "Игрок";
    }

    private int countScore(List<Card> cards) {
        int sum = 0;
        int aces = 0;

        for (Card c : cards) {
            sum = sum + c.getPoints();
            if (c.getPoints() == 11) {
                aces = aces + 1;
            }
        }

        while (sum > 21 && aces > 0) {
            sum = sum - 10;
            aces = aces - 1;
        }

        return sum;
    }
}