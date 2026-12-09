package rooms.games;

import games.Card;
import games.Deck;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MultiplayerBlackJackState {
    public Deck deck;
    public List<Card> dealerCards = new ArrayList<>();
    public Map<Long, PlayerHand> hands = new LinkedHashMap<>();
    public List<Long> turnOrder = new ArrayList<>();
    public int currentIndex = 0;
    public boolean dealerPlayed = false;
    public boolean finished = false;
}