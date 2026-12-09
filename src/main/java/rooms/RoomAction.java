package rooms;

import java.time.Instant;

/**
 * Запись в журнале действий комнаты.
 */
public record RoomAction(Instant at, long actorId, String text) {}
