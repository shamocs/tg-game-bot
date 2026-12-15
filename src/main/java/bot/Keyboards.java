package bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;

import java.util.List;

public class Keyboards {

    public static InlineKeyboardMarkup gameChoice() {
        InlineKeyboardButton blackjack = new InlineKeyboardButton("Blackjack");
        blackjack.setCallbackData("game:blackjack");

        InlineKeyboardButton rideTheBus = new InlineKeyboardButton("Ride the Bus");
        rideTheBus.setCallbackData("game:ride the bus");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(List.of(blackjack, rideTheBus)));
        return markup;
    }

    public static InlineKeyboardMarkup roomLobby() {
        InlineKeyboardButton begin = new InlineKeyboardButton("Начать игру");
        begin.setCallbackData("room:begin");

        InlineKeyboardButton leave = new InlineKeyboardButton("Выйти");
        leave.setCallbackData("room:leave");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(
                List.of(begin),
                List.of(leave)
        ));
        return markup;
    }

    public static InlineKeyboardMarkup gameOver() {
        InlineKeyboardButton again = new InlineKeyboardButton("Сыграть ещё");
        again.setCallbackData("gameover:again");

        InlineKeyboardButton anotherGame = new InlineKeyboardButton("Другая игра");
        anotherGame.setCallbackData("gameover:play");

        InlineKeyboardButton cancel = new InlineKeyboardButton("Выйти");
        cancel.setCallbackData("gameover:cancel");

        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        markup.setKeyboard(List.of(
                List.of(again),
                List.of(anotherGame, cancel)
        ));
        return markup;
    }


    public static InlineKeyboardMarkup blackjackMove() {
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();
        InlineKeyboardButton take = new InlineKeyboardButton("Взять");
        take.setCallbackData("move:взять");

        InlineKeyboardButton stop = new InlineKeyboardButton("Хватит");
        stop.setCallbackData("move:хватит");

        InlineKeyboardButton hint = new InlineKeyboardButton("💡 Подсказка");
        hint.setCallbackData("hint");

        markup.setKeyboard(List.of(
                List.of(take, stop),
                List.of(hint)
        ));
        return markup;
    }

    public static InlineKeyboardMarkup rideTheBusByReply(String reply) {
        if (reply == null) {
            return null;
        }
        String lower = reply.toLowerCase();
        InlineKeyboardMarkup markup = new InlineKeyboardMarkup();

        if (lower.contains("красная или чёрная") || lower.contains("red или black")) {
            InlineKeyboardButton red = new InlineKeyboardButton("Red");
            red.setCallbackData("move:red");

            InlineKeyboardButton black = new InlineKeyboardButton("Black");
            black.setCallbackData("move:black");

            markup.setKeyboard(List.of(List.of(red, black)));
            return markup;
        }

        if (lower.contains("выше или ниже") || lower.contains("higher или lower")) {
            InlineKeyboardButton higher = new InlineKeyboardButton("Higher");
            higher.setCallbackData("move:higher");

            InlineKeyboardButton lowerBtn = new InlineKeyboardButton("Lower");
            lowerBtn.setCallbackData("move:lower");

            markup.setKeyboard(List.of(List.of(higher, lowerBtn)));
            return markup;
        }

        if (lower.contains("внутри или снаружи") || lower.contains("inside или outside")) {
            InlineKeyboardButton inside = new InlineKeyboardButton("Inside");
            inside.setCallbackData("move:inside");

            InlineKeyboardButton outside = new InlineKeyboardButton("Outside");
            outside.setCallbackData("move:outside");

            markup.setKeyboard(List.of(List.of(inside, outside)));
            return markup;
        }

        if (lower.contains("масть") || lower.contains("hearts")) {
            InlineKeyboardButton hearts = new InlineKeyboardButton("♥️ Hearts");
            hearts.setCallbackData("move:hearts");

            InlineKeyboardButton diamonds = new InlineKeyboardButton("♦️ Diamonds");
            diamonds.setCallbackData("move:diamonds");

            InlineKeyboardButton clubs = new InlineKeyboardButton("♣️ Clubs");
            clubs.setCallbackData("move:clubs");

            InlineKeyboardButton spades = new InlineKeyboardButton("♠️ Spades");
            spades.setCallbackData("move:spades");

            markup.setKeyboard(List.of(
                    List.of(hearts, diamonds),
                    List.of(clubs, spades)
            ));
            return markup;
        }
        return null;
    }
}