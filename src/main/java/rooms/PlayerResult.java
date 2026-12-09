package rooms;

/**
 * Итог партии для одного игрока.
 * Не зависит от bot.Database: маппинг в Database.GameResult делает инфраструктурный слой.
 */
public enum PlayerResult {
    WIN,
    LOSS,
    DRAW
}
