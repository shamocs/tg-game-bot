# 📜 Контракт мультиплеера: комнаты и Blackjack

Статус: **заморожен** до начала параллельной работы A и B.
Изменения — только отдельным коммитом в `main` по согласованию обеих сторон.

---

## 1. Рамки MVP

Входит:

- мультиплеерный **Blackjack**;
- 2–4 игрока;
- только личные чаты (каждый игрок пишет боту в личку);
- комнаты в памяти;
- одна комната на игрока;
- создание комнаты, вход по коду, лобби, старт, ходы, выход;
- запись результата каждого игрока в существующую статистику.

Не входит:

- групповые чаты;
- сохранение комнат в БД;
- мультиплеерный Ride the Bus;
- реванш в той же комнате;
- deep link `?start=CODE`;
- таймер хода.

---

## 2. Правила комнат

| Ситуация | Поведение |
|---|---|
| Хост вышел из лобби | Хост переходит следующему активному игроку; пустая комната удаляется |
| Игрок вышел во время партии | `LOSS`, игрок помечается `active=false`, игра продолжается без него |
| Повторный `/join` тем же игроком | Игнорируется, показывается текущее лобби |
| Комната заполнена | Вход запрещён: «Комната заполнена (4/4)» |
| Комната не найдена или истекла | «Комната не найдена или уже истекла» |
| Максимум игроков | 4 |
| Минимум для старта | 2 активных игрока |
| TTL комнаты | 1 час с последней активности |
| Хранение | В памяти процесса |
| Идентификатор игрока | `chatId` (только личные чаты) |

Лог действий комнаты хранится отдельно и **не заменяет** игровое состояние.

---

## 3. Пакеты и структура

```text
src/main/java/
  rooms/
    RoomPhase.java              // A
    PlayerResult.java           // контракт
    PlayerView.java             // контракт
    RoomUpdate.java             // контракт
    RoomContext.java            // контракт
    RoomGame.java               // контракт
    Room.java                   // A
    RoomPlayer.java             // A
    RoomAction.java             // A
    RoomCodeGenerator.java      // A
    RoomManager.java            // A
    JoinStatus.java             // A
    JoinResult.java             // A
    games/
      MultiplayerBlackJack.java       // B
      MultiplayerBlackJackState.java  // B
      PlayerHand.java                 // B
      HandStatus.java                 // B
```

A не импортирует классы из `rooms.games`.
B импортирует только контрактные типы из `rooms`.

---

## 4. Контрактные типы

### 4.1 `PlayerResult`

```java
public enum PlayerResult {
    WIN,
    LOSS,
    DRAW
}
```

Не зависит от `bot.Database`. A сам маппит в `Database.GameResult`.

### 4.2 `PlayerView`

```java
public record PlayerView(
        long chatId,
        String displayName,
        boolean active
) {}
```

Порядок в списке — порядок входа в комнату.

### 4.3 `RoomUpdate`

```java
public record RoomUpdate(
        String broadcast,
        Map<Long, String> personal,
        Long currentPlayerId,
        boolean finished,
        Map<Long, PlayerResult> results
) {}
```

Семантика:

- `broadcast` — общий текст всем активным игрокам; может быть `null` или пустым;
- `personal` — `chatId -> текст`; никогда не `null`, минимум `Map.of()`;
- `currentPlayerId` — чей следующий ход; `null` после финиша;
- `finished` — партия завершена;
- `results` — кому какой результат записать; никогда не `null`, минимум `Map.of()`;
- `results` может быть непустым и при `finished=false` — при выходе игрока;
- тексты — plain text, без Markdown/HTML.

### 4.4 `RoomContext`

```java
public interface RoomContext {
    String code();
    String gameId();
    List<PlayerView> players();
    Object getGameState();
    void setGameState(Object state);
    void logAction(long actorId, String text);
}
```

Гарантии:

- `players()` возвращает всех участников в порядке входа, включая `active=false`;
- B обязан сам фильтровать неактивных;
- `getGameState()`/`setGameState()` — единственное место хранения состояния партии;
- `logAction` добавляет запись в лог комнаты; A ограничивает лог последними 50 записями;
- `code()` — код комнаты, например `ABC12`;
- `gameId()` — `blackjack`.

### 4.5 `RoomGame`

```java
public interface RoomGame {
    String gameId();
    RoomUpdate start(RoomContext room);
    RoomUpdate move(RoomContext room, long playerId, String input);
    RoomUpdate leave(RoomContext room, long playerId);
}
```

Правила:

- реализация **stateless**: всё состояние в `RoomContext.getGameState()`;
- `start` вызывается один раз, только в `LOBBY`, при 2–4 активных игроках;
- `move` вызывается только в `PLAYING`;
- `move` сам проверяет очередь и корректность ввода;
- `leave` вызывается только в `PLAYING`, до удаления игрока из комнаты;
- пользовательские ошибки не бросают исключения, а возвращаются в `RoomUpdate`;
- класс `MultiplayerBlackJack` имеет пустой конструктор и `gameId() = "blackjack"`.

---

## 5. Гарантии A

A обязуется:

1. Вызывать методы `RoomGame` под блокировкой комнаты. B не обязан быть потокобезопасным.
2. Вызывать `start` только при 2–4 активных игроках и фазе `LOBBY`.
3. Вызывать `move` только в фазе `PLAYING`; очередь проверяет B.
4. Вызывать `leave` до удаления/пометки игрока.
5. Отправлять `broadcast` всем активным игрокам.
6. Отправлять `personal` адресатам; неактивным не отправлять.
7. Отправлять `broadcast` раньше `personal`.
8. Записывать каждый `PlayerResult` ровно один раз на игрока за комнату.
9. Использовать `Set<Long> recordedResults` для защиты от повторной записи.
10. Переводить комнату в `FINISHED` при `finished=true`.
11. Не определять исход партии по тексту сообщений.
12. Маппить `PlayerResult` → `Database.GameResult`:

```text
WIN  -> Database.GameResult.WIN
LOSS -> Database.GameResult.LOSS
DRAW -> Database.GameResult.DRAW
```

13. Чистить комнату по TTL и сбрасывать устаревший `roomCode` в сессии.
14. Не показывать `chatId` пользователям.

---

## 6. Гарантии B

B обязуется:

1. Не импортировать `bot.*`, `commands.*`, `Database`, Telegram API.
2. Не хранить состояние в полях `MultiplayerBlackJack`; только в `RoomContext.gameState`.
3. В `start` инициализировать состояние и вернуть первого активного игрока в `currentPlayerId`.
4. В `move` отклонять ход не текущего игрока.
5. В `move` при неверном вводе возвращать личную ошибку, не меняя `currentPlayerId` и не завершая игру.
6. В `leave` помечать игрока как вышедшего, возвращать `LOSS` для него.
7. В финальных `results` не дублировать игроков, уже получивших результат при выходе.
8. При завершении возвращать `finished=true`, `currentPlayerId=null` и результаты всех активных игроков.
9. Не раскрывать чужие карты во время партии.
10. Использовать plain text.
11. Поддерживать команды хода: `взять`, `хватит` (регистр не важен).
12. При выходе последнего активного игрока корректно завершить партию.

---

## 7. Логика комнаты

### 7.1 Фазы

```java
public enum RoomPhase {
    LOBBY,
    PLAYING,
    FINISHED
}
```

Переходы:

```text
create              -> LOBBY
join (LOBBY)        -> LOBBY
begin (LOBBY, >=2)  -> PLAYING
finished=true       -> FINISHED
leave (LOBBY)       -> LOBBY или удаление
leave (PLAYING)     -> PLAYING или FINISHED
leave (FINISHED)    -> FINISHED или удаление
```

### 7.2 Код комнаты

- длина — 5 символов;
- алфавит — `ABCDEFGHJKLMNPQRSTUVWXYZ23456789`;
- без `O`, `0`, `I`, `1`;
- хранится в верхнем регистре;
- ввод обрезается и переводится в верхний регистр;
- уникальность проверяется при создании.

### 7.3 `RoomManager`

A-внутренний API, B его не использует:

```java
public class RoomManager {
    public Room create(long hostId, String hostName, String gameId);
    public JoinResult join(String code, long chatId, String displayName);
    public Room findByCode(String code);
    public Room findByPlayer(long chatId);
    public void leave(long chatId);
    public void cleanupExpired();
}
```

```java
public enum JoinStatus {
    OK,
    NOT_FOUND,
    FULL,
    ALREADY_IN_ROOM,
    GAME_ALREADY_STARTED   // добавлено: вход только в LOBBY
}

public record JoinResult(JoinStatus status, Room room) {}
```

Правила:

- `create` создаёт комнату, кладёт хоста, генерирует уникальный код;
- `join` нормализует код, проверяет TTL, лимит и повторный вход;
- `findByPlayer` возвращает `null`, если игрок не в комнате;
- `leave` удаляет игрока; при необходимости передаёт хоста; пустую комнату удаляет;
- `cleanupExpired` удаляет комнаты старше TTL.

---

## 8. Логика мультиплеерного Blackjack

### 8.1 Состояние

```text
MultiplayerBlackJackState
  Deck deck
  List<Card> dealerCards
  Map<Long, PlayerHand> hands     // LinkedHashMap, порядок входа
  List<Long> turnOrder
  int currentIndex
  boolean dealerPlayed
  boolean finished

PlayerHand
  List<Card> cards
  HandStatus status

HandStatus
  ACTIVE
  STOOD
  BUST
  LEFT
```

### 8.2 Старт

- перемешать колоду;
- каждому активному игроку — 2 карты;
- дилеру — 2 карты, вторая скрыта;
- `currentPlayerId` — первый активный игрок;
- `results` пустой, `finished=false`;
- в публичном тексте видны карты дилера только до скрытой.

### 8.3 Ход

- ход принимается только от `currentPlayerId`;
- `взять` — добавить карту;
- если сумма > 21 — `BUST`, ход переходит дальше;
- `хватит` — `STOOD`, ход переходит дальше;
- если у текущего игрока `LEFT`, он пропускается;
- если активных игроков не осталось — дилер не добирает, партия завершается.

### 8.4 Дилер и итоги

- дилер добирает, пока сумма <= 17;
- после этого карты дилера раскрываются;
- сравнение для каждого игрока:

```text
игрок BUST                     -> LOSS
дилер BUST                     -> WIN
очки игрока > очки дилера      -> WIN
очки игрока < очки дилера      -> LOSS
равенство                      -> DRAW
```

- результаты возвращаются в `RoomUpdate.results`;
- `finished=true`, `currentPlayerId=null`.

### 8.5 Выход во время партии

- игрок получает `LOSS`;
- статус `LEFT`;
- если был его ход — ход переходит следующему;
- если активных не осталось — партия завершается;
- в финальных результатах вышедший не повторяется.

---

## 9. FSM, команды и роутинг

### 9.1 FSM

```java
BotState.IN_ROOM
GameSession.getRoomCode()
GameSession.setRoomCode(String)
```

### 9.2 Команды

| Команда | Назначение |
|---|---|
| `/create [game]` | создать комнату; по умолчанию `blackjack` |
| `/join КОД` | войти в комнату |
| `/begin` | начать игру (только хост) |
| `/leave` | выйти из комнаты |
| `/room` | показать код, игру, фазу и участников |

`/start` не используем: Telegram резервирует его под deep link и системный старт.
Для старта партии — `/begin` или кнопка `room:begin`.

### 9.3 Callback-коды

```text
room:create
room:join
room:begin
room:leave
```

Ходы игры продолжают использовать существующий префикс `move:`.

### 9.4 Роутинг

Порядок в `CommandHandler.handle`:

```text
1. callback -> handleCallback
2. message:
   a. если RoomManager.findByPlayer(chatId) != null
        -> keepAlive сессий участников
        -> handleRoom(room, chatId, text)
   b. иначе если SessionManager.hasActive(chatId)
        -> handleActive(chatId, text)
   c. иначе команда / обычный текст
```

Если сессия в `IN_ROOM`, но комната не найдена — сбросить состояние в `IDLE` и сообщить об истечении.

### 9.5 Действия по фазам

| Фаза | Разрешено |
|---|---|
| `LOBBY` | `/room`, `/begin`, `/leave`, повторный `/join` (игнор) |
| `PLAYING` | ходы, `/room`, `/leave` |
| `FINISHED` | `/room`, `/leave` |

Остальные команды в комнате недоступны.

### 9.6 Сессии

- при create/join: `sessions.transition(chatId, IN_ROOM)`, `session.setRoomCode(code)`;
- при любом действии в комнате обновлять `lastActivity` всех участников;
- при leave: `sessions.remove(chatId)` или `transition(chatId, IDLE)` + `setRoomCode(null)`.

---

## 10. UX и сообщения

### 10.1 Лобби

```text
🎮 Комната ABC12
Игра: Blackjack
Хозяин: Егор
Игроки (2/4):
1. Егор
2. Данил

/begin — начать игру (хозяину)
/join ABC12 — пригласить друга
/leave — выйти
```

Кнопки:

- `room:begin` — «Начать игру» (только хост);
- `room:leave` — «Выйти».

При входе игрока лобби переотправляется всем.

### 10.2 Игра

- общий текст — всем;
- личные карты — только владельцу;
- кнопки `move:взять`, `move:хватит` — только текущему игроку;
- остальным — «Сейчас ход ...».

### 10.3 Ошибки

| Случай | Текст |
|---|---|
| Комната не найдена/истекла | `Комната не найдена или уже истекла.` |
| Комната заполнена | `Комната заполнена (4/4).` |
| Повторный вход | `Вы уже в комнате ABC12.` |
| Не хост | `Начать игру может только хозяин комнаты.` |
| Мало игроков | `Нужно минимум 2 игрока.` |
| Не та фаза | `Сейчас это действие недоступно.` |
| Не тот ход | `Сейчас ход другого игрока.` |
| Неверный ввод | `Напиши "взять" или "хватит".` |
| Выход во время партии | `Вы вышли. Засчитано поражение.` |

---

## 11. Статистика

- при `finished=true` A записывает результаты всем игрокам из `results`;
- при выходе во время партии A записывает `LOSS` сразу;
- повторная запись запрещена через `recordedResults`;
- вызов: `database.recordResult(chatId, gameId, result)`;
- `gameId` = `blackjack`;
- `/stats` и `/top` не меняются.

---

## 12. Разделение работ

| № | Разраб A | Разраб B |
|---|---|---|
| 0 | Вместе: контракт и коммит в `main` | Вместе: контракт и коммит в `main` |
| 1 | `PlayerView`, `PlayerResult`, `RoomUpdate` | — |
| 2 | `RoomContext`, `RoomGame` | — |
| 3 | `Room`, `RoomPlayer`, `RoomAction`, `RoomCodeGenerator` | `MultiplayerBlackJackState`, `PlayerHand`, `HandStatus` |
| 4 | `RoomManager`, `JoinStatus`, `JoinResult` | `MultiplayerBlackJack.start` |
| 5 | `RoomManagerTest` | `move`: hit/stand, очередь |
| 6 | `BotState.IN_ROOM`, `GameSession.roomCode` | `move`: bust, переход хода |
| 7 | Команды `/create`, `/join`, `/begin`, `/leave`, `/room` | Дилер, итоги, `PlayerResult` |
| 8 | `CommandHandler`: роутинг, лобби, рассылка | `leave`: поражение и продолжение |
| 9 | `CommandHandlerTest` с `FakeRoomGame` | `MultiplayerBlackJackTest` с `FakeRoomContext` |
| 10 | Интеграция: реальный `MultiplayerBlackJack`, статистика | Помощь с фиксами, проверка сценария |
| 11 | README и DECOMPOSITION | Ручной прогон на 2–4 аккаунтах |

Ветки:

- A — `feature/rooms-infra`;
- B — `feature/mp-blackjack`;
- обе от контрактного коммита;
- merge: сначала A, затем B.

---

## 13. Владение файлами

| Путь | Владелец |
|---|---|
| `src/main/java/rooms/*.java` (кроме `games`) | A |
| `src/main/java/rooms/games/**` | B |
| `src/main/java/bot/CommandHandler.java`, `Keyboards.java` | A |
| `src/main/java/botservices/BotState.java`, `GameSession.java` | A |
| `src/main/java/commands/Room*Command.java`, `CommandRegistry.java`, `HelpCommand.java` | A |
| `src/test/java/rooms/*Test.java` (кроме `games`) | A |
| `src/test/java/rooms/games/**` | B |
| Контрактные файлы `PlayerResult`, `PlayerView`, `RoomUpdate`, `RoomContext`, `RoomGame` | A+B, только по согласованию |

---

## 14. Тесты

### A

`RoomManagerTest`:

- генерация и уникальность кода;
- регистронезависимый вход;
- повторный вход;
- лимит 4;
- выход и передача хоста;
- удаление пустой комнаты;
- TTL.

`CommandHandlerTest` с `FakeRoomGame`:

- `/create`, `/join`, `/begin`, `/leave`, `/room`;
- отказ не-хосту;
- отказ при <2 игроках;
- рассылка лобби;
- ошибки комнат;
- запись результатов один раз.

### B

`MultiplayerBlackJackTest` с `FakeRoomContext`:

- старт и раздача;
- очередь ходов;
- чужой ход отклоняется;
- неверный ввод;
- перебор;
- дилер и итоги;
- выход = поражение;
- все вышли/все bust;
- отсутствие чужих карт в публичном тексте.

### Интеграция

- реальные `RoomManager` + `MultiplayerBlackJack`;
- мок `GameBot` и `Database`;
- два игрока: create → join → begin → ходы → finish;
- проверка рассылки и записи статистики.

---

## 15. Definition of Done

- [ ] контрактные файлы созданы и закоммичены;
- [ ] A и B работают в разных ветках без пересечения файлов;
- [ ] `RoomManager` покрыт тестами;
- [ ] `MultiplayerBlackJack` покрыт тестами;
- [ ] 2 игрока проходят полный сценарий;
- [ ] 4 игрока помещаются, 5-й получает отказ;
- [ ] повторный `/join` игнорируется;
- [ ] выход хоста из лобби передаёт хоста;
- [ ] выход во время партии засчитывается как поражение;
- [ ] истёкшая/несуществующая комната даёт понятное сообщение;
- [ ] результаты попадают в `/stats` и `/top`;
- [ ] `mvn test` зелёный;
- [ ] README и DECOMPOSITION обновлены.