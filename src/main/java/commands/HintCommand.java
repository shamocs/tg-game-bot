package commands;

import botservices.GameSession;
import botservices.SessionManager;
import games.BlackJackState;
import games.Card;
import hints.Hint;
import hints.HintEngine;

/** /hint — подсказка в блэкджеке: «взять» или «хватит». */
public class HintCommand implements Command {

    private final SessionManager sessions;
    private final HintEngine hintEngine = new HintEngine();

    public HintCommand(SessionManager sessions) {
        this.sessions = sessions;
    }

    @Override
    public String getName() {
        return "/hint";
    }

    @Override
    public String getHelp() {
        return "💡 *Подсказка в блэкджеке:* /hint\n"
                + "Советует «взять» или «хватит» по текущей руке и открытой карте дилера.";
    }

    @Override
    public String execute(long chatId, String arg) {
        GameSession session = sessions.get(chatId);
        if (session == null
                || !"blackjack".equals(session.getCurrentGame())
                || !(session.getGameContext() instanceof BlackJackState)) {
            return "Сейчас нечего подсказывать. Начни партию: /play";
        }

        BlackJackState state = (BlackJackState) session.getGameContext();
        Card dealerUp = state.dealerCards.isEmpty() ? null : state.dealerCards.get(0);
        Hint hint = hintEngine.hint(state.playerCards, dealerUp);

        String dealer = dealerUp == null ? "неизвестна" : dealerUp.toString();
        return "Совет: " + hint.advice() + ".\n"
                + "Почему: " + hint.reason() + ".\n"
                + "Открытая карта дилера: " + dealer + ".\n"
                + "Перебор при доборе: " + hint.bustChancePercent() + "%.";
    }
}
