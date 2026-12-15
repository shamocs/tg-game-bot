package commands;

import botservices.BotState;
import botservices.GameSession;
import botservices.SessionManager;
import games.BlackJackState;
import games.Card;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("HintCommand: подсказка в блэкджеке")
class HintCommandTest {

    private static final long USER = 111L;

    private SessionManager sessions;
    private HintCommand command;

    @BeforeEach
    void setUp() {
        sessions = new SessionManager();
        command = new HintCommand(sessions);
    }

    @Test
    @DisplayName("Имя команды — /hint")
    void nameIsHint() {
        assertEquals("/hint", command.getName());
    }

    @Test
    @DisplayName("Вне партии подсказка недоступна")
    void noHintWithoutGame() {
        String result = command.execute(USER, "");

        assertTrue(result.contains("нечего подсказывать"));
    }

    @Test
    @DisplayName("Подсказка считает по руке и открытой карте дилера")
    void hintUsesHandAndDealerCard() {
        GameSession session = sessions.getOrCreate(USER);
        session.setState(BotState.WAITING_FOR_MOVE);
        session.setCurrentGame("blackjack");

        BlackJackState state = new BlackJackState();
        state.playerCards.add(new Card("10", "♠", 10));
        state.playerCards.add(new Card("10", "♥", 10));
        state.dealerCards.add(new Card("5", "♦", 5));
        session.setGameContext(state);

        String result = command.execute(USER, "");

        assertTrue(result.contains("Совет: хватит"), result);
        assertTrue(result.contains("Почему:"), result);
        assertTrue(result.contains("Перебор при доборе"), result);
    }

    @Test
    @DisplayName("Для Ride the Bus подсказка не выдаётся")
    void noHintForOtherGame() {
        GameSession session = sessions.getOrCreate(USER);
        session.setState(BotState.WAITING_FOR_MOVE);
        session.setCurrentGame("ride the bus");
        session.setGameContext(new BlackJackState());

        String result = command.execute(USER, "");

        assertTrue(result.contains("нечего подсказывать"));
    }
}
