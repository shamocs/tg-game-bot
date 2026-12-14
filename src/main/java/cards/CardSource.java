package cards;

import games.Card;

/**
 * Источник карт: локальный, внешний или с откатом.
 */
public interface CardSource {

    /** Название источника для логов и текстов: "локальная", "внешняя". */
    String name();

    /** Следующая карта. Не возвращает null. */
    Card draw();

    /** Перетасовать/сбросить колоду. */
    void reset();
}
