package cards;

import games.Card;

public final class CardImages {

    private CardImages() {
    }

    public static String url(Card card) {
        if (card == null) {
            return null;
        }
        return url(card.getRank(), card.getSuit());
    }

    public static String url(String rank, String suit) {
        if (rank == null || suit == null) {
            return null;
        }

        String rankCode = rankCode(rank);
        String suitCode = suitCode(suit);

        if (rankCode == null || suitCode == null) {
            return null;
        }

        return "https://deckofcardsapi.com/static/img/" + rankCode + suitCode + ".png";
    }

    public static String backUrl() {
        return "https://deckofcardsapi.com/static/img/back.png";
    }

    private static String rankCode(String rank) {
        String r = rank.trim().toUpperCase();

        if (r.equals("A")) {
            return "A";
        }
        if (r.equals("2")) {
            return "2";
        }
        if (r.equals("3")) {
            return "3";
        }
        if (r.equals("4")) {
            return "4";
        }
        if (r.equals("5")) {
            return "5";
        }
        if (r.equals("6")) {
            return "6";
        }
        if (r.equals("7")) {
            return "7";
        }
        if (r.equals("8")) {
            return "8";
        }
        if (r.equals("9")) {
            return "9";
        }
        if (r.equals("10")) {
            return "0";
        }
        if (r.equals("J")) {
            return "J";
        }
        if (r.equals("Q")) {
            return "Q";
        }
        if (r.equals("K")) {
            return "K";
        }
        return null;
    }

    private static String suitCode(String suit) {
        String s = suit.trim();
        s = s.replace("\uFE0F", "");

        if (s.equals("\u2660")) {
            return "S";
        }
        if (s.equals("\u2665")) {
            return "H";
        }
        if (s.equals("\u2666")) {
            return "D";
        }
        if (s.equals("\u2663")) {
            return "C";
        }
        return null;
    }
}
