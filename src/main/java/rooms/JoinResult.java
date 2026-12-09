package rooms;

/**
 * Результат join: статус и комната (null, если комнаты нет).
 */
public record JoinResult(JoinStatus status, Room room) {}
