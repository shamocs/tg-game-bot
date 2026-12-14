package cards;

import games.Card;

/**
 * Клиент внешнего Deck of Cards API. Одна карта за вызов.
 * <p>
 * Реализация может бросить исключение при сбое сети — его ловит
 * {@link FallbackCardSource} и переключается на локальную колоду.
 */
public interface DeckOfCardsClient {

    /** Следующая карта из внешнего API. Не бросает null. */
    Card drawRemote();
}
