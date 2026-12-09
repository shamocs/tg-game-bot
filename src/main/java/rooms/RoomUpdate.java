package rooms;

import java.util.Map;

/**
 * Результат одного шага игры.
 *
 * @param broadcast       общий текст всем активным игрокам; может быть null или пустым
 * @param personal        персональные сообщения chatId -> текст; никогда не null
 * @param currentPlayerId чей следующий ход; null после завершения партии
 * @param finished        партия завершена
 * @param results         кому какой результат записать; никогда не null
 */
public record RoomUpdate(
        String broadcast,
        Map<Long, String> personal,
        Long currentPlayerId,
        boolean finished,
        Map<Long, PlayerResult> results
) {
    public RoomUpdate {
        personal = personal == null ? Map.of() : Map.copyOf(personal);
        results = results == null ? Map.of() : Map.copyOf(results);
    }
}
