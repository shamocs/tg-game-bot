package cards;

import games.Card;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ходит в Deck of Cards API по HTTP и разбирает JSON.
 * <p>
 * Любая проблема (сеть, таймаут, неожиданный ответ) превращается в
 * {@link IllegalStateException}: наружу это ловит {@link FallbackCardSource}.
 */
public final class HttpDeckOfCardsClient implements DeckOfCardsClient {

    private static final String DRAW_URL =
            "https://deckofcardsapi.com/api/deck/new/draw/?count=1";

    private static final Pattern VALUE = Pattern.compile("\"value\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SUIT = Pattern.compile("\"suit\"\\s*:\\s*\"([^\"]+)\"");

    private static final Map<String, Integer> POINTS = Map.ofEntries(
            Map.entry("2", 2), Map.entry("3", 3), Map.entry("4", 4),
            Map.entry("5", 5), Map.entry("6", 6), Map.entry("7", 7),
            Map.entry("8", 8), Map.entry("9", 9), Map.entry("10", 10),
            Map.entry("J", 10), Map.entry("Q", 10), Map.entry("K", 10),
            Map.entry("A", 11)
    );

    private final HttpClient http;
    private final Duration timeout;

    public HttpDeckOfCardsClient() {
        this(HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(3))
                        .build(),
                Duration.ofSeconds(5));
    }

    public HttpDeckOfCardsClient(HttpClient http, Duration timeout) {
        this.http = http;
        this.timeout = timeout;
    }

    @Override
    public Card drawRemote() {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(DRAW_URL))
                .timeout(timeout)
                .header("Accept", "application/json")
                .GET()
                .build();

        String body;
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("Deck of Cards API: HTTP " + response.statusCode());
            }
            body = response.body();
        } catch (IOException e) {
            throw new IllegalStateException("Deck of Cards API недоступен: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Deck of Cards API прерван", e);
        }

        return parse(body);
    }

    /** Разбирает ответ API. Вынесено отдельно, чтобы тестировать без сети. */
    static Card parse(String json) {
        if (json == null) {
            throw new IllegalStateException("Deck of Cards API: пустой ответ");
        }
        String value = firstGroup(VALUE, json);
        String suit = firstGroup(SUIT, json);
        if (value == null || suit == null) {
            throw new IllegalStateException("Deck of Cards API: в ответе нет карты");
        }

        String rank = normalizeRank(value);
        String suitSymbol = normalizeSuit(suit);
        Integer points = POINTS.get(rank);
        if (points == null) {
            throw new IllegalStateException("Deck of Cards API: неизвестный ранг " + value);
        }
        return new Card(rank, suitSymbol, points);
    }

    private static String normalizeRank(String value) {
        String v = value.trim().toUpperCase(Locale.ROOT);
        switch (v) {
            case "ACE":
                return "A";
            case "JACK":
                return "J";
            case "QUEEN":
                return "Q";
            case "KING":
                return "K";
            default:
                return v;
        }
    }

    private static String normalizeSuit(String suit) {
        switch (suit.trim().toUpperCase(Locale.ROOT)) {
            case "SPADES":
                return "\u2660\uFE0F";
            case "HEARTS":
                return "\u2665\uFE0F";
            case "DIAMONDS":
                return "\u2666\uFE0F";
            case "CLUBS":
                return "\u2663\uFE0F";
            default:
                throw new IllegalStateException("Deck of Cards API: неизвестная масть " + suit);
        }
    }

    private static String firstGroup(Pattern pattern, String json) {
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(1) : null;
    }
}
