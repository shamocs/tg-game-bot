package bot;

import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.User;
import botservices.RoomService;
import botservices.SessionManager;
import botservices.GameService;
import botservices.OutgoingMessage;
import commands.CommandRegistry;
import commands.BotReplyCommand;
import botservices.GameSession;
import botservices.BotState;
import commands.Command;
import commands.LoseCommand;
import commands.RoomAwareCommand;
import cards.CardImages;
import games.BlackJackState;
import games.Card;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import rooms.Room;
import rooms.RoomManager;
import rooms.RoomPhase;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CommandHandler {
    private final GameBot bot;
    private final SessionManager sessions = new SessionManager();
    private final GameService gameService = new GameService();
    private final Database database;
    private final RoomManager rooms = new RoomManager();
    private final RoomService roomService;
    private final CommandRegistry registry;

    public CommandHandler(GameBot bot) {
        this(bot, Database.getData());
    }

    public CommandHandler(GameBot bot, Database database) {
        this.bot = bot;
        this.database = database;
        this.database.initTable();
        this.roomService = new RoomService(rooms, gameService, sessions, database);
        this.registry = new CommandRegistry(sessions, gameService, database, roomService);
    }

    public void handle(Update update) {
        if (update.hasCallbackQuery()) {
            handleCallback(update.getCallbackQuery());
            return;
        }

        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        Message message = update.getMessage();
        String text = message.getText().toLowerCase(Locale.ROOT);
        long chatId = message.getChatId();
        String displayName = displayNameOf(message.getFrom());

        System.out.println("[" + chatId + "] получено: " + text);

        // Комната важнее обычной сессии: игрок может быть в ней и в состоянии IN_ROOM.
        if (rooms.findByPlayer(chatId) != null) {
            handleRoom(chatId, text, displayName);
            return;
        }

        if (sessions.hasActive(chatId)) {
            handleActive(chatId, text);
            return;
        }

        if (!text.startsWith("/")) {
            bot.sendText(chatId, "Введите команду! \nДля списка доступных команд напишите /help");
            return;
        }

        parseCommand(chatId, text, displayName);
    }

    // ------------------------------------------------------------------
    // Комнаты
    // ------------------------------------------------------------------

    private void handleRoom(long chatId, String text, String displayName) {
        if (!text.startsWith("/")) {
            send(roomService.move(chatId, text));
            return;
        }

        String[] parts = text.split(" ", 2);
        String commandName = parts[0];
        String arg = parts.length > 1 ? parts[1] : "";

        Command cmd = registry.getCommand(commandName);
        if (cmd instanceof RoomAwareCommand) {
            send(((RoomAwareCommand) cmd).run(chatId, arg, displayName));
            return;
        }

        bot.sendText(chatId,
                "Сейчас это действие недоступно.\n/room — комната, /leave — выйти.",
                roomKeyboard());
    }

    // ------------------------------------------------------------------
    // Одиночные игры
    // ------------------------------------------------------------------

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
                } else if (text.equals("/hint")) {
                    bot.sendText(chatId, registry.getCommand("/hint").execute(chatId, ""));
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

            case IN_ROOM:
                // Сюда попадаем, только если комната уже исчезла (истекла).
                sessions.remove(chatId);
                bot.sendText(chatId, "Комната не найдена или уже истекла.");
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
        sendGameReply(chatId, withHintHint(gameId, startReply), moveKeyboardFor(gameId, startReply), session);
    }

    private void handleLose(long chatId) {
        LoseCommand lose = new LoseCommand(sessions, bot);
        lose.execute(chatId, "");
    }

    /** Подсказка по кнопке. */
    private void handleHint(long chatId) {
        if (!sessions.hasActive(chatId)
                || sessions.get(chatId).getState() != BotState.WAITING_FOR_MOVE) {
            bot.sendText(chatId, "Подсказка доступна в партии блэкджека. Начни: /play");
            return;
        }
        bot.sendText(chatId, registry.getCommand("/hint").execute(chatId, ""));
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
            sendGameReply(chatId, withHintHint(gameId, startReply), moveKeyboardFor(gameId, startReply), session);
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
            sendGameReply(chatId, reply, Keyboards.gameOver(), session);
            return;
        }

        sendGameReply(chatId, reply, moveKeyboardFor(gameId, reply), session);
    }

    /**
     * Отправляет ответ игры: карты игрока и дилер отдельными сообщениями,
     * затем текст с клавиатурой.
     */
    private void sendGameReply(long chatId, String text, InlineKeyboardMarkup keyboard, GameSession session) {
        if (isBlackjack(session)) {
            List<BotAttachment> playerCards = cardAttachments(session, session.getGameContext(), true);
            if (!playerCards.isEmpty()) {
                playerCards.set(0, playerCards.get(0).withCaption("Ваши карты"));
                bot.send(chatId, BotReply.of(null, playerCards));
            }

            List<BotAttachment> dealerCards = cardAttachments(session, session.getGameContext(), false);
            if (!dealerCards.isEmpty()) {
                String caption = dealerCards.size() == 1 ? "Карта дилера" : "Карты дилера";
                dealerCards.set(0, dealerCards.get(0).withCaption(caption));
                bot.send(chatId, BotReply.of(null, dealerCards));
            }
        }
        bot.sendText(chatId, text, keyboard);
    }

    private boolean isBlackjack(GameSession session) {
        return session != null
                && "blackjack".equals(session.getCurrentGame())
                && session.getGameContext() instanceof BlackJackState;
    }

    /** Карты игрока или дилера; дилер до конца партии показывает одну карту. */
    private List<BotAttachment> cardAttachments(GameSession session, Object context, boolean player) {
        BlackJackState state = (BlackJackState) context;
        List<Card> cards;
        int visible;
        if (player) {
            cards = state.playerCards;
            visible = cards.size();
        } else {
            cards = state.dealerCards;
            visible = session.getState() == BotState.GAME_OVER
                    ? cards.size()
                    : Math.min(1, cards.size());
        }

        List<BotAttachment> result = new ArrayList<>();
        for (int i = 0; i < visible; i++) {
            addCard(result, cards.get(i));
        }
        return result;
    }

    private void addCard(List<BotAttachment> attachments, Card card) {
        String url = CardImages.url(card);
        if (url != null) {
            attachments.add(BotAttachment.imageUrl(url));
        }
    }

    /** Добавляет к старту блэкджека подсказку про /hint. */
    private String withHintHint(String gameId, String text) {
        if ("blackjack".equals(gameId) && !text.contains("/hint")) {
            return text + "\n\n💡 /hint или кнопка «Подсказка» — совет по ходу.";
        }
        return text;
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

        if (data.equals("room:begin") || data.equals("room:leave")) {
            Command cmd = registry.getCommand(data.equals("room:begin") ? "/begin" : "/leave");
            if (cmd instanceof RoomAwareCommand) {
                send(((RoomAwareCommand) cmd).run(chatId, "", displayNameOf(callback.getFrom())));
            }
            return;
        }

        if (data.equals("hint")) {
            handleHint(chatId);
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
            sendGameReply(chatId, withHintHint(gameId, startReply), moveKeyboardFor(gameId, startReply), session);
            return;
        }
        if (data.startsWith("move:")){
            String moveText = data.substring("move:".length());
            if (rooms.findByPlayer(chatId) != null) {
                send(roomService.move(chatId,moveText));
                return;
            }
            if (!sessions.hasActive(chatId) || sessions.get(chatId).getState() != BotState.WAITING_FOR_MOVE) {
                return;
            }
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

    private void parseCommand(long chatId, String text, String displayName) {
        String[] parts = text.split(" ", 2);
        String commandName = parts[0];
        String arg = parts.length > 1 ? parts[1] : "";

        Command cmd = registry.getCommand(commandName);
        if (cmd == null) {
            bot.sendText(chatId, "Неизвестная команда. Напиши /help");
            return;
        }

        if (cmd instanceof RoomAwareCommand) {
            send(((RoomAwareCommand) cmd).run(chatId, arg, displayName));
            return;
        }

        if (cmd instanceof BotReplyCommand) {
            bot.send(chatId, ((BotReplyCommand) cmd).reply(chatId, arg));
            return;
        }

        String response = cmd.execute(chatId, arg);
        if (commandName.equals("/play")) {
            bot.sendText(chatId, response, Keyboards.gameChoice());
        } else {
            bot.sendText(chatId, response);
        }
    }

    // ------------------------------------------------------------------
    // Вспомогательное
    // ------------------------------------------------------------------

    private void send(List<OutgoingMessage> messages) {
        for (OutgoingMessage message : messages) {
            Room room = rooms.findByPlayer(message.chatId());
            if (room == null) {
                bot.sendText(message.chatId(), message.text());
                continue;
            }
            if (room.phase() == RoomPhase.LOBBY) {
                bot.sendText(message.chatId(), message.text(), roomKeyboard());
            } else if (room.phase() == RoomPhase.PLAYING && message.moveKeyboard()) {
                bot.sendText(message.chatId(), message.text(), Keyboards.blackjackMove());
            } else {
                bot.sendText(message.chatId(), message.text());
            }
        }
    }

    private static InlineKeyboardMarkup roomKeyboard() {
        return Keyboards.roomLobby();
    }

    private static String displayNameOf(User user) {
        if (user == null) {
            return "Игрок";
        }
        String name = user.getFirstName();
        if (name == null || name.isBlank()) {
            name = user.getUserName();
        }
        return (name == null || name.isBlank()) ? "Игрок" : name.trim();
    }
}
