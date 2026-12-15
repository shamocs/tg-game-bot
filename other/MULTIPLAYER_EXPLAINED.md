# 🧭 Как устроен мультиплеер (задача 5.8)

Подробный разбор: кто за что отвечает, что и когда вызывается, почему сделано именно так.

---

## 1. Рамки задачи

Что умеет мультиплеер сейчас:

- игра: **Blackjack**;
- 2–4 игрока;
- вход по коду комнаты;
- только личные чаты;
- комнаты в памяти процесса;
- результат каждого игрока пишется в общую статистику (`/stats`, `/top`).

Чего нет:

- групповых чатов;
- сохранения комнат в БД;
- реванша в той же комнате;
- мультиплеерного Ride the Bus;
- таймера хода.

---

## 2. Кто за что отвечает

Проект делится на два независимых трека.

| Трек | Что делает | Где |
|---|---|---|
| **A — инфраструктура** | комнаты, реестр, команды, роутинг, рассылка, статистика | `rooms/*`, `botservices/RoomService`, `commands/Room*`, `bot/CommandHandler` |
| **B — игровая механика** | правила Blackjack, руки, ходы, дилер, итоги | `rooms/games/**` |

Граница проходит по трём интерфейсам: `RoomContext`, `RoomGame`, `RoomUpdate`.

Игровой движок **не знает** про Telegram, команды, БД и сессии.
Инфраструктура **не знает** правил игры: она не решает, кто выиграл, — она только доставляет сообщения и пишет результаты.

---

## 3. Слои

```text
Telegram
   │ Update
   ▼
GameBot / CommandHandler        ← транспорт и роутинг
   │ вызовы
   ▼
RoomService                     ← сценарии: create/join/begin/move/leave
   │
   ├── RoomManager               ← реестр комнат: код → комната, игрок → код
   ├── Room (RoomContext)        ← состояние комнаты и участников
   ├── RoomGame (B)              ← правила игры
   ├── SessionManager            ← состояние пользователя (FSM)
   └── Database                  ← статистика
```

Каждый слой знает только следующий за ним. `RoomService` не отправляет сообщения, а возвращает список `OutgoingMessage`. `CommandHandler` его отправляет. Поэтому всё тестируется без Telegram.

---

## 4. Файлы

```text
rooms/
  Room.java              — комната, реализует RoomContext
  RoomPlayer.java        — участник (chatId, имя, active)
  RoomPhase.java         — LOBBY / PLAYING / FINISHED
  RoomAction.java        — запись журнала действий
  RoomCodeGenerator.java — генерация кодов
  RoomManager.java       — реестр комнат
  JoinStatus.java        — результат входа
  JoinResult.java        — статус + комната

  PlayerView.java        — снимок игрока для движка
  PlayerResult.java      — WIN / LOSS / DRAW
  RoomUpdate.java        — результат шага игры
  RoomContext.java       — что движок видит о комнате
  RoomGame.java          — контракт игры

  games/
    MultiplayerBlackJack.java
    MultiplayerBlackJackState.java
    PlayerHand.java
    HandStatus.java
    TestRoomContext.java   ← тестовый хелпер (лежит в main, техдолг)

botservices/
  RoomService.java       — сценарии комнат
  RoomTexts.java         — тексты лобби
  OutgoingMessage.java   — «кому что отправить»
  BotState.java          — добавлено IN_ROOM
  GameSession.java       — добавлены roomCode и displayName

commands/
  RoomAwareCommand.java  — команда, умеющая вернуть несколько сообщений
  CreateRoomCommand.java — /create
  JoinRoomCommand.java   — /join
  BeginRoomCommand.java  — /begin
  RoomInfoCommand.java   — /room
  LeaveRoomCommand.java  — /leave

bot/
  CommandHandler.java    — роутинг и отправка
  Keyboards.java         — roomLobby(), blackjackMove()
```

---

## 5. Контракты и зачем они

### `RoomContext`

```java
String code();
String gameId();
List<PlayerView> players();   // все, включая active=false, в порядке входа
Object getGameState();
void setGameState(Object state);
void logAction(long actorId, String text);
```

Зачем: движку нужно знать игроков и хранить своё состояние, но он не должен трогать `RoomPlayer`, `RoomManager` или `SessionManager`. `Room` реализует этот интерфейс.

`players()` возвращает **копию** (`List.copyOf`), чтобы B не мог изменить внутренний список комнаты.

### `PlayerView`

```java
record PlayerView(long chatId, String displayName, boolean active)
```

Зачем: снимок участника. `active=false` значит «вышел из комнаты», а не «не его ход». Статус внутри раунда (`ACTIVE/STOOD/BUST/LEFT`) живёт у B в `PlayerHand`.

### `RoomUpdate`

```java
record RoomUpdate(
    String broadcast,                    // общий текст всем активным
    Map<Long, String> personal,          // chatId → личный текст
    Long currentPlayerId,                // чей ход; null после финиша
    boolean finished,
    Map<Long, PlayerResult> results      // кому что записать
)
```

Зачем: один шаг игры может требовать разных сообщений разным людям. Свои карты — только владельцу, общий стол — всем. `RoomUpdate` описывает это, не зная про Telegram.

### `RoomGame`

```java
String gameId();
RoomUpdate start(RoomContext room);
RoomUpdate move(RoomContext room, long playerId, String input);
RoomUpdate leave(RoomContext room, long playerId);
```

Зачем: единый контракт для любой мультиплеерной игры. Сейчас реализация одна — `MultiplayerBlackJack`.

---

## 6. Жизненный цикл комнаты

```mermaid
stateDiagram-v2
    [*] --> LOBBY: /create
    LOBBY --> LOBBY: /join
    LOBBY --> PLAYING: /begin (хост, ≥2)
    PLAYING --> PLAYING: ход
    PLAYING --> FINISHED: партия окончена
    FINISHED --> [*]: все вышли
    LOBBY --> [*]: все вышли
    PLAYING --> PLAYING: /leave одного
```

Правила переходов:

- `/join` разрешён **только в LOBBY**;
- `/begin` — только хост и только при ≥2 активных;
- выход в LOBBY удаляет игрока, выход в PLAYING только гасит `active`;
- когда активных не осталось — комната удаляется.

---

## 7. Как обрабатывается сообщение

```mermaid
flowchart TD
    A[Update] --> B{callback?}
    B -- да --> C[handleCallback]
    B -- нет --> D{есть текст?}
    D -- нет --> E[игнор]
    D -- да --> F[chatId + displayName]
    F --> G{игрок в комнате?}
    G -- да --> H[handleRoom]
    G -- нет --> I{активная сессия?}
    I -- да --> J[handleActive: одиночная игра]
    I -- нет --> K{начинается с /?}
    K -- нет --> L[«Введите команду»]
    K -- да --> M[parseCommand]
```

Почему комната проверяется **до** сессии: игрок в комнате имеет состояние `IN_ROOM`, но если комната истекла, сессия станет ловушкой. Проверка комнаты первой позволяет корректно обработать «комната исчезла».

### `handleRoom`

| Ввод | Что происходит |
|---|---|
| текст без `/` | `RoomService.move(chatId, text)` |
| `/begin`, `/join`, `/leave`, `/room` | выполняются как `RoomAwareCommand` |
| любая другая команда | «Сейчас это действие недоступно» |

### `parseCommand`

Если команда реализует `RoomAwareCommand`, `CommandHandler` вызывает `run(...)` и рассылает **все** полученные сообщения. Так `/create` и `/join` работают из `IDLE`.

---

## 8. Сценарий 1: `/create`

```mermaid
sequenceDiagram
    participant U as Telegram
    participant H as CommandHandler
    participant RS as RoomService
    participant RM as RoomManager
    participant R as Room
    participant S as SessionManager

    U->>H: /create
    H->>H: rooms.findByPlayer(chatId) == null
    H->>RS: create(chatId, name, "")
    RS->>RS: resolveGameId("") = blackjack
    RS->>RS: games.roomGame("blackjack") != null
    RS->>RM: create(chatId, name, "blackjack")
    RM->>RM: code = RoomCodeGenerator.next(...)
    RM->>R: new Room(code, game, hostId, name)
    R->>R: addPlayer(hostId, name)
    RM->>RM: roomsByCode[code] = room
    RM->>RM: codeByPlayer[hostId] = code
    RS->>S: transition(IN_ROOM) + setRoomCode(code)
    RS-->>H: [лобби всем активным]
    H->>U: сообщение + кнопки
```

Почему две мапы в `RoomManager`:

- `roomsByCode` — найти комнату по коду (`/join`, `/room`);
- `codeByPlayer` — найти комнату игрока (`/leave`, роутинг, «одна комната на игрока»).

Забыть вторую — значит потерять игрока: комната есть, а `findByPlayer` возвращает `null`.

---

## 9. Сценарий 2: `/join КОД`

Порядок проверок в `RoomManager.join` — важен:

| № | Проверка | Статус |
|---|---|---|
| 1 | код пустой | `NOT_FOUND` |
| 2 | игрок уже в комнате (этой или другой) | `ALREADY_IN_ROOM` |
| 3 | комнаты нет | `NOT_FOUND` |
| 4 | комната истекла | `NOT_FOUND` + удаление |
| 5 | фаза не `LOBBY` | `GAME_ALREADY_STARTED` |
| 6 | 4 игрока | `FULL` |
| 7 | иначе | `OK` |

Почему «уже в комнате» раньше поиска по коду: если игрок в комнате `ABC12`, а ввёл `ZZZZZ`, полезнее ответить «ты уже в комнате», чем «комната не найдена».

Почему проверка TTL отдельная: `findByPlayer` чистит только комнату самого игрока. Чужую истёкшую комнату надо проверить здесь.

При `OK`:

```java
room.addPlayer(chatId, displayName);
codeByPlayer.put(chatId, normalized);
```

Обе строки обязательны — иначе игрок есть в комнате, но реестр о нём не знает.

---

## 10. Сценарий 3: `/begin`

```text
RoomService.begin
  ├── комнаты нет?              → «Ты не в комнате»
  ├── phase == PLAYING?         → «Партия уже идёт»
  ├── phase == FINISHED?        → «Партия завершена»
  ├── chatId != hostId?         → «только хозяин»
  ├── activeCount < 2?          → «Нужно минимум 2 игрока»
  ├── roomGame == null?         → «мультиплеер недоступен»
  ├── room.setPhase(PLAYING)
  └── deliver(room, game.start(room))
```

`deliver` — центральное место. Оно:

1. рассылает `broadcast` всем активным;
2. рассылает `personal` адресатам;
3. помечает сообщение текущего игрока флагом `moveKeyboard`;
4. записывает результаты (ровно один раз);
5. переводит комнату в `FINISHED`, если `finished`.

---

## 11. Сценарий 4: ход

```mermaid
sequenceDiagram
    participant U1 as Игрок 1
    participant H as CommandHandler
    participant RS as RoomService
    participant G as MultiplayerBlackJack
    participant R as Room

    U1->>H: «взять»
    H->>RS: move(chatId, "взять")
    RS->>G: move(room, chatId, "взять")
    G->>G: проверка очереди
    G->>R: logAction(...)
    G->>G: выдать карту / перебор / хватит
    G->>G: moveToNextPlayer
    G->>G: checkAndFinishIfNeeded
    G-->>RS: RoomUpdate(broadcast, personal, nextPlayer, ...)
    RS->>RS: deliver → сообщения + статистика
    RS-->>H: список OutgoingMessage
    H->>U1: личный текст + кнопки (если ход его)
```

Кто проверяет очередь: **движок** (B), а не роутинг. Инфраструктура передаёт ход любому игроку комнаты, а `move` внутри решает, его ли это ход. Так правила остаются в одном месте.

---

## 12. Что видит игрок

### Общий текст (`broadcast`)

```text
Дилер: [10♠, ?]
Игроки:
- Егор: хватит (20)
- Данил: в игре (карт: 2) [ходит]

Сейчас ход Данила.
```

Чужие карты не раскрываются: только статус и количество карт.

### Личный текст (`personal`)

```text
Ваши карты: [10♠, 10♥] (очки: 20)
Ваш ход: напиши "взять" или "хватит".
```

### Финал

```text
Дилер: [10♠, 8♥] (очки: 18)
Игроки:
- Егор: хватит (20)
- Данил: перебор (24)

🏆 Итоги:
- Егор: 20 очков — победа
- Данил: перебор — поражение

Партия завершена.
```

Лично:

```text
Ваши карты: [10♠, 10♥] (очки: 20)
🎉 Вы выиграли!
```

---

## 13. Клавиатуры

| Где | Кнопки | callback |
|---|---|---|
| Лобби | «Начать игру», «Выйти» | `room:begin`, `room:leave` |
| Партия | «Взять», «Хватит» | `move:взять`, `move:хватит` |

Клавиатура хода приходит **только текущему игроку**. `OutgoingMessage.moveKeyboard` выставляется в `RoomService.deliver` сравнением с `currentPlayerId`.

Внимание: сравнение делается через `equals`, а не `==`:

```java
update.currentPlayerId().equals(entry.getKey())
```

`Long` — объект. `==` сравнивает ссылки, а кэш `Long` работает только для −128…127. Из-за `==` кнопки не приходили игроку с `chatId = 222`.

---

## 14. FSM и сессии

```java
BotState.IN_ROOM
GameSession.roomCode
GameSession.displayName
```

- при `create`/`join`: `transition(IN_ROOM)` и `setRoomCode(code)`;
- при `leave`: `sessions.remove(chatId)`;
- имя берётся из Telegram и передаётся в команду, чтобы не ходить в сеть повторно.

Таймаут сессии — 30 минут. Если сессия истекла, но игрок в комнате, роутинг всё равно найдёт комнату (проверка комнаты идёт первой). Если комната истекла, `handleActive` увидит `IN_ROOM`, сбросит сессию и напишет «Комната не найдена или уже истекла».

---

## 15. `RoomManager`: TTL и хост

TTL — 1 час с `lastActivity`:

```java
room.lastActivity().plus(TTL).isBefore(Instant.now())
```

`lastActivity` обновляется при `addPlayer`, `markLeft`, `removePlayer`, `logAction`.

При выходе:

1. в `LOBBY` — `removePlayer` (игрок исчезает);
2. в `PLAYING` — `markLeft` (`active=false`, игрок остаётся для истории);
3. если вышел хост — хост переходит **первому активному** в порядке входа;
4. если активных не осталось — `dropRoom` (чистит обе мапы);
5. `codeByPlayer.remove(chatId)`.

---

## 16. Статистика

```java
if (room.recordedResults().add(playerId)) {
    database.recordResult(playerId, room.gameId(), dbResult);
}
```

`Set.add` возвращает `false`, если игрок уже был, — поэтому двойная запись невозможна. Это важно: при выходе результат `LOSS` пишется сразу, а в финальных итогах игрок уже не участвует.

Маппинг:

```text
PlayerResult.WIN  → Database.GameResult.WIN
PlayerResult.LOSS → Database.GameResult.LOSS
PlayerResult.DRAW → Database.GameResult.DRAW
```

`/stats` и `/top` не менялись — они уже агрегируют по `chat_id` и `game_id`.

---

## 17. Крайние случаи: где что обрабатывается

| Случай | Где | Что происходит |
|---|---|---|
| Комната не найдена | `RoomManager.join` | `NOT_FOUND` |
| Комната истекла | `findByPlayer` / `join` | удаляется, `NOT_FOUND` |
| Игрок уже в комнате | `join` | `ALREADY_IN_ROOM` |
| 4 игрока | `Room.isFull` | `FULL` |
| Партия уже идёт | `join` | `GAME_ALREADY_STARTED` |
| Не хост на `/begin` | `RoomService.begin` | отказ |
| Один игрок на `/begin` | `RoomService.begin` | отказ |
| Чужой ход | `MultiplayerBlackJack.move` | личная ошибка, ход не меняется |
| Неверный ввод | `MultiplayerBlackJack.move` | личная ошибка |
| Выход в партии | `game.leave` | `LOSS`, ход переходит дальше |
| Все вышли | `RoomService.leave` → `RoomManager.leave` | комната удаляется |
| Хост вышел | `RoomManager.transferHost` | хост переходит |
| Комната истекла у игрока | `handleActive`, ветка `IN_ROOM` | сессия сбрасывается |

---

## 18. Потокобезопасность

Сейчас:

- `RoomManager` использует обычные `HashMap`;
- `SessionManager` — обычный `HashMap`;
- `Room` — `LinkedHashMap` и `ArrayList`.

Проект рассчитан на последовательную обработку апдейтов. Если Telegram начнёт присылать их параллельно, возможны гонки: два игрока одновременно войдут в комнату и оба увидят «3/4».

Что делать при необходимости:

- `ConcurrentHashMap` для реестров;
- `synchronized (room)` на операции комнаты;
- тесты на параллельный вход.

Для учебного проекта пока достаточно, но это записанный риск.

---

## 19. Тесты: что какой уровень проверяет

```text
RoomCodeGeneratorTest   — формат и уникальность кодов
RoomPlayerTest          — нормализация имени, флаг активности
RoomTest                — игроки, порядок, журнал, лимиты
RoomManagerTest         — создание, вход, выход, хост, TTL
RoomServiceTest         — сценарии с фейковым движком
MultiplayerBlackJackTest (B) — правила игры
MultiplayerBlackJackResultTextTest — итоги и личные результаты
CommandHandlerTest      — роутинг, команды, клавиатуры, полный сценарий
```

Принцип: каждый уровень тестируется через свой публичный API и **не зависит** от соседнего.

- `RoomServiceTest` подменяет движок на `FakeRoomGame` → не зависит от B.
- Тесты движка используют `TestRoomContext` → не зависят от `RoomManager`.
- `CommandHandlerTest` прогоняет один полный сценарий на настоящем движке — это интеграционная проверка стыка.

---

## 20. Полный диалог (2 игрока)

```text
Егор: /create
Бот:  🎮 Комната ABC12
      Игра: blackjack
      Статус: ожидание игроков
      Игроки (1/4):
      1. Егор 👑
      /begin — начать ...

Данил: /join ABC12
Бот(Данил): лобби 2/4
Бот(Егор):  Данил вошёл в комнату.

Егор: /begin
Бот(Егор):  Дилер: [10♠, ?]
            Игроки:
            - Егор: в игре (карт: 2) [ходит]
            ...
            Ваши карты: [10♠, 10♥] (очки: 20)
            Ваш ход: напиши "взять" или "хватит".
Бот(Данил): ... Сейчас ход Егора.

Егор: хватит
Бот(Данил): ... [ходит] у Данила + личные карты + кнопки

Данил: взять        → перебор
Бот:  🏆 Итоги:
      - Егор: 20 очков — победа
      - Данил: перебор — поражение

Данил: /leave
Бот(Егор): Данил вышел из комнаты.
```

---

## 21. Что улучшить дальше

1. **Реванш** — возвращать комнату в `LOBBY` после финиша.
2. **Таймер хода** — иначе партия висит, если игрок ушёл.
3. **Мультиплеерный Ride the Bus** — нужен новый `RoomGame`.
4. **Тестовый хелпер** — перенести `TestRoomContext` из `main` в `test`.
5. **Потокобезопасность** — `ConcurrentHashMap` и блокировки комнаты.
6. **Реальный E2E** — прогон на 2–4 аккаунтах в Telegram.

---

## 22. Короткая шпаргалка

- `CommandHandler` — решает, **куда** отправить.
- `RoomService` — решает, **что** произошло, и собирает сообщения.
- `RoomManager` — знает, **кто где**.
- `Room` — хранит **состояние** комнаты.
- `RoomGame` — знает **правила**.
- `RoomUpdate` — описывает **результат шага**.
- `OutgoingMessage` — описывает **доставку**.
- `Database` — хранит **итог**.

Одна фраза: **команда → сервис → правило → результат → рассылка → статистика.**