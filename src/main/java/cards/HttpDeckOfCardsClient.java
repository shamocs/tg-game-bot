package cards;

import games.Card;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HttpDeckOfCardsClient implements DeckOfCardsClient {

    private static final Pattern VALUE = Pattern.compile("\"value\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SUIT = Pattern.compile("\"suit\"\\s*:\\s*\"([^\"]+)\"");

    private final String url;

    public HttpDeckOfCardsClient() {
        this("https://deckofcardsapi.com/api/deck/new/draw/?count=1");
    }

    public HttpDeckOfCardsClient(String url) {
        this.url = url;
    }

    @Override
    public Card drawRemote() {
        return parse(download());
    }

    private String download() {
        HttpURLConnection connection = null;
        try {
            URL address = new URL(url);
            connection = (HttpURLConnection) address.openConnection();
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(5000);
            connection.setRequestProperty("Accept", "application/json");

            int code = connection.getResponseCode();
            if (code != 200) {
                throw new IllegalStateException("Deck of Cards API: HTTP " + code);
            }

            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "UTF-8"));
            StringBuilder text = new StringBuilder();
            String line = reader.readLine();
            while (line != null) {
                text.append(line);
                line = reader.readLine();
            }
            reader.close();
            return text.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Deck of Cards API недоступен: " + e.getMessage(), e);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    static Card parse(String json) {
        if (json == null) {
            throw new IllegalStateException("Deck of Cards API: пустой ответ");
        }

        Matcher valueMatcher = VALUE.matcher(json);
        Matcher suitMatcher = SUIT.matcher(json);

        if (!valueMatcher.find() || !suitMatcher.find()) {
            throw new IllegalStateException("Deck of Cards API: в ответе нет карты");
        }

        String value = valueMatcher.group(1);
        String suit = suitMatcher.group(1);

        String rank = rank(value);
        int points = points(rank);
        String symbol = symbol(suit);

        return new Card(rank, symbol, points);
    }

    private static String rank(String value) {
        if (value.equalsIgnoreCase("ACE")) {
            return "A";
        }
        if (value.equalsIgnoreCase("JACK")) {
            return "J";
        }
        if (value.equalsIgnoreCase("QUEEN")) {
            return "Q";
        }
        if (value.equalsIgnoreCase("KING")) {
            return "K";
        }
        return value;
    }

    private static int points(String rank) {
        if (rank.equals("2")) {
            return 2;
        }
        if (rank.equals("3")) {
            return 3;
        }
        if (rank.equals("4")) {
            return 4;
        }
        if (rank.equals("5")) {
            return 5;
        }
        if (rank.equals("6")) {
            return 6;
        }
        if (rank.equals("7")) {
            return 7;
        }
        if (rank.equals("8")) {
            return 8;
        }
        if (rank.equals("9")) {
            return 9;
        }
        if (rank.equals("10") || rank.equals("J") || rank.equals("Q") || rank.equals("K")) {
            return 10;
        }
        if (rank.equals("A")) {
            return 11;
        }
        throw new IllegalStateException("Deck of Cards API: неизвестный ранг " + rank);
    }

    private static String symbol(String suit) {
        if (suit.equalsIgnoreCase("SPADES")) {
            return "\u2660\uFE0F";
        }
        if (suit.equalsIgnoreCase("HEARTS")) {
            return "\u2665\uFE0F";
        }
        if (suit.equalsIgnoreCase("DIAMONDS")) {
            return "\u2666\uFE0F";
        }
        if (suit.equalsIgnoreCase("CLUBS")) {
            return "\u2663\uFE0F";
        }
        throw new IllegalStateException("Deck of Cards API: неизвестная масть " + suit);
    }
}
