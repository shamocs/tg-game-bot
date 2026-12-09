package bot;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import botservices.SessionManager;
import botservices.GameService;
import commands.CommandRegistry;
import botservices.GameSession;
import botservices.BotState;
import commands.Command;
import commands.LoseCommand;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.util.Locale;

public class CommandHandler {
    private final GameBot bot;
    private final SessionManager sessions = new SessionManager();
    private final GameService gameService = new GameService();
    private final Database database;
    private final CommandRegistry registry;

    public CommandHandler(GameBot bot) {
        this(bot, Database.getData());
    }

    public CommandHandler(GameBot bot, Database database) {
        this.bot = bot;
        this.database = database;
        this.database.initTable();
        this.registry = new CommandRegistry(sessions, gameService, database);
    }

    public void handle(Update update) {
        if (update.hasCallbackQuery()) {
            handleCallback(update.getCallbackQuery());
            return;
        }

        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }
        String text = update.getMessage().getText().toLowerCase(Locale.ROOT);
        long chatId = update.getMessage().getChatId();

        System.out.println("[" + chatId + "] получено: " + text);

        if (sessions.hasActive(chatId)) {
            handleActive(chatId, text);
            return;
        }

        if (!text.startsWith("/")) {
            bot.sendText(chatId, "Введите команду! \nДля списка доступных команд напишите /help");
            return;
        }

        parseCommand(chatId, text);
    }

    private void handleActive(long chatId, String text) {
        GameSession session = sessions.get(chatId);
        switch (session.getState()) {
            case CHOOSING_GAME:
                if (text.equals("/cancel")) {
                    handleCancel(chatId);
                } else if (text.equals("/lose")) {
                    handleLose(chatId);
                } else {
                    handleChoosing(chatId, text);
                }
                break;

            case WAITING_FOR_MOVE:
                if (text.equals("/cancel")) {
                    handleCancel(chatId);
                } else if (text.equals("/lose")) {
                    handleLose(chatId);
                } else {
                    handleMove(chatId, text);
                }
                break;

            case GAME_OVER:
                if (text.equals("/cancel")) {
                    handleCancel(chatId);
                } else {
                    handleGameOver(chatId, text);
                }
                break;
        }
    }

    private void handleCancel(long chatId) {
        sessions.remove(chatId);
        Command help = registry.getCommand("/help");
        bot.sendText(chatId, "Вышел из игры.");
        bot.sendText(chatId, help.execute(chatId, ""));
    }

    private void handleChoosing(long chatId, String text) {
        String gameId;
        switch (text) {
            case "1":
                gameId = "blackjack";
                break;
            case "2":
                gameId = "ride the bus";
                break;
            default:
                bot.sendText(chatId, "Выберите номер игры!", Keyboards.gameChoice());
                return;
        }
        sessions.transition(chatId, BotState.WAITING_FOR_MOVE);

        GameSession session = sessions.get(chatId);
        session.setCurrentGame(gameId);
        String startReply = gameService.startGame(gameId, session);
        bot.sendText(chatId, startReply, moveKeyboardFor(gameId, startReply));
    }

    private void handleLose(long chatId) {
        LoseCommand lose = new LoseCommand(sessions, bot);
        lose.execute(chatId, "");
    }

    private void handleGameOver(long chatId, String text) {
        if (text.equals("/play")) {
            sessions.transition(chatId, BotState.CHOOSING_GAME);
            bot.sendText(chatId, "Выбери игру:\n" + gameService.getGamesList(), Keyboards.gameChoice());
            return;
        }

        if (text.equals("ещё") || text.equals("еще") || text.equals("ещё раз")) {
            sessions.transition(chatId, BotState.WAITING_FOR_MOVE);
            GameSession session = sessions.get(chatId);
            String gameId = session.getCurrentGame() != null ? session.getCurrentGame() : "blackjack";
            String startReply = gameService.startGame(gameId, session);
            bot.sendText(chatId, startReply, moveKeyboardFor(gameId, startReply));
            return;
        }

        bot.sendText(
                chatId,
                "Игра окончена.\nНапиши 'ещё' — сыграть ещё раз\n/play — другая игра\n/cancel — выход",
                Keyboards.gameOver()
        );
    }

    private void handleMove(long chatId, String text) {
        GameSession session = sessions.get(chatId);
        String gameId = session != null && session.getCurrentGame() != null
                ? session.getCurrentGame()
                : "blackjack";

        String reply = gameService.handleMove(gameId, session, text);
        String lowerReply = reply.toLowerCase(Locale.ROOT);

        boolean isLoss = lowerReply.contains("проиграл") || lowerReply.contains("перебор") || lowerReply.contains("дилер выиграл");
        boolean isWin = !isLoss && lowerReply.contains("выиграл");
        boolean isDraw = lowerReply.contains("ничья");

        if (isWin || isLoss || isDraw) {
            Database.GameResult res = isWin
                    ? Database.GameResult.WIN
                    : (isDraw ? Database.GameResult.DRAW : Database.GameResult.LOSS);
            database.recordResult(chatId, gameId, res);
            sessions.transition(chatId, BotState.GAME_OVER);
            reply += "\n\n---\nНапиши 'ещё', чтобы сыграть ещё раз.\n/play — выбрать другую игру.\n/cancel — выйти в меню.";
            bot.sendText(chatId, reply, Keyboards.gameOver());
            return;
        }

        bot.sendText(chatId, reply, moveKeyboardFor(gameId, reply));
    }

    private InlineKeyboardMarkup moveKeyboardFor(String gameId, String reply) {
        if ("blackjack".equals(gameId)) {
            return Keyboards.blackjackMove();
        }
        if ("ride the bus".equals(gameId)) {
            return Keyboards.rideTheBusByReply(reply);
        }
        return null;
    }

    public void handleCallback(CallbackQuery callback) {
        if (callback == null || callback.getMessage() == null) {
            return;
        }
        String data = callback.getData();
        long chatId = callback.getMessage().getChatId();
        bot.answerCallback(callback.getId());

        if (data == null) {
            return;
        }

        if (data.startsWith("game:")) {
            if (!sessions.hasActive(chatId) || sessions.get(chatId).getState() != BotState.CHOOSING_GAME) {
                return;
            }
            String gameId = data.substring(5);
            sessions.transition(chatId, BotState.WAITING_FOR_MOVE);
            GameSession session = sessions.get(chatId);
            session.setCurrentGame(gameId);
            String startReply = gameService.startGame(gameId, session);
            bot.sendText(chatId, startReply, moveKeyboardFor(gameId, startReply));
            return;
        }
        if (data.startsWith("move:")){
            if (!sessions.hasActive(chatId) || sessions.get(chatId).getState() != BotState.WAITING_FOR_MOVE) {
                return;
            }
            String moveText = data.substring("move:".length());
            handleMove(chatId, moveText);
            return;
        }

        switch (data) {
            case "gameover:play":
                if (sessions.hasActive(chatId) && sessions.get(chatId).getState() == BotState.GAME_OVER) {
                    handleGameOver(chatId, "/play");
                }
                break;
            case "gameover:again":
                if (sessions.hasActive(chatId) && sessions.get(chatId).getState() == BotState.GAME_OVER) {
                    handleGameOver(chatId, "ещё");
                }
                break;
            case "gameover:cancel":
                if (sessions.hasActive(chatId) && sessions.get(chatId).getState() == BotState.GAME_OVER) {
                    handleCancel(chatId);
                }
                break;
        }
    }

    private void parseCommand(long chatId, String text) {
        String[] parts = text.split(" ", 2);
        String commandName = parts[0];
        String arg = parts.length > 1 ? parts[1] : "";

        Command cmd = registry.getCommand(commandName);
        if (cmd == null) {
            bot.sendText(chatId, "Неизвестная команда. Напиши /help");
            return;
        }
        String response = cmd.execute(chatId, arg);
        if (commandName.equals("/play")) {
            bot.sendText(chatId, response, Keyboards.gameChoice());
        } else {
            bot.sendText(chatId, response);
        }
    }
}