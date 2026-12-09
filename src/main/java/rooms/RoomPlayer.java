package rooms;

import java.time.Instant;

/**
 * Участник комнаты. Внутренняя сущность инфраструктуры (A).
 * Игровой движок видит только PlayerView.
 */
public class RoomPlayer {

    private final long chatId;
    private final String displayName;
    private final Instant joinedAt;

    /** false — игрок вышел из комнаты (лобби) или из партии. */
    private boolean active = true;

    public RoomPlayer(long chatId, String displayName, Instant joinedAt) {
        this.chatId = chatId;
        String name = displayName == null ? "" : displayName.trim();
        this.displayName = name.isEmpty() ? "Игрок" : name;
        this.joinedAt = joinedAt;
    }

    public long chatId()        { return chatId; }
    public String displayName() { return displayName; }
    public Instant joinedAt()   { return joinedAt; }
    public boolean isActive()   { return active; }

    public void setActive(boolean active) { this.active = active; }
}
