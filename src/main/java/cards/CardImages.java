package cards;

import games.Card;

import java.util.HashMap;
import java.util.Map;

/**
 * Ссылки на изображения карт Deck of Cards API.
 * Не ходит в сеть: только строит строку URL.
 */
public final class CardImages {

    private static final String BASE = "https://deckofcardsapi.com/static/img/";

    /** Код ранга в Deck of Cards API. Десятка кодируется как "0". */
    private static final Map<String, String> RANK_CODES = new HashMap<>();

    /** Код масти в Deck of Cards API. */
    private static final Map<String, String> SUIT_CODES = new HashMap<>();

    static {
        RANK_CODES.put("A", "A");
        RANK_CODES.put("2", "2");
        RANK_CODES.put("3", "3");
        RANK_CODES.put("4", "4");
        RANK_CODES.put("5", "5");
        RANK_CODES.put("6", "6");
        RANK_CODES.put("7", "7");
        RANK_CODES.put("8", "8");
        RANK_CODES.put("9", "9");
        RANK_CODES.put("10", "0");
        RANK_CODES.put("J", "J");
        RANK_CODES.put("Q", "Q");
        RANK_CODES.put("K", "K");

        // В Deck масти записаны с вариативным селектором (U+FE0F), поэтому
        // регистрируем оба варианта написания.
        registerSuit("\u2660", "S");
        registerSuit("\u2665", "H");
        registerSuit("\u2666", "D");
        registerSuit("\u2663", "C");
    }

    private static void registerSuit(String symbol, String code) {
        SUIT_CODES.put(symbol, code);
        SUIT_CODES.put(symbol + "\uFE0F", code);
    }

    private CardImages() {
    }

    /** URL картинки по карте или null, если картинки нет. */
    public static String url(Card card) {
        if (card == null) {
            return null;
        }
        return url(card.getRank(), card.getSuit());
    }

    /** URL по рангу и масти; null, если комбинация неизвестна. */
    public static String url(String rank, String suit) {
        if (rank == null || suit == null) {
            return null;
        }
        String rankCode = RANK_CODES.get(rank.trim().toUpperCase());
        String suitCode = SUIT_CODES.get(suit.trim());
        if (rankCode == null || suitCode == null) {
            return null;
        }
        return BASE + rankCode + suitCode + ".png";
    }

    /** Рубашка карты. */
    public static String backUrl() {
        return BASE + "back.png";
    }
}
