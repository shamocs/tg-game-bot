package bot;

import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeyboardsTest {

    private List<InlineKeyboardButton> allButtons(InlineKeyboardMarkup markup) {
        List<InlineKeyboardButton> result = new ArrayList<>();
        if (markup == null || markup.getKeyboard() == null) {
            return result;
        }
        for (List<InlineKeyboardButton> row : markup.getKeyboard()) {
            for (InlineKeyboardButton btn : row) {
                result.add(btn);
            }
        }
        return result;
    }

    private boolean hasButton(InlineKeyboardMarkup markup, String text, String callbackData) {
        for (InlineKeyboardButton btn : allButtons(markup)) {
            if (text.equals(btn.getText()) && callbackData.equals(btn.getCallbackData())) {
                return true;
            }
        }
        return false;
    }

    @Test
    void blackjackMoveHasTakeAndStopButtons() {
        InlineKeyboardMarkup markup = Keyboards.blackjackMove();

        assertNotNull(markup);
        assertTrue(hasButton(markup, "Взять", "move:взять"));
        assertTrue(hasButton(markup, "Хватит", "move:хватит"));
        assertTrue(hasButton(markup, "💡 Подсказка", "hint"));
    }

    @Test
    void gameChoiceHasGamesButtons() {
        InlineKeyboardMarkup markup = Keyboards.gameChoice();

        assertNotNull(markup);
        assertTrue(hasButton(markup, "Blackjack", "game:blackjack"));
        assertTrue(hasButton(markup, "Ride the Bus", "game:ride the bus"));
    }

    @Test
    void gameOverHasReplayAndExitButtons() {
        InlineKeyboardMarkup markup = Keyboards.gameOver();

        assertNotNull(markup);
        assertTrue(hasButton(markup, "Сыграть ещё", "gameover:again"));
        assertTrue(hasButton(markup, "Другая игра", "gameover:play"));
        assertTrue(hasButton(markup, "Выйти", "gameover:cancel"));
    }

    @Test
    void roomLobbyHasStartAndLeaveButtons() {
        InlineKeyboardMarkup markup = Keyboards.roomLobby();

        assertNotNull(markup);
        assertTrue(hasButton(markup, "Начать игру", "room:begin"));
        assertTrue(hasButton(markup, "Выйти", "room:leave"));
        assertEquals(2, allButtons(markup).size());
    }

    @Test
    void rideTheBusByReplyReturnsExpectedKeyboards() {
        assertNull(Keyboards.rideTheBusByReply(null));
        assertNull(Keyboards.rideTheBusByReply("Просто какой-то текст"));

        InlineKeyboardMarkup colorMarkup = Keyboards.rideTheBusByReply("Выбери: красная или чёрная?");
        assertNotNull(colorMarkup);
        assertTrue(hasButton(colorMarkup, "Red", "move:red"));
        assertTrue(hasButton(colorMarkup, "Black", "move:black"));

        InlineKeyboardMarkup higherLowerMarkup = Keyboards.rideTheBusByReply("Следующая карта: выше или ниже");
        assertNotNull(higherLowerMarkup);
        assertTrue(hasButton(higherLowerMarkup, "Higher", "move:higher"));
        assertTrue(hasButton(higherLowerMarkup, "Lower", "move:lower"));

        InlineKeyboardMarkup insideOutsideMarkup = Keyboards.rideTheBusByReply("Держи: внутри или снаружи");
        assertNotNull(insideOutsideMarkup);
        assertTrue(hasButton(insideOutsideMarkup, "Inside", "move:inside"));
        assertTrue(hasButton(insideOutsideMarkup, "Outside", "move:outside"));

        InlineKeyboardMarkup suitMarkup = Keyboards.rideTheBusByReply("Угадай масть карты");
        assertNotNull(suitMarkup);
        assertEquals(4, allButtons(suitMarkup).size());
        assertTrue(hasButton(suitMarkup, "♥️ Hearts", "move:hearts"));
        assertTrue(hasButton(suitMarkup, "♦️ Diamonds", "move:diamonds"));
        assertTrue(hasButton(suitMarkup, "♣️ Clubs", "move:clubs"));
        assertTrue(hasButton(suitMarkup, "♠️ Spades", "move:spades"));
    }

    @Test
    void rideTheBusByReplyUnderstandsEnglishHints() {
        InlineKeyboardMarkup color = Keyboards.rideTheBusByReply("Choose: red или black");
        assertNotNull(color);
        assertTrue(hasButton(color, "Red", "move:red"));
        assertTrue(hasButton(color, "Black", "move:black"));

        InlineKeyboardMarkup higher = Keyboards.rideTheBusByReply("Next card: higher или lower");
        assertNotNull(higher);
        assertTrue(hasButton(higher, "Higher", "move:higher"));
        assertTrue(hasButton(higher, "Lower", "move:lower"));

        InlineKeyboardMarkup inside = Keyboards.rideTheBusByReply("Between: inside или outside");
        assertNotNull(inside);
        assertTrue(hasButton(inside, "Inside", "move:inside"));
        assertTrue(hasButton(inside, "Outside", "move:outside"));

        InlineKeyboardMarkup suit = Keyboards.rideTheBusByReply("Guess the suit: hearts");
        assertNotNull(suit);
        assertEquals(4, allButtons(suit).size());
        assertTrue(hasButton(suit, "♥️ Hearts", "move:hearts"));
        assertTrue(hasButton(suit, "♠️ Spades", "move:spades"));
    }
}