package botservices;

public enum BotState {
    IDLE,
    CHOOSING_GAME,
    WAITING_FOR_MOVE,
    GAME_OVER,
    /** Игрок находится в мультиплеерной комнате. */
    IN_ROOM
}
