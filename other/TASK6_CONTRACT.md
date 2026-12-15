# Задача 6: контракт и разделение работ A/B

Документ для напарника. Описывает, что делаем, где граница ответственности, какие
сигнатуры фиксируем до начала работы и как проверять друг друга.

Статус: **контракт замораживается** после согласования. Меняется только отдельным
коммитом в `main` по согласию обоих.

---

## 1. Что делает задача

Карты в блэкджеке показываются картинками из внешнего Deck of Cards API.
`/stats` присылает PNG-график побед, поражений и ничьих. `/hint` в партии
советует «взять» или «хватит» по текущей руке и открытой карте дилера.

Пользователь видит:

```text
П: /play → 1
Б: [фото 10♠] [фото 7♥] [фото 5♦]
   Блэкджек начался! Твои карты: 10♠ 7♥ (Очки: 17)
   Карта дилера: 5♦
   Напиши "взять" или "хватит".
```

```text
П: /hint
Б: У тебя 17, у дилера открыта 5. Совет: хватит.
   Перебор при доборе: около 69%.
```

```text
П: /stats
Б: [PNG-график: столбики побед / поражений / ничьих по играм]
   Всего: 12 игр | Побед: 7 | Поражений: 4 | Ничьих: 1
```

---

## 2. Границы: кто за что отвечает

| Зона | Владелец | Пакеты |
|---|---|---|
| Транспорт ответа, `/hint`, подключение картинок и графика | A | `bot`, `commands`, `hints` |
| Изображения карт, внешний API, рендер графика, подсчёт очков | B | `cards`, `stats`, `games` |

Пересечение ровно одно: `ScoreCalculator`. Подсказка A считает очки через него,
поэтому B делает `ScoreCalculator` первым.

---

## 3. Замороженные контракты

Только сигнатуры, без реализации. Всё, что ниже, не меняется без согласования.

### 3.1 `bot/BotAttachment.java` (A)

```java
package bot;

/** Вложение к сообщению: картинка по URL или байтами. */
public record BotAttachment(Kind kind, String url, byte[] bytes, String caption) {

    public enum Kind { URL, BYTES }

    public static BotAttachment imageUrl(String url) {
        return new BotAttachment(Kind.URL, url, null, null);
    }

    public static BotAttachment imageBytes(byte[] bytes, String caption) {
        return new BotAttachment(Kind.BYTES, null, bytes, caption);
    }
}
```

Правила:

- `URL` — Telegram сам скачивает картинку, `bytes == null`;
- `BYTES` — готовая картинка (график), `url == null`;
- `caption` может быть `null`; используется для одиночного фото.

### 3.2 `bot/BotReply.java` (A)

```java
package bot;

import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;

import java.util.List;

/** Ответ бота: текст, вложения, клавиатура. */
public record BotReply(
        String text,
        List<BotAttachment> attachments,
        InlineKeyboardMarkup keyboard
) {
    public BotReply {
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }

    public static BotReply text(String text) {
        return new BotReply(text, List.of(), null);
    }

    public static BotReply of(String text, List<BotAttachment> attachments) {
        return new BotReply(text, attachments, null);
    }

    public BotReply withKeyboard(InlineKeyboardMarkup keyboard) {
        return new BotReply(text, attachments, keyboard);
    }
}
```

Правила:

- `text` может быть `null`, если всё передано подписью к фото;
- `attachments` никогда не `null`;
- порядок вложений сохраняется;
- в одном ответе не больше 10 вложений (лимит Telegram).

### 3.3 `cards/CardImages.java` (B)

```java
package cards;

import games.Card;

/** Ссылки на изображения карт. */
public final class CardImages {

    /** URL картинки по карте или null, если картинки нет. */
    public static String url(Card card) { ... }

    /** URL по рангу и масти; null, если комбинация неизвестна. */
    public static String url(String rank, String suit) { ... }
}
```

Правила:

- возвращает `null`, а не бросает исключение;
- URL абсолютный, `https://...png`;
- не ходит в сеть, только строит строку;
- ранг и масть — как в `Card.getRank()` и `Card.getSuit()`.

### 3.4 `cards/CardSource.java` (B)

```java
package cards;

import games.Card;

/** Источник карт: локальный, внешний или с откатом. */
public interface CardSource {

    /** Название источника для логов и текстов: "локальная", "внешняя". */
    String name();

    /** Следующая карта. Не возвращает null. */
    Card draw();

    /** Перетасовать/сбросить колоду. */
    void reset();
}
```

Реализации:

- `LocalCardSource` — обёртка над `games.Deck`;
- `RemoteCardSource` — карта из Deck of Cards API;
- `FallbackCardSource` — сначала внешний, при исключении локальный.

Правила:

- `draw()` никогда не бросает исключение наружу: при сбое сети `FallbackCardSource`
  молча переключается на локальную колоду;
- признак «сейчас работает локальная» доступен через `name()`;
- в тестах сеть заменяется фейковым HTTP-клиентом.

### 3.5 `stats/StatsChartRenderer.java` (B)

```java
package stats;

import java.util.Map;

/** Рисует PNG-график статистики. Не знает про Telegram и БД. */
public final class StatsChartRenderer {

    /** stats: игра -> (победы, поражения, ничьи). */
    public byte[] render(Map<String, StatLine> stats) { ... }
}
```

```java
package stats;

/** Одна строка статистики для графика. */
public record StatLine(int wins, int losses, int draws) {}
```

Правила:

- возвращает PNG-байты;
- пустая карта -> график-заглушка с текстом «нет данных», не исключение;
- размер фиксированный, например 800x480;
- шрифты и цвета — на усмотрение B.

### 3.6 `games/ScoreCalculator.java` (B)

```java
package games;

import java.util.List;

/** Подсчёт очков руки в блэкджеке. Общий для игры и подсказки. */
public final class ScoreCalculator {

    /** Очки руки: туз 11, при переборе понижается до 1. */
    public static int score(List<Card> cards) { ... }
}
```

Правила:

- чистая функция, без состояния;
- пустой список -> 0;
- используется и `BlackJack`, и `HintEngine` (A).

---

## 4. Что делает A

| ID | Задача | Зависит от | Часы |
|---|---|---|---|
| 6.1 | `BotAttachment`, `BotReply` | контракт | 1.5 |
| 6.2 | `GameBot.send`: текст, фото, альбом `SendMediaGroup` | 6.1 | 2 |
| 6.3 | `HintEngine` + `OddsCalculator` | 6.12 | 2 |
| 6.4 | Команда `/hint` + регистрация | 6.3 | 1 |
| 6.5 | Подключение картинок в `CommandHandler` для блэкджека | 6.2, 6.9, 6.10 | 1.5 |
| 6.6 | `StatsCommand` через `BotReply` + график | 6.2, 6.11 | 1 |
| 6.7 | Тесты: ответ, подсказка, роутинг | 6.1–6.6 | 2 |
| 6.8 | README и декомпозиция | 6.7 | 1 |

Итого: ~12 часов.

### Детали по A

**6.1 `BotReply`.** Новый тип ответа рядом с `String`. Старые команды продолжают
возвращать `String` — их не переписываем.

**6.2 `GameBot.send`.** Перегрузки:

```java
void send(long chatId, BotReply reply)
void send(long chatId, String text, InlineKeyboardMarkup keyboard)  // уже есть
```

Логика: если вложений нет — обычный текст; если одно — фото с подписью; если
несколько — `SendMediaGroup`, текст отдельным сообщением.

**6.3 `HintEngine`.** Читает `BlackJackState` из сессии, ничего не меняет.

```java
public final class HintEngine {
    public Hint hint(List<Card> playerCards, Card dealerUpCard);
}
public record Hint(String advice, int bustChancePercent) {}
```

Совет: «взять» или «хватит». `bustChancePercent` — вероятность перебора при
доборе, считается по оставшимся картам (`OddsCalculator`).

**6.4 `/hint`.** Работает только в `WAITING_FOR_MOVE` для блэкджека. Вне партии:
«Сейчас нечего подсказывать. Начни партию: /play».

**6.5 Картинки.** В `CommandHandler` при ответе по блэкджеку собрать карты из
`BlackJackState` и превратить в `BotAttachment.imageUrl(CardImages.url(card))`.
Если URL `null` — карта остаётся только текстом.

**6.6 График.** `StatsCommand` берёт цифры из `Database`, строит `Map<String, StatLine>`,
вызывает `StatsChartRenderer.render`, отдаёт `BotAttachment.imageBytes(png, null)`.

---

## 5. Что делает B

| ID | Задача | Зависит от | Часы |
|---|---|---|---|
| 6.9 | `CardImages` | контракт | 1 |
| 6.10 | `CardSource`, `LocalCardSource`, `RemoteCardSource`, `FallbackCardSource`, `DeckOfCardsClient` | контракт | 3 |
| 6.11 | `StatsChartRenderer` + `StatLine` | контракт | 2 |
| 6.12 | `ScoreCalculator` + подключить в `BlackJack` | контракт | 1 |
| 6.13 | Тесты: URL, откат API, рендер PNG | 6.9–6.12 | 2.5 |

Итого: ~9.5 часов.

### Детали по B

**6.9 `CardImages`.** Формат URL Deck of Cards API:

```text
https://deckofcardsapi.com/static/img/{rank}{suit}.png
```

Коды: ранг `A,2..10,J,Q,K`; масть `S,H,D,C`. Масти в проекте — символы `♠ ♥ ♦ ♣`,
значит нужен маппинг. Неизвестная комбинация -> `null`.

**6.10 `CardSource`.**

- `DeckOfCardsClient` — интерфейс `Card drawRemote()`, реализация ходит по HTTP
  и разбирает JSON;
- `RemoteCardSource` использует клиент;
- `FallbackCardSource` при исключении переключается на `LocalCardSource`;
- `LocalCardSource` оборачивает `games.Deck`, при опустении создаёт новую.

**6.11 `StatsChartRenderer`.** `BufferedImage` + `Graphics2D`, затем `ImageIO.write`
в `ByteArrayOutputStream`. Без внешних библиотек.

**6.12 `ScoreCalculator`.** Перенести подсчёт из `BlackJack.calculateScore` без
изменения поведения. `BlackJack` начинает вызывать `ScoreCalculator.score`.

**6.13 Тесты.** Сеть не трогаем: `DeckOfCardsClient` подменяется фейком, который
либо отдаёт карту, либо бросает исключение.

---

## 6. Порядок работы

```text
День 1: контракт вдвоём (1ч) -> коммит в main
День 1-2: A: 6.1, 6.2        B: 6.9, 6.12
День 2-3: A: 6.3, 6.4        B: 6.10, 6.11
День 3:   A: 6.5, 6.6        B: 6.13
День 4:   A: 6.7, 6.8        B: ревью
День 4:   общий прогон в Telegram
```

---

## 7. Ветки и merge

- A: `feature/reply-hint`
- B: `feature/cards-chart`
- обе от контрактного коммита в `main`
- перед push — `mvn test`
- merge: сначала A, затем B

---

## 8. Владение файлами

| Путь | Владелец |
|---|---|
| `src/main/java/bot/BotReply.java`, `BotAttachment.java` | A |
| `src/main/java/bot/GameBot.java`, `CommandHandler.java` | A |
| `src/main/java/commands/HintCommand.java`, `StatsCommand.java`, `CommandRegistry.java` | A |
| `src/main/java/hints/**` | A |
| `src/test/java/bot/**`, `src/test/java/commands/**`, `src/test/java/hints/**` | A |
| `src/main/java/cards/**` | B |
| `src/main/java/stats/**` | B |
| `src/main/java/games/ScoreCalculator.java` | B |
| `src/test/java/cards/**`, `src/test/java/stats/**`, `src/test/java/games/ScoreCalculatorTest.java` | B |
| `BotReply`, `BotAttachment`, `CardImages`, `CardSource`, `StatsChartRenderer`, `ScoreCalculator` | A+B, только по согласованию |

---

## 9. Как проверяем друг друга

| Что | Кто проверяет | Как |
|---|---|---|
| `CardImages` отдаёт корректный URL | A | тест B + ручная проверка ссылки в браузере |
| `CardSource` не падает без сети | A | тест B + отключить сеть, запустить `/play` |
| `StatsChartRenderer` рисует PNG | A | открыть байты как файл |
| `ScoreCalculator` считает как раньше | A | сравнить со старым `BlackJack` на тех же руках |
| `BotReply` доставляет фото | B | запустить бота, увидеть картинку |
| `/hint` даёт осмысленный совет | B | сыграть несколько партий |

---

## 10. Определение готовности

- бот отправляет карты картинками, при сбое API — текстом;
- `/stats` присылает график и текст;
- `/hint` советует по текущей руке;
- `mvn test` зелёный;
- тесты не ходят в реальную сеть;
- README и декомпозиция обновлены.

---

## 11. Что НЕ входит

- картинки в мультиплеере и Ride the Bus;
- сохранение состояния между перезапусками;
- изменения правил игры;
- деплой.

---

## 12. Быстрый чек-лист для напарника

1. Прочитать этот файл целиком.
2. Согласиться с сигнатурами из раздела 3 или предложить правки.
3. Зафиксировать контракт коммитом в `main`.
4. Создать ветку `feature/cards-chart`.
5. Начать с `ScoreCalculator` (6.12) — он нужен A.
6. Дальше `CardImages` (6.9), `CardSource` (6.10), график (6.11), тесты (6.13).
