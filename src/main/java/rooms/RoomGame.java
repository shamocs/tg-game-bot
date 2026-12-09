package rooms;

/**
 * Контракт мультиплеерной игры.
 * Реализация обязана быть stateless: всё состояние хранится в RoomContext.getGameState().
 */
public interface RoomGame {

    String gameId();

    /** Вызывается один раз, только в фазе LOBBY, при 2–4 активных игроках. */
    RoomUpdate start(RoomContext room);

    /** Вызывается только в фазе PLAYING; очередь ходов проверяет сама игра. */
    RoomUpdate move(RoomContext room, long playerId, String input);

    /** Вызывается только в фазе PLAYING, до удаления игрока из комнаты. */
    RoomUpdate leave(RoomContext room, long playerId);
}
