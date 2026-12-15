package hints;

/**
 * Совет по ходу в блэкджеке.
 *
 * @param advice            "взять" или "хватит"
 * @param bustChancePercent вероятность перебора при доборе одной карты, %
 */
public record Hint(String advice, int bustChancePercent) {
}
