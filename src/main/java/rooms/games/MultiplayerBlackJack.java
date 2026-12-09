package rooms.games;

import games.Card;
import games.Deck;
import rooms.PlayerResult;
import rooms.PlayerView;
import rooms.RoomContext;
import rooms.RoomGame;
import rooms.RoomUpdate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MultiplayerBlackJack implements RoomGame {

    public MultiplayerBlackJack() {
    }

    @Override
    public String gameId() {
        return "blackjack";
    }

    @Override
    public RoomUpdate start(RoomContext room) {
        List<PlayerView> activePlayers = new ArrayList<>();
        for (PlayerView pv : room.players()) {
            if (pv.active()) {
                activePlayers.add(pv);
            }
        }

        MultiplayerBlackJackState state = new MultiplayerBlackJackState();
        state.deck = new Deck();
        state.deck.shuffle();

        Map<Long, String> namesById = new HashMap<>();
        for (PlayerView pv : activePlayers) {
            namesById.put(pv.chatId(), pv.displayName());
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

        Long currentPlayerId = state.turnOrder.isEmpty() ? null : state.turnOrder.get(0);
        String broadcast = buildBroadcast(state, namesById, currentPlayerId);
        Map<Long, String> personal = buildPersonalMap(state, namesById, currentPlayerId, null);

        return new RoomUpdate(
                broadcast,
                personal,
                currentPlayerId,
                false,
                Map.of()
        );
    }

    @Override
    public RoomUpdate move(RoomContext room, long playerId, String input) {
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        Map<Long, String> namesById = collectNames(room, state);

        if (state == null || state.finished) {
            return new RoomUpdate(
                    null,
                    Map.of(playerId, "Сейчас это действие недоступно."),
                    null,
                    state != null && state.finished,
                    Map.of()
            );
        }

        Long expectedPlayerId = getCurrentPlayerId(state);
        if (expectedPlayerId == null || expectedPlayerId != playerId) {
            String currentName = expectedPlayerId != null
                    ? namesById.getOrDefault(expectedPlayerId, "другого игрока")
                    : "другого игрока";
            return new RoomUpdate(
                    null,
                    Map.of(playerId, "Сейчас ход игрока " + currentName + "."),
                    expectedPlayerId,
                    false,
                    Map.of()
            );
        }

        String normalized = input == null ? "" : input.trim().toLowerCase(Locale.ROOT);
        PlayerHand currentHand = state.hands.get(playerId);

        if ("взять".equals(normalized)) {
            Card drawn = state.deck.draw();
            currentHand.addCard(drawn);
            int score = calculateScore(currentHand.getCards());
            room.logAction(playerId, namesById.getOrDefault(playerId, "Игрок") + " взял карту (" + score + ")");

            Map<Long, String> extraPersonal = new HashMap<>();
            if (score > 21) {
                currentHand.setStatus(HandStatus.BUST);
                extraPersonal.put(playerId, "Вы взяли " + drawn + ". Перебор (" + score + ").");
                advanceTurn(state);
            } else {
                extraPersonal.put(
                        playerId,
                        "Вы взяли " + drawn + ". Ваши карты: " + currentHand.getCards() + " (очки: " + score + ")."
                );
            }
            return finalizeStep(room, state, namesById, extraPersonal);
        }

        if ("хватит".equals(normalized)) {
            currentHand.setStatus(HandStatus.STOOD);
            int score = calculateScore(currentHand.getCards());
            room.logAction(playerId, namesById.getOrDefault(playerId, "Игрок") + " остановился на " + score);
            advanceTurn(state);
            Map<Long, String> extraPersonal = Map.of(playerId, "Вы остановились на " + score + " очках.");
            return finalizeStep(room, state, namesById, extraPersonal);
        }

        return new RoomUpdate(
                null,
                Map.of(playerId, "Напиши \"взять\" или \"хватит\"."),
                expectedPlayerId,
                false,
                Map.of()
        );
    }

    @Override
    public RoomUpdate leave(RoomContext room, long playerId) {
        MultiplayerBlackJackState state = (MultiplayerBlackJackState) room.getGameState();
        Map<Long, String> namesById = collectNames(room, state);

        if (state == null) {
            return new RoomUpdate(
                    null,
                    Map.of(playerId, "Вы вышли. Засчитано поражение."),
                    null,
                    true,
                    Map.of(playerId, PlayerResult.LOSS)
            );
        }

        Long prevCurrentId = getCurrentPlayerId(state);
        PlayerHand hand = state.hands.get(playerId);
        if (hand != null && hand.getStatus() != HandStatus.LEFT) {
            hand.setStatus(HandStatus.LEFT);
        }

        room.logAction(playerId, namesById.getOrDefault(playerId, "Игрок") + " вышел из партии");

        Map<Long, PlayerResult> results = new LinkedHashMap<>();
        results.put(playerId, PlayerResult.LOSS);

        Map<Long, String> extraPersonal = new HashMap<>();
        extraPersonal.put(playerId, "Вы вышли. Засчитано поражение.");

        if (!state.finished && prevCurrentId != null && prevCurrentId == playerId) {
            advanceTurn(state);
        }

        if (!state.finished && !hasActivePlayers(state)) {
            state.finished = true;
            state.currentIndex = state.turnOrder.size();
            results.putAll(resolveOutcomes(state, false));
        } else if (!state.finished && state.currentIndex >= state.turnOrder.size()) {
            finishWithDealer(state, results);
        }

        Long nextPlayerId = state.finished ? null : getCurrentPlayerId(state);
        String broadcast = buildBroadcast(state, namesById, nextPlayerId);
        Map<Long, String> personal = buildPersonalMap(state, namesById, nextPlayerId, extraPersonal);

        return new RoomUpdate(
                broadcast,
                personal,
                nextPlayerId,
                state.finished,
                results
        );
    }

    private RoomUpdate finalizeStep(
            RoomContext room,
            MultiplayerBlackJackState state,
            Map<Long, String> namesById,
            Map<Long, String> extraPersonal
    ) {
        Map<Long, PlayerResult> results = new LinkedHashMap<>();

        if (!hasActivePlayers(state)) {
            state.finished = true;
            state.currentIndex = state.turnOrder.size();
            results.putAll(resolveOutcomes(state, false));
        } else if (state.currentIndex >= state.turnOrder.size()) {
            finishWithDealer(state, results);
        }

        Long nextPlayerId = state.finished ? null : getCurrentPlayerId(state);
        String broadcast = buildBroadcast(state, namesById, nextPlayerId);
        Map<Long, String> personal = buildPersonalMap(state, namesById, nextPlayerId, extraPersonal);

        return new RoomUpdate(
                broadcast,
                personal,
                nextPlayerId,
                state.finished,
                results
        );
    }

    private void finishWithDealer(MultiplayerBlackJackState state, Map<Long, PlayerResult> results) {
        if (!state.dealerPlayed) {
            boolean anyContender = false;
            for (PlayerHand h : state.hands.values()) {
                if (h.getStatus() == HandStatus.ACTIVE || h.getStatus() == HandStatus.STOOD) {
                    anyContender = true;
                    break;
                }
            }
            if (anyContender) {
                while (calculateScore(state.dealerCards) <= 17) {
                    state.dealerCards.add(state.deck.draw());
                }
            }
            state.dealerPlayed = true;
        }
        state.finished = true;
        results.putAll(resolveOutcomes(state, true));
    }

    private Map<Long, PlayerResult> resolveOutcomes(MultiplayerBlackJackState state, boolean dealerActed) {
        Map<Long, PlayerResult> results = new LinkedHashMap<>();
        int dealerScore = calculateScore(state.dealerCards);
        boolean dealerBust = dealerActed && dealerScore > 21;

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
            if (!dealerActed || dealerBust) {
                results.put(id, PlayerResult.WIN);
                continue;
            }
            int playerScore = calculateScore(h.getCards());
            if (playerScore > dealerScore) {
                results.put(id, PlayerResult.WIN);
            } else if (playerScore < dealerScore) {
                results.put(id, PlayerResult.LOSS);
            } else {
                results.put(id, PlayerResult.DRAW);
            }
        }
        return results;
    }

    private void advanceTurn(MultiplayerBlackJackState state) {
        state.currentIndex++;
        while (state.currentIndex < state.turnOrder.size()) {
            long candidateId = state.turnOrder.get(state.currentIndex);
            PlayerHand h = state.hands.get(candidateId);
            if (h != null && h.getStatus() == HandStatus.ACTIVE) {
                return;
            }
            state.currentIndex++;
        }
    }

    private boolean hasActivePlayers(MultiplayerBlackJackState state) {
        for (PlayerHand h : state.hands.values()) {
            if (h.getStatus() == HandStatus.ACTIVE) {
                return true;
            }
        }
        return false;
    }

    private Long getCurrentPlayerId(MultiplayerBlackJackState state) {
        if (state.finished || state.currentIndex < 0 || state.currentIndex >= state.turnOrder.size()) {
            return null;
        }
        long id = state.turnOrder.get(state.currentIndex);
        PlayerHand h = state.hands.get(id);
        if (h == null || h.getStatus() != HandStatus.ACTIVE) {
            return null;
        }
        return id;
    }

    private String buildBroadcast(MultiplayerBlackJackState state, Map<Long, String> namesById, Long currentPlayerId) {
        StringBuilder sb = new StringBuilder();
        if (state.finished && state.dealerPlayed) {
            sb.append("Дилер: ").append(state.dealerCards).append(" (очки: ").append(calculateScore(state.dealerCards)).append(")\n");
        } else if (!state.dealerCards.isEmpty()) {
            sb.append("Дилер: [").append(state.dealerCards.get(0)).append(", ?]\n");
        }

        sb.append("Игроки:\n");
        for (Map.Entry<Long, PlayerHand> entry : state.hands.entrySet()) {
            long id = entry.getKey();
            PlayerHand h = entry.getValue();
            String name = namesById.getOrDefault(id, "Игрок");
            sb.append("- ").append(name).append(": ");
            if (h.getStatus() == HandStatus.LEFT) {
                sb.append("вышел");
            } else if (h.getStatus() == HandStatus.BUST) {
                sb.append("перебор (").append(calculateScore(h.getCards())).append(")");
            } else if (h.getStatus() == HandStatus.STOOD) {
                sb.append("хватит (").append(calculateScore(h.getCards())).append(")");
            } else {
                sb.append("в игре (карт: ").append(h.getCards().size()).append(")");
            }
            if (!state.finished && currentPlayerId != null && currentPlayerId == id) {
                sb.append(" [ходит]");
            }
            sb.append("\n");
        }

        if (!state.finished && currentPlayerId != null) {
            sb.append("Сейчас ход ").append(namesById.getOrDefault(currentPlayerId, "игрока")).append(".");
        } else if (state.finished) {
            sb.append("Партия завершена.");
        }
        return sb.toString().trim();
    }

    private Map<Long, String> buildPersonalMap(
            MultiplayerBlackJackState state,
            Map<Long, String> namesById,
            Long currentPlayerId,
            Map<Long, String> extraPersonal
    ) {
        Map<Long, String> personal = new LinkedHashMap<>();
        for (Map.Entry<Long, PlayerHand> entry : state.hands.entrySet()) {
            long id = entry.getKey();
            PlayerHand h = entry.getValue();
            if (h.getStatus() == HandStatus.LEFT && (extraPersonal == null || !extraPersonal.containsKey(id))) {
                continue;
            }
            StringBuilder sb = new StringBuilder();
            if (extraPersonal != null && extraPersonal.containsKey(id)) {
                sb.append(extraPersonal.get(id)).append("\n");
            }
            if (h.getStatus() != HandStatus.LEFT) {
                int score = calculateScore(h.getCards());
                sb.append("Ваши карты: ").append(h.getCards()).append(" (очки: ").append(score).append(")");
                if (!state.finished && currentPlayerId != null && currentPlayerId == id) {
                    sb.append("\nВаш ход: напиши \"взять\" или \"хватит\".");
                } else if (!state.finished && currentPlayerId != null) {
                    sb.append("\nСейчас ход ").append(namesById.getOrDefault(currentPlayerId, "другого игрока")).append(".");
                }
            }
            personal.put(id, sb.toString().trim());
        }
        return personal;
    }

    private Map<Long, String> collectNames(RoomContext room, MultiplayerBlackJackState state) {
        Map<Long, String> names = new HashMap<>();
        for (PlayerView pv : room.players()) {
            names.put(pv.chatId(), pv.displayName());
        }
        if (state != null) {
            for (Long id : state.hands.keySet()) {
                names.putIfAbsent(id, "Игрок");
            }
        }
        return names;
    }

    private int calculateScore(List<Card> cards) {
        int score = 0;
        int aces = 0;
        for (Card c : cards) {
            score += c.getPoints();
            if (c.getPoints() == 11) {
                aces++;
            }
        }
        while (score > 21 && aces > 0) {
            score -= 10;
            aces--;
        }
        return score;
    }
}