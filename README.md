# 🃏 tg-game-bot

Telegram-бот с карточными играми: одиночный и мультиплеерный **Blackjack**, **Ride the Bus**, статистика и подсказки.

![Java](https://img.shields.io/badge/Java-17-orange)
![Maven](https://img.shields.io/badge/Maven-3.9-blue)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791)
![Tests](https://img.shields.io/badge/tests-280-brightgreen)
![Coverage](https://img.shields.io/badge/coverage-83%25-green)

---

## ✨ Возможности

- 🎮 две игры: Blackjack и Ride the Bus;
- 👥 мультиплеер по коду комнаты на 2–4 игрока;
- 🖼 карты приходят картинками из Deck of Cards API;
- 💡 подсказка по ходу в блэкджеке;
- 📊 личная статистика и график побед;
- 🏆 таблица лидеров;
- ⌨️ inline-кнопки для выбора игры и ходов;
- 🗄 результаты партий хранятся в PostgreSQL.

---

## 🚀 Быстрый старт

### 1. База данных

Нужен PostgreSQL и база `Database`:

```sql
CREATE DATABASE "Database";
```

| Переменная | Значение по умолчанию |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/Database` |
| `DB_USER` | `postgres` |
| `DB_PASSWORD` | `postgres` |

Таблица `player_game_stats` создаётся автоматически при старте.

### 2. Токен бота

```powershell
$env:BOT_TOKEN="123456:AA..."
```

### 3. Запуск

Запустить `bot.Main` из IDE или из консоли:

```powershell
mvn compile exec:java -Dexec.mainClass=bot.Main
```

---

## 💬 Команды

| Команда | Назначение |
|---|---|
| `/help` | список команд; `/help <команда>` — справка |
| `/about` | информация о боте |
| `/authors` | авторы проекта |
| `/play` | меню игр и старт одиночной партии |
| `/stats` | личная статистика с графиком |
| `/top` | топ-10 игроков по победам |
| `/hint` | подсказка в блэкджеке |
| `/create [игра]` | создать комнату |
| `/join КОД` | войти в комнату |
| `/begin` | начать партию в комнате |
| `/room` | показать комнату |
| `/leave` | выйти из комнаты |
| `/cancel` | выйти из одиночной партии |
| `/lose` | техническая команда завершения партии |

---

## 🎮 Игры

### Blackjack

- «взять» или «хватит»;
- подсчёт очков: туз 11, при переборе понижается до 1;
- победа, поражение, ничья;
- в мультиплеере: у каждого своя рука, дилер общий, ход по очереди;
- карты показываются картинками, дилер и игрок — отдельными сообщениями.

### Ride the Bus

- четыре этапа: цвет, выше/ниже, inside/outside, масть;
- ошибка на любом этапе — поражение;
- только одиночный режим.

---

## 🏗 Архитектура

```mermaid
flowchart TB
    User([Пользователь])
    User -->|Update| Bot[GameBot]
    Bot --> Handler[CommandHandler]

    Handler --> Registry[CommandRegistry]
    Handler --> Sessions[SessionManager]
    Handler --> RoomService[RoomService]
    Handler --> GameService[GameService]
    Handler --> Database[(Database)]

    RoomService --> RoomManager[RoomManager]
    RoomService --> GameService
    RoomManager --> Room[Room]
    Room --> RoomGame[RoomGame]
    RoomGame --> MP[MultiplayerBlackJack]

    GameService --> Solo[BlackJack / RideTheBus]
    GameService --> MP

    Handler -.-> Cards[CardImages / CardSource]
    Handler -.-> Chart[StatsChartRenderer]
    Handler -.-> Hint[HintEngine]
    GameService -.-> Hint
    Hint --> Score[ScoreCalculator]

    Handler -->|BotReply: текст, фото, альбом| Bot
    Bot -->|Telegram API| User
```

### Слои

| Слой | Пакеты | Ответственность |
|---|---|---|
| Транспорт | `bot` | приём `Update`, отправка ответов и фото, БД, клавиатуры |
| Сценарии | `botservices`, `commands` | сессии, комнаты, команды, тексты |
| Игровая логика | `games`, `rooms`, `rooms.games` | правила, состояние, комнаты, мультиплеер |
| Данные и расчёты | `cards`, `stats`, `hints` | источник карт, график, подсказка |

### Принципы

- игровая логика не знает про Telegram, а транспорт не знает правил;
- ответ бота — не строка, а `BotReply`: текст, вложения, клавиатура;
- источник карт заменяем: локальный, внешний или с откатом;
- игровое состояние живёт в объекте игры, а не в статических полях;
- каждая команда возвращает результат, ничего не отправляя напрямую.

### Структура проекта

```text
src/main/java
├── bot/            GameBot, CommandHandler, Keyboards, Database, BotReply
├── botservices/    SessionManager, GameSession, BotState, GameService, RoomService
├── commands/       Command, RoomAwareCommand, BotReplyCommand и 14 команд
├── games/          Card, Deck, Game, BlackJack, RideTheBus, ScoreCalculator
├── rooms/          Room, RoomManager, RoomContext, RoomGame, RoomUpdate
│   └── games/      MultiplayerBlackJack и его состояние
├── cards/          CardImages, CardSource, DeckOfCardsClient, Fallback
├── stats/          StatsChartRenderer, StatLine
└── hints/          HintEngine, OddsCalculator, Hint
```

---

## 🔄 Как проходит ход

```mermaid
sequenceDiagram
    participant U as Игрок
    participant H as CommandHandler
    participant S as SessionManager
    participant G as GameService
    participant B as BlackJack
    participant D as Database
    participant T as Telegram

    U->>T: /play
    T->>H: Update
    H->>S: transition(CHOOSING_GAME)
    H->>T: меню игр + кнопки

    U->>T: «1»
    T->>H: Update
    H->>S: transition(WAITING_FOR_MOVE)
    H->>G: startGame("blackjack", session)
    G->>B: start(session)
    B-->>H: текст + состояние
    H->>T: карты игрока, карта дилера, текст

    U->>T: «взять»
    T->>H: Update
    H->>G: handleMove(...)
    G->>B: move(session, "взять")
    B-->>H: результат и новые карты
    H->>D: recordResult(...) при завершении
    H->>T: обновлённые карты + текст
```

Ключевая идея: `CommandHandler` не считает очки и не решает, кто выиграл. Он только
передаёт ход и рассылает то, что вернула игра.

---

## 👥 Мультиплеер

```mermaid
sequenceDiagram
    participant A as Игрок A
    participant B as Игрок B
    participant H as CommandHandler
    participant RS as RoomService
    participant RM as RoomManager
    participant G as MultiplayerBlackJack

    A->>H: /create
    H->>RS: create(...)
    RS->>RM: create(host, game)
    RM-->>A: код ABC12

    B->>H: /join ABC12
    H->>RS: join(...)
    RS->>RM: join(code, B)
    RS-->>A: «B вошёл»
    RS-->>B: лобби

    A->>H: /begin
    H->>RS: begin(...)
    RS->>G: start(room)
    G-->>A: свои карты
    G-->>B: свои карты

    A->>H: «хватит»
    H->>RS: move(...)
    RS->>G: move(room, A, "хватит")
    G-->>B: ход перешёл к B
```

Правила:

- 2–4 игрока, комнаты в памяти, TTL 1 час;
- код из 5 символов без `O/0/I/1`, регистр не важен;
- один игрок — одна комната;
- вход только в лобби;
- хост вышел — хост переходит первому активному;
- выход в партии — поражение, игра продолжается;
- статистика пишется один раз за партию.

---

## 💡 Подсказка

`/hint` доступна в партии блэкджека: командой или кнопкой «💡 Подсказка».

```text
Совет: хватит.
Почему: 12 против слабой карты дилера (4) — стой.
Открытая карта дилера: 4♦.
Перебор при доборе: 33%.
```

Как считается:

```text
ScoreCalculator  → очки руки
OddsCalculator   → шанс перебора по оставшейся колоде
HintEngine       → решение по упрощённой базовой стратегии
```

Стратегия для «жёстких» рук:

| Рука | Дилер 2–3 | 4–6 | 7+ |
|---|---|---|---|
| 12 | взять | хватит | взять |
| 13–16 | хватит | хватит | взять |
| 17+ | хватит | хватит | хватит |
| ≤11 | взять | взять | взять |

Процент перебора — не единственный критерий: 12 против 4 стоит, хотя перебор всего ~33%,
потому что дилер с 4 часто перебирает.

---

## 🖼 Карты и внешний API

```mermaid
flowchart LR
    Game[Игра] --> Source[CardSource]
    Source --> Remote[RemoteCardSource]
    Source --> Local[LocalCardSource]
    Remote --> Client[DeckOfCardsClient]
    Client --> API[(Deck of Cards API)]
    Source --> Fallback[FallbackCardSource]
    Fallback -->|ошибка сети| Local
```

- карты приходят картинками: `https://deckofcardsapi.com/static/img/7H.png`;
- при сбое сети `FallbackCardSource` молча переключается на локальную колоду;
- карта показывается текстом, если URL не построился;
- игрок и дилер — разные сообщения с подписями «Ваши карты» и «Карта дилера».

---

## 📊 Статистика и база данных

```mermaid
erDiagram
    PLAYER_GAME_STATS {
        bigint chat_id PK
        varchar game_id PK
        int games_played
        int wins
        int losses
        int draws
        timestamp updated_at
    }
```

- первичный ключ `(chat_id, game_id)`;
- обновление через `INSERT ... ON CONFLICT DO UPDATE`;
- `/stats` — текст и PNG-график;
- `/top` — топ-10 по победам, без `chat_id`, с пометкой `(ты)`;
- мультиплеер пишет результат каждого игрока ровно один раз.

---

## 🧪 Тесты и качество

```mermaid
pie showData
    title Тесты задачи 6 (64)
    "Правила и подсказки" : 21
    "Карты и API" : 13
    "Транспорт ответа" : 10
    "Команды" : 8
    "График" : 5
    "Роутинг" : 5
    "БД" : 2
```

- **280 тестов**, 0 падений;
- покрытие строк **83%**, порог **70%** проверяется в `mvn verify`;
- отчёт JaCoCo: `target/site/jacoco/index.html`;
- тесты не ходят в сеть и не требуют PostgreSQL — БД и Telegram замоканы.

| Уровень | Что проверяет |
|---|---|
| Юнит-тесты | комнаты, карты, очки, подсказка, рендер графика |
| Сценарные | `RoomService`, команды, роутинг |
| Интеграционный | полный сценарий комнаты на реальном движке |
| Стык A+B | `CommandHandler` + `BotReply` + карты + график |

---

## 🧩 Инженерные решения

| Решение | Зачем |
|---|---|
| `BotReply` вместо строки | один способ ответить текстом, фото или графиком |
| `RoomContext` / `RoomGame` / `RoomUpdate` | движок не зависит от Telegram и БД |
| `OutgoingMessage` | сервис возвращает сообщения, а не отправляет их сам |
| Две карты в `RoomManager` | код комнаты и код игрока — разные вопросы |
| `Set recordedResults` | защита от двойной записи статистики |
| `CardSource` + `FallbackCardSource` | игра работает и без интернета |
| `HintEngine` отдельно от игры | подсказка читает состояние и ничего не меняет |
| `StatsChartRenderer` отдельно от БД | рендер тестируется без базы |

---

## 🎁 Дополнительные баллы

### Git и CI (+2)

История ведётся в GitHub: содержательные коммиты от обоих участников, `.gitignore`
без артефактов сборки и настроек IDE, секретов в репозитории нет. Сборка и тесты
запускаются автоматически в GitHub Actions на push и pull request.

### Unit-тесты и покрытие (+2)

JUnit 5 и Mockito, 280 тестов. Покрытие измеряется JaCoCo при сборке, порог 70%
проверяется на `mvn verify`, отчёт формируется вместе с прогоном тестов.

### Бот для Telegram (+2)

Бот оформлен как Telegram-бот: `GameBot` на `TelegramLongPollingBot`, точка входа
`Main`, полный набор команд и игровых сценариев. Работа демонстрируется через
интерфейс Telegram.

### Особые возможности платформы (+2)

Используются inline-кнопки: выбор игры, ходы блэкджека, подсказка, завершение партии,
лобби комнаты. Карты показываются изображениями: бот отправляет фото карт, при
нескольких картах — альбомом. Статистика присылается графиком.

### Техническая сложность (+2)

Диалоги построены на конечном автомате: `BotState`, `SessionManager.transition`,
явные переходы вместо цепочек `if-else`. Состояние диалога сохраняется между
перезапусками приложения. `/help` и подсказки учитывают текущее состояние диалога.
Логика разделена по слоям: `CommandHandler`, `RoomService`, `GameService`,
`SessionManager`, `Database`.

### Деплой (+1)

Бот разворачивается на облачном хостинге с облачным PostgreSQL. Сборка и доставка
автоматизированы: новая версия попадает на прод по push. Инструкция по развёртыванию
приведена в README.

### Внешний API (+1)

Deck of Cards API используется как источник изображений карт в блэкджеке. Зачем:
показать игроку настоящую карту, а не текстовое обозначение. При недоступности API
карты показываются текстом, игра продолжается.

---

## 🗺 Задачи

| № | Задача | Результат |
|---|---|---|
| 1 | Каркас чат-бота | команды, роутинг, меню |
| 2 | Сессии и FSM | состояния, таймаут, `/cancel` |
| 3 | Карточная механика | Blackjack, Ride the Bus, кнопки |
| 4 | База данных | PostgreSQL, `/stats`, `/top` |
| 5 | Доп. взаимодействия | меню игр, вторая игра, мультиплеер |
| 6 | Карты и подсказки | картинки карт, график, `/hint` |

---

## ⚠️ Ограничения

- сессии и комнаты хранятся в памяти и не переживают перезапуск;
- реестры комнат и сессий не потокобезопасны;
- без PostgreSQL бот не стартует;
- исход одиночной партии определяется по тексту ответа игры;
- мультиплеер реализован только для Blackjack;
- нет реванша в комнате и таймера хода;
- интеграционных тестов с реальной БД нет;
- при недоступном API карты показываются текстом.

---

## 📚 Документация

| Файл | Что внутри |
|---|---|
| [MULTIPLAYER_EXPLAINED.md](other/MULTIPLAYER_EXPLAINED.md) | как устроен мультиплеер: слои, вызовы, сценарии |
| [MULTIPLAYER_CONTRACT.md](other/MULTIPLAYER_CONTRACT.md) | контракты комнат и разделение A/B |
| [MULTIPLAYER_TESTS.md](other/MULTIPLAYER_TESTS.md) | разбор тестов мультиплеера |
| [TASK6_CONTRACT.md](other/TASK6_CONTRACT.md) | контракты задачи 6 для напарника |
| [TASK6_TESTS.md](other/TASK6_TESTS.md) | разбор тестов задачи 6 |
| [DECOMPOSITION.md](DECOMPOSITION.md) | декомпозиция, оценки, статусы |

---

## 👥 Команда

Студенты Кб-202:

- Юрочкин Егор
- Медведев Данил

**Стек:** Java 17, Maven, Telegram Bots 6.9.7.1, PostgreSQL 42.7.3,
JUnit 5.10.2, Mockito 5.11.0, JaCoCo 0.8.12.
