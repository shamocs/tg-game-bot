package rooms;

import java.util.List;

/**
 * То, что игровой движок видит о комнате.
 * Реализация — Room (инфраструктурный слой).
 */
public interface RoomContext {

    /** Код комнаты, например ABC12. */
    String code();

    /** Идентификатор игры, например blackjack. */
    String gameId();

    /** Все участники в порядке входа, включая неактивных. */
    List<PlayerView> players();

    /** Текущее состояние партии; единственное место его хранения. */
    Object getGameState();

    void setGameState(Object state);

    /** Запись в лог действий комнаты. */
    void logAction(long actorId, String text);
}
