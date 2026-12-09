package rooms;

/**
 * Представление участника комнаты для игрового движка.
 * Порядок в списке игроков — порядок входа в комнату.
 */
public record PlayerView(
        long chatId,
        String displayName,
        boolean active
) {}
