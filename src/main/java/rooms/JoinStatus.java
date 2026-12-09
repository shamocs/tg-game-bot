package rooms;

/**
 * Результат попытки входа в комнату.
 */
public enum JoinStatus {
    OK,
    NOT_FOUND,
    FULL,
    ALREADY_IN_ROOM
}
