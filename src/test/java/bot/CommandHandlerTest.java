package bot;

import botservices.BotState;
import botservices.SessionManager;
import commands.TopCommand;
import stats.StatLine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import static org.mockito.ArgumentMatchers.nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("CommandHandler: маршрутизация, контекст, изоляция пользователей")
class CommandHandlerTest {

    private GameBot bot;
    private CommandHandler handler;
    private SessionManager sessions;
    private Database database;

    private static final long USER_1 = 111L;
    private static final long USER_2 = 222L;

    @BeforeEach
    void setUp() throws Exception {
        bot = mock(GameBot.class);              // Objenesis: конструктор GameBot не выполняется,
        // поле handler внутри бота не создаётся — рекурсии нет
        database = mock(Database.class);        // без реального подключения к Postgres
        handler = new CommandHandler(bot, database);
        sessions = extractSessions(handler);    // sessions создаётся внутри CommandHandler
    }

    /* CommandHandler не даёт доступа к sessions (нет DI) — достаём рефлексией. */
    private static SessionManager extractSessions(CommandHandler handler) throws Exception {
        Field f = CommandHandler.class.getDeclaredField("sessions");
        f.setAccessible(true);
        return (SessionManager) f.get(handler);
    }

    //  helpers

    private Update textUpdate(long chatId, String text) {
        Update update = mock(Update.class);
        Message message = mock(Message.class);
        when(update.hasMessage()).thenReturn(true);
        when(update.getMessage()).thenReturn(message);
        when(message.hasText()).thenReturn(true);
        when(message.getText()).thenReturn(text);
        when(message.getChatId()).thenReturn(chatId);
        return update;
    }

    /* Все тексты, отправленные ботом в указанный чат, в порядке вызовов. */
    private List<String> sentTo(long chatId) {
        ArgumentCaptor<String> texts = ArgumentCaptor.forClass(String.class);
        verify(bot, atLeast(0)).sendText(eq(chatId), texts.capture());
        verify(bot, atLeast(0)).sendText(eq(chatId), texts.capture(), nullable(InlineKeyboardMarkup.class));
        return texts.getAllValues();
    }

    private static boolean anyContains(List<String> messages, String fragment) {
        return messages.stream().anyMatch(m -> m.contains(fragment));
    }

    // 1. Фильтр входящих данных (некорректные данные)

    @Test
    @DisplayName("Update без сообщения — бот ничего не отправляет")
    void updateWithoutMessageIsIgnored() {
        Update update = mock(Update.class);
        when(update.hasMessage()).thenReturn(false);

        handler.handle(update);

        verifyNoInteractions(bot);
    }

    @Test
    @DisplayName("Сообщение без текста (стикер/фото) — бот ничего не отправляет")
    void messageWithoutTextIsIgnored() {
        Update update = mock(Update.class);
        Message message = mock(Message.class);
        when(update.hasMessage()).thenReturn(true);
        when(update.getMessage()).thenReturn(message);
        when(message.hasText()).thenReturn(false);

        handler.handle(update);

        verifyNoInteractions(bot);
    }

    // 2. IDLE: не-команда, несуществующая команда, регистр

    @Test
    @DisplayName("IDLE + текст без слеша → 'Введите команду!'")
    void plainTextInIdleAsksForCommand() {
        handler.handle(textUpdate(USER_1, "привет"));

        assertTrue(anyContains(sentTo(USER_1), "Введите команду"));
    }

    @Test
    @DisplayName("IDLE + несуществующая команда → 'Неизвестная команда'")
    void unknownCommandInIdle() {
        handler.handle(textUpdate(USER_1, "/unknown"));

        assertTrue(anyContains(sentTo(USER_1), "Неизвестная команда"));
    }

    @Test
    @DisplayName("IDLE + /HELP эквивалентен /help (CommandHandler приводит к lower case)")
    void commandIsCaseInsensitive() {
        handler.handle(textUpdate(USER_1, "/HELP"));

        List<String> sent = sentTo(USER_1);
        assertFalse(anyContains(sent, "Неизвестная команда"),
                "регистр не должен влиять на поиск команды");
        assertTrue(anyContains(sent, "Доступные команды"),
                "должен прийти список команд от HelpCommand");
    }

    // 3. HelpCommand: корректный / некорректный / безслэшный аргумент

    @Test
    @DisplayName("IDLE + /help → 'Доступные команды'")
    void helpWithoutArgListsCommands() {
        handler.handle(textUpdate(USER_1, "/help"));

        assertTrue(anyContains(sentTo(USER_1), "Доступные команды"));
    }

    @Test
    @DisplayName("IDLE + /help /play → getHelp() команды play ('Начать игру')")
    void helpWithKnownArgReturnsHelp() {
        handler.handle(textUpdate(USER_1, "/help /play"));

        assertTrue(anyContains(sentTo(USER_1), "Начать игру"),
                "должна прийти справка именно по /play");
    }

    @Test
    @DisplayName("IDLE + /help play (без слеша) → тот же результат, HelpCommand добавляет слеш")
    void helpArgWithoutSlashWorks() {
        handler.handle(textUpdate(USER_1, "/help play"));

        assertTrue(anyContains(sentTo(USER_1), "Начать игру"),
                "HelpCommand должен уметь принимать имя без слеша");
    }

    @Test
    @DisplayName("IDLE + /help /unknown → 'Команда не найдена'")
    void helpWithUnknownArgReportsNotFound() {
        handler.handle(textUpdate(USER_1, "/help /unknown"));

        assertTrue(anyContains(sentTo(USER_1), "Команда не найдена"));
    }

    @Test
    @DisplayName("IDLE + /top → ответ TopCommand с таблицей лидеров")
    void topCommandReturnsLeaderboard() {
        when(database.getTopText(USER_1, TopCommand.DEFAULT_LIMIT))
                .thenReturn("🏆 Таблица лидеров (топ-10):\n\n1. Игрок #1 — 5 побед (10 игр) (ты)");

        handler.handle(textUpdate(USER_1, "/top"));

        assertTrue(anyContains(sentTo(USER_1), "Таблица лидеров"));
        verify(database).getTopText(USER_1, TopCommand.DEFAULT_LIMIT);
    }


    // 4. Переход в игру и корректный/некорректный выбор

    @Test
    @DisplayName("/play в IDLE → CHOOSING_GAME + 'Выбери игру'")
    void playInIdleStartsChoosingGame() {
        handler.handle(textUpdate(USER_1, "/play"));

        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState());
        assertTrue(anyContains(sentTo(USER_1), "Выбери игру"));
    }

    @Test
    @DisplayName("Некорректный выбор игры ('abc') → 'Выберите номер игры', состояние не меняется")
    void invalidGameChoiceKeepsChoosingState() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "abc"));

        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState(),
                "некорректный ввод не должен менять состояние");
        assertTrue(anyContains(sentTo(USER_1), "Выберите номер игры"));
    }

    @Test
    @DisplayName("Выбор '1' в CHOOSING_GAME → WAITING_FOR_MOVE + 'waiting for your move'")
    void validGameChoiceTransitionsToWaitingForMove() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        assertEquals(BotState.WAITING_FOR_MOVE, sessions.get(USER_1).getState());
    }

    // 5. КОНТЕКСТ: доступность команд зависит от состояния


    @Test
    @DisplayName("КОНТЕКСТ: /play в CHOOSING_GAME НЕ запускает новую игру, а идёт как 'некорректный выбор'")
    void playCommandIsNotAvailableDuringChoosingGame() {
        handler.handle(textUpdate(USER_1, "/play"));      // → CHOOSING_GAME

        handler.handle(textUpdate(USER_1, "/play"));      // второй /play в игре

        List<String> sent = sentTo(USER_1);
        assertTrue(anyContains(sent, "Выберите номер игры"),
                "в CHOOSING_GAME /play должен попасть в handleChoosing, а не в PlayCommand");
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState(),
                "состояние не должно сброситься заново через PlayCommand");
    }

    @Test
    @DisplayName("КОНТЕКСТ: /help в CHOOSING_GAME не вызывает HelpCommand, а идёт как 'некорректный выбор'")
    void helpCommandIsNotAvailableDuringChoosingGame() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "/help"));

        List<String> sent = sentTo(USER_1);
        assertTrue(anyContains(sent, "Выберите номер игры"),
                "в CHOOSING_GAME /help должен попасть в handleChoosing");
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState());
    }

    @Test
    @DisplayName("КОНТЕКСТ: /play в GAME_OVER работает — переход обратно в CHOOSING_GAME")
    void playCommandWorksInGameOver() {
        handler.handle(textUpdate(USER_1, "/play"));                    // → CHOOSING_GAME
        sessions.transition(USER_1, BotState.GAME_OVER);                // принудительно в GAME_OVER

        handler.handle(textUpdate(USER_1, "/play"));                    // в GAME_OVER /play разрешён

        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState(),
                "в GAME_OVER /play должен запускать новую игру");
        assertTrue(anyContains(sentTo(USER_1), "Выбери игру"));
    }

    @Test
    @DisplayName("КОНТЕКСТ: некорректный ввод в GAME_OVER → 'Игра окончена'")
    void invalidInputInGameOverSaysGameOver() {
        handler.handle(textUpdate(USER_1, "/play"));
        sessions.transition(USER_1, BotState.GAME_OVER);

        handler.handle(textUpdate(USER_1, "привет"));

        assertTrue(anyContains(sentTo(USER_1), "Игра окончена"),
                "в GAME_OVER любой ввод кроме /play и /cancel → 'Игра окончена'");
    }

    // 6. Сквозные команды: /cancel

    @Test
    @DisplayName("/cancel в CHOOSING_GAME → сессия удалена + 'Вышел из игры'")
    void cancelDuringGameRemovesSession() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "/cancel"));

        assertNull(sessions.get(USER_1), "после /cancel сессии быть не должно");
        assertTrue(anyContains(sentTo(USER_1), "Вышел из игры"));
    }

    @Test
    @DisplayName("/CANCEL (верхний регистр) тоже работает — CommandHandler приводит к lower case")
    void cancelIsCaseInsensitive() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "/CANCEL"));

        assertNull(sessions.get(USER_1));
        assertTrue(anyContains(sentTo(USER_1), "Вышел из игры"));
    }


    // 7. ИЗОЛЯЦИЯ пользователей

    @Test
    @DisplayName("Изоляция: /help от user2 не влияет на user1 в игре")
    void usersAreIsolated() {
        handler.handle(textUpdate(USER_1, "/play"));
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState());

        handler.handle(textUpdate(USER_2, "/help"));

        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState(),
                "сессия user1 не должна пострадать");
        assertNull(sessions.get(USER_2), "help не должен создавать игровую сессию");
        assertFalse(anyContains(sentTo(USER_2), "Выберите номер игры"),
                "user2 не в игре — игрового ответа быть не должно");
    }

    @Test
    @DisplayName("Изоляция: /cancel одного пользователя не трогает игру другого")
    void cancelDoesNotAffectOtherUser() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_2, "/play"));
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState());
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_2).getState());

        handler.handle(textUpdate(USER_1, "/cancel"));

        assertNull(sessions.get(USER_1), "user1 вышел");
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_2).getState(),
                "user2 всё ещё в CHOOSING_GAME");
    }

    @Test
    @DisplayName("Изоляция: ответы бота идут в чат того, кто писал")
    void botRepliesGoToCorrectChat() {
        handler.handle(textUpdate(USER_1, "/help"));
        handler.handle(textUpdate(USER_2, "/about"));

        // user1 получил help-текст, user2 — about-текст
        assertTrue(anyContains(sentTo(USER_1), "Доступные команды"));
        assertFalse(anyContains(sentTo(USER_2), "Доступные команды"),
                "user2 не должен получать ответ user1");
    }

    // 8. МУЛЬТИПЛЕЕР: комнаты

    @Test
    @DisplayName("Комнаты: /create создаёт комнату и переводит в IN_ROOM")
    void createRoomCommand() {
        handler.handle(textUpdate(USER_1, "/create"));

        assertEquals(BotState.IN_ROOM, sessions.get(USER_1).getState());
        assertNotNull(sessions.get(USER_1).getRoomCode());
        assertTrue(anyContains(sentTo(USER_1), "Комната"));
    }

    @Test
    @DisplayName("Комнаты: /join по коду добавляет игрока и уведомляет хозяина")
    void joinRoomCommand() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));

        handler.handle(textUpdate(USER_2, "/join " + code));

        assertEquals(BotState.IN_ROOM, sessions.get(USER_2).getState());
        assertEquals(code, sessions.get(USER_2).getRoomCode());
        assertTrue(anyContains(sentTo(USER_1), "вошёл в комнату"));
    }

    @Test
    @DisplayName("Комнаты: /join с неверным кодом даёт понятный ответ")
    void joinUnknownRoomCommand() {
        handler.handle(textUpdate(USER_1, "/join ZZZZZ"));

        assertTrue(anyContains(sentTo(USER_1), "не найдена"));
        assertNull(sessions.get(USER_1));
    }

    @Test
    @DisplayName("Комнаты: /begin не-хозяином отклоняется")
    void beginByNonHostIsRejected() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));

        handler.handle(textUpdate(USER_2, "/begin"));

        assertTrue(anyContains(sentTo(USER_2), "только хозяин"));
    }

    @Test
    @DisplayName("Комнаты: /begin с одним игроком просит второго")
    void beginAloneIsRejected() {
        handler.handle(textUpdate(USER_1, "/create"));

        handler.handle(textUpdate(USER_1, "/begin"));

        assertTrue(anyContains(sentTo(USER_1), "минимум 2"));
    }

    @Test
    @DisplayName("Комнаты: /room показывает код и участников")
    void roomInfoCommand() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));

        handler.handle(textUpdate(USER_1, "/room"));

        assertTrue(anyContains(sentTo(USER_1), "Комната " + code));
    }

    @Test
    @DisplayName("Комнаты: обычная команда внутри комнаты недоступна")
    void otherCommandsUnavailableInRoom() {
        handler.handle(textUpdate(USER_1, "/create"));

        handler.handle(textUpdate(USER_1, "/help"));

        assertTrue(anyContains(sentTo(USER_1), "недоступно"));
    }

    @Test
    @DisplayName("Комнаты: /leave выводит из комнаты и сбрасывает сессию")
    void leaveRoomCommand() {
        handler.handle(textUpdate(USER_1, "/create"));

        handler.handle(textUpdate(USER_1, "/leave"));

        assertNull(sessions.get(USER_1), "сессия сброшена");
        assertTrue(anyContains(sentTo(USER_1), "вышел из комнаты"));
    }

    @Test
    @DisplayName("Комнаты: игрок в комнате не попадает в одиночную игру")
    void roomPlayerIsNotRoutedToSoloGame() {
        handler.handle(textUpdate(USER_1, "/create"));

        handler.handle(textUpdate(USER_1, "/play"));

        assertEquals(BotState.IN_ROOM, sessions.get(USER_1).getState(),
                "состояние комнаты не должно смениться на CHOOSING_GAME");
        assertFalse(anyContains(sentTo(USER_1), "Выбери игру"));
    }

    @Test
    @DisplayName("Комнаты: полный сценарий на реальном движке Blackjack")
    void fullRoomGameFlowWithRealEngine() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));

        handler.handle(textUpdate(USER_1, "/begin"));
        assertTrue(anyContains(sentTo(USER_1), "карты"), "первому игроку пришли его карты");
        assertTrue(anyContains(sentTo(USER_2), "карты"), "второму тоже");

        handler.handle(textUpdate(USER_1, "хватит"));
        handler.handle(textUpdate(USER_2, "хватит"));

        verify(database, atLeastOnce()).recordResult(eq(USER_1), eq("blackjack"), any());
        verify(database, atLeastOnce()).recordResult(eq(USER_2), eq("blackjack"), any());
    }

    @Test
    @DisplayName("Комнаты: кнопки хода приходят только текущему игроку")
    void moveKeyboardOnlyForCurrentPlayer() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));

        handler.handle(textUpdate(USER_1, "/begin"));

        assertTrue(hasMoveKeyboard(USER_1), "текущий игрок должен получить кнопки «взять/хватит»");
        assertFalse(hasMoveKeyboard(USER_2), "ожидающий игрок кнопок не получает");
    }

    @Test
    @DisplayName("Комнаты: после хода кнопки переходят следующему игроку")
    void moveKeyboardPassesToNextPlayer() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));
        handler.handle(textUpdate(USER_1, "/begin"));

        handler.handle(textUpdate(USER_1, "хватит"));

        assertTrue(hasMoveKeyboard(USER_2), "после хода USER_1 ходит USER_2");
    }

    @Test
    @DisplayName("Подсказка: /hint вне партии сообщает, что подсказывать нечего")
    void hintOutsideGame() {
        handler.handle(textUpdate(USER_1, "/hint"));

        assertTrue(anyContains(sentTo(USER_1), "нечего подсказывать"));
    }

    @Test
    @DisplayName("Подсказка: /hint в блэкджеке выдаёт совет")
    void hintDuringBlackjack() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        handler.handle(textUpdate(USER_1, "/hint"));

        assertTrue(anyContains(sentTo(USER_1), "Совет:"));
        assertTrue(anyContains(sentTo(USER_1), "Перебор при доборе"));
    }

    @Test
    @DisplayName("Карты: старт блэкджека присылает карты игрока и дилера раздельно")
    void blackjackStartSendsCardsSeparately() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        ArgumentCaptor<BotReply> captor = ArgumentCaptor.forClass(BotReply.class);
        verify(bot, atLeast(2)).send(eq(USER_1), captor.capture());

        List<BotReply> replies = captor.getAllValues();
        List<BotAttachment> all = new ArrayList<>();
        for (BotReply reply : replies) {
            all.addAll(reply.attachments());
        }

        assertTrue(all.size() >= 3, "две карты игрока и карта дилера");
        assertTrue(all.stream().allMatch(a -> a.kind() == BotAttachment.Kind.URL));
        assertTrue(all.stream().anyMatch(a -> "Ваши карты".equals(a.caption())));
        assertTrue(all.stream().anyMatch(a -> a.caption() != null && a.caption().startsWith("Карта дилера")));
        assertTrue(anyContains(sentTo(USER_1), "Блэкджек"));
        assertTrue(anyContains(sentTo(USER_1), "Подсказка"));
    }

    @Test
    @DisplayName("Подсказка: кнопка «Подсказка» в партии выдаёт совет")
    void hintButtonWorks() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        CallbackQuery callback = mock(CallbackQuery.class);
        Message message = mock(Message.class);
        when(callback.getData()).thenReturn("hint");
        when(callback.getMessage()).thenReturn(message);
        when(message.getChatId()).thenReturn(USER_1);
        when(callback.getId()).thenReturn("cb-1");

        handler.handleCallback(callback);

        assertTrue(anyContains(sentTo(USER_1), "Совет:"));
        verify(bot).answerCallback("cb-1");
    }

    @Test
    @DisplayName("Статистика: /stats присылает график")
    void statsSendsChart() {
        when(database.getStatsText(USER_1)).thenReturn("Всего: 3 игры");
        when(database.getStats(USER_1)).thenReturn(Map.of("blackjack", new StatLine(1, 1, 1)));

        handler.handle(textUpdate(USER_1, "/stats"));

        ArgumentCaptor<BotReply> captor = ArgumentCaptor.forClass(BotReply.class);
        verify(bot).send(eq(USER_1), captor.capture());
        assertTrue(captor.getValue().hasAttachments(), "должен прийти график");
    }

    private boolean hasMoveKeyboard(long chatId) {
        ArgumentCaptor<InlineKeyboardMarkup> captor =
                ArgumentCaptor.forClass(InlineKeyboardMarkup.class);
        verify(bot, atLeast(0)).sendText(eq(chatId), anyString(), captor.capture());
        return captor.getAllValues().stream()
                .filter(markup -> markup != null && markup.getKeyboard() != null)
                .flatMap(markup -> markup.getKeyboard().stream())
                .flatMap(List::stream)
                .anyMatch(button -> button.getCallbackData() != null
                        && button.getCallbackData().startsWith("move:"));
    }

    private static String extractRoomCode(List<String> messages) {
        for (String message : messages) {
            int index = message.indexOf("Комната ");
            if (index >= 0) {
                String rest = message.substring(index + "Комната ".length()).trim();
                return rest.split("\\s+")[0];
            }
        }
        fail("в сообщениях нет кода комнаты");
        return null;
    }
    // 9. КНОПКИ (CallbackQuery) И ОДИНОЧНЫЕ ХОДЫ

    @Test
    @DisplayName("Callback move: в комнате перенаправляет ход в RoomService")
    void callbackMoveInRoomDelegatesToRoomService() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));
        handler.handle(textUpdate(USER_1, "/begin"));

        CallbackQuery callback = mock(CallbackQuery.class);
        Message message = mock(Message.class);
        when(callback.getId()).thenReturn("cb-room-move");
        when(callback.getData()).thenReturn("move:хватит");
        when(callback.getMessage()).thenReturn(message);
        when(message.getChatId()).thenReturn(USER_1);

        handler.handleCallback(callback);

        verify(bot, atLeastOnce()).answerCallback("cb-room-move");
        assertTrue(anyContains(sentTo(USER_1), "остановились"));
    }

    @Test
    @DisplayName("Callback game: в CHOOSING_GAME запускает игру и переводит в WAITING_FOR_MOVE")
    void callbackGameStartsSinglePlayerGame() {
        handler.handle(textUpdate(USER_1, "/play"));

        CallbackQuery callback = mock(CallbackQuery.class);
        Message message = mock(Message.class);
        when(callback.getId()).thenReturn("cb-game");
        when(callback.getData()).thenReturn("game:blackjack");
        when(callback.getMessage()).thenReturn(message);
        when(message.getChatId()).thenReturn(USER_1);

        handler.handleCallback(callback);

        assertEquals(BotState.WAITING_FOR_MOVE, sessions.get(USER_1).getState());
        verify(bot).answerCallback("cb-game");
    }

    @Test
    @DisplayName("Callback move: в одиночной игре обрабатывает ход через handleMove")
    void callbackMoveInSinglePlayerHandlesMove() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        CallbackQuery callback = mock(CallbackQuery.class);
        Message message = mock(Message.class);
        when(callback.getId()).thenReturn("cb-solo-move");
        when(callback.getData()).thenReturn("move:хватит");
        when(callback.getMessage()).thenReturn(message);
        when(message.getChatId()).thenReturn(USER_1);

        handler.handleCallback(callback);

        assertFalse(sentTo(USER_1).isEmpty());
        verify(bot).answerCallback("cb-solo-move");
    }

    @Test
    @DisplayName("GAME_OVER: 'ещё' перезапускает одиночную игру в WAITING_FOR_MOVE")
    void gameOverAgainRestartsGame() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));
        sessions.transition(USER_1, BotState.GAME_OVER);

        handler.handle(textUpdate(USER_1, "ещё"));

        assertEquals(BotState.WAITING_FOR_MOVE, sessions.get(USER_1).getState());
    }
    @Test
    @DisplayName("Callback room:begin и room:leave работают через handleCallback")
    void callbackRoomBeginAndLeave() {
        handler.handle(textUpdate(USER_1, "/create"));
        String code = extractRoomCode(sentTo(USER_1));
        handler.handle(textUpdate(USER_2, "/join " + code));

        CallbackQuery beginCb = mock(CallbackQuery.class);
        Message msg = mock(Message.class);
        when(beginCb.getId()).thenReturn("cb-begin");
        when(beginCb.getData()).thenReturn("room:begin");
        when(beginCb.getMessage()).thenReturn(msg);
        when(msg.getChatId()).thenReturn(USER_1);

        handler.handleCallback(beginCb);
        assertTrue(hasMoveKeyboard(USER_1));

        CallbackQuery leaveCb = mock(CallbackQuery.class);
        when(leaveCb.getId()).thenReturn("cb-leave");
        when(leaveCb.getData()).thenReturn("room:leave");
        when(leaveCb.getMessage()).thenReturn(msg);
        when(msg.getChatId()).thenReturn(USER_1);

        handler.handleCallback(leaveCb);
        assertNull(sessions.get(USER_1));
    }

    @Test
    @DisplayName("Callbacks gameover:again, gameover:play и gameover:cancel в GAME_OVER")
    void callbackGameOverActions() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));
        sessions.transition(USER_1, BotState.GAME_OVER);

        Message msg = mock(Message.class);
        when(msg.getChatId()).thenReturn(USER_1);

        CallbackQuery againCb = mock(CallbackQuery.class);
        when(againCb.getId()).thenReturn("cb-again");
        when(againCb.getData()).thenReturn("gameover:again");
        when(againCb.getMessage()).thenReturn(msg);
        handler.handleCallback(againCb);
        assertEquals(BotState.WAITING_FOR_MOVE, sessions.get(USER_1).getState());
        verify(bot).answerCallback("cb-again");

        sessions.transition(USER_1, BotState.GAME_OVER);
        CallbackQuery playCb = mock(CallbackQuery.class);
        when(playCb.getId()).thenReturn("cb-play");
        when(playCb.getData()).thenReturn("gameover:play");
        when(playCb.getMessage()).thenReturn(msg);
        handler.handleCallback(playCb);
        assertEquals(BotState.CHOOSING_GAME, sessions.get(USER_1).getState());
        verify(bot).answerCallback("cb-play");

        sessions.transition(USER_1, BotState.GAME_OVER);
        CallbackQuery cancelCb = mock(CallbackQuery.class);
        when(cancelCb.getId()).thenReturn("cb-cancel");
        when(cancelCb.getData()).thenReturn("gameover:cancel");
        when(cancelCb.getMessage()).thenReturn(msg);
        handler.handleCallback(cancelCb);
        assertTrue(anyContains(sentTo(USER_1), "Вышел из игры"));
        verify(bot).answerCallback("cb-cancel");
    }

    @Test
    @DisplayName("Одиночная игра: /lose и ход в WAITING_FOR_MOVE")
    void singlePlayerLoseAndMove() {
        handler.handle(textUpdate(USER_1, "/play"));
        handler.handle(textUpdate(USER_1, "1"));

        handler.handle(textUpdate(USER_1, "хватит"));
        assertEquals(BotState.GAME_OVER, sessions.get(USER_1).getState());

        handler.handle(textUpdate(USER_1, "ещё"));
        handler.handle(textUpdate(USER_1, "/lose"));
        assertEquals(BotState.GAME_OVER, sessions.get(USER_1).getState());
    }
}


