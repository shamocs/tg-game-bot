# 🧪 Тесты задачи 5.8 (мультиплеер): что, почему и как проверяем

Разбор всех тестов мультиплеера: что именно проверяется, зачем, каким способом и какую ошибку ловит каждый тест.

---

## 1. Сколько тестов и где

| Файл | Тестов | Уровень |
|---|---:|---|
| `rooms/RoomCodeGeneratorTest` | 6 | юнит |
| `rooms/RoomPlayerTest` | 7 | юнит |
| `rooms/RoomTest` | 14 | юнит |
| `rooms/RoomManagerTest` | 27 | юнит + интеграция в памяти |
| `botservices/RoomServiceTest` | 17 | сценарии с фейковым движком |
| `rooms/games/MultiplayerBlackJackTest` (B) | 5 | правила игры |
| `rooms/games/MultiplayerBlackJackResultTextTest` | 5 | текст итогов |
| `bot/CommandHandlerTest` (часть про комнаты) | 12 | роутинг + E2E |
| `bot/KeyboardsTest` (клавиатура лобби) | 1 | UI |
| **Итого по задаче** | **94** | |

Плюс `CommandRegistryTest` обновлён: проверяет, что все 11 команд зарегистрированы.

---

## 2. Принципы, по которым написаны тесты

### 2.1. Каждый уровень тестируется через свой публичный API

- `RoomTest` не лезет в `RoomManager`.
- `RoomManagerTest` не лезет в Telegram.
- `RoomServiceTest` не зависит от настоящего движка B.
- Тесты движка не зависят от `RoomManager`.

Это позволяет A и B работать параллельно: падение тестов одного трека не означает, что сломан другой.

### 2.2. Детерминизм

Всё, что связано с картами, фиксируется вручную:

```java
setHand(state, P1, 10, 10);   // ровно 20
setDealer(state, 10, 8);      // ровно 18
state.deck = deckAlways(5);   // следующая карта всегда 5
```

Иначе тест зависел бы от тасовки и падал бы через раз.

### 2.3. Тестируем поведение, а не реализацию

Проверяем «что видит игрок» и «что случилось с реестром», а не внутренние поля. Исключение — тесты, где нужно сдвинуть время (TTL): там используется рефлексия осознанно.

### 2.4. Один тест — одна причина падения

Если тест упал, по имени сразу понятно, что сломалось: `joinFullRoomReturnsFull`, `leaveHostTransfersHostToFirstActive`.

---

## 3. `RoomCodeGeneratorTest` — 6 тестов

Что тестируем: генератор кодов комнат.

| Тест | Проверяет | Какую ошибку ловит |
|---|---|---|
| `codeHasFixedLength` | 200 кодов, длина всегда 5 | сломанный `LENGTH`, обрезание |
| `codeUsesOnlyAllowedAlphabet` | все символы из `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` | случайный символ из другого алфавита |
| `codeHasNoAmbiguousCharacters` | нет `O`, `0`, `I`, `1` | код, который невозможно продиктовать |
| `skipsTakenCode` | занятый код не возвращается | бесконечный цикл/возврат дубля |
| `skipsManyTakenCodes` | работает при 500 занятых | деградация при росте реестра |
| `producesDifferentCodes` | 100 вызовов → 100 уникальных | слабый генератор |

Почему цикл на 200/500: генератор случайный. Один вызов ничего не доказывает, серия ловит редкие случаи.

Что даёт: код можно безопасно показывать пользователю и использовать как ключ реестра.

---

## 4. `RoomPlayerTest` — 7 тестов

Что тестируем: нормализацию имени и флаг активности.

| Тест | Проверяет | Какую ошибку ловит |
|---|---|---|
| `keepsNameAndTrimsSpaces` | `"  Егор  "` → `"Егор"` | имя с пробелами ломает лобби |
| `replacesNullName` | `null` → `"Игрок"` | `NullPointerException` |
| `replacesEmptyName` | `""` → `"Игрок"` | пустая строка в списке игроков |
| `replacesBlankName` | `"     "` → `"Игрок"` | имя из пробелов |
| `keepsChatIdAndJoinedAt` | поля не теряются | перепутанные аргументы конструктора |
| `isActiveByDefault` | новый игрок активен | игрок не попадает в лобби |
| `canBeMarkedInactiveAndBack` | `setActive` в обе стороны | залипший флаг выхода |

Почему `null`: Telegram может не прислать имя. Это реальный кейс, а не гипотетический.

Что даёт: лобби никогда не показывает пустые имена и не падает.

---

## 5. `RoomTest` — 14 тестов

Что тестируем: состояние одной комнаты.

| Тест | Проверяет | Какую ошибку ловит |
|---|---|---|
| `constructorInitializesLobbyWithHost` | хост добавлен, фаза `LOBBY` | комната без хоста |
| `playersReturnsViewsInJoinOrder` | порядок входа сохраняется | перепутанный порядок ходов |
| `playersReturnsImmutableCopy` | список нельзя изменить снаружи | B портит внутреннее состояние |
| `markLeftKeepsPlayerButDeactivates` | вышедший остаётся, `active=false` | игрок исчезает из истории партии |
| `markLeftIgnoresUnknownPlayer` | нет NPE на неизвестном `chatId` | падение при гонке выходов |
| `removePlayerReportsEmptiness` | возвращает `true`, когда пусто | комната-зомби |
| `activeCountIgnoresLeftPlayers` | считает только активных | `/begin` с одним живым игроком |
| `isFullAtFourPlayers` | 4 — предел | пятый игрок в комнате |
| `logActionAppendsEntries` | журнал в порядке добавления | перепутанная история |
| `logActionKeepsLastFiftyEntries` | 60 записей → остаются 50 | утечка памяти на лог |
| `storesGameState` | состояние движка сохраняется | движок теряет партию |
| `touchUpdatesLastActivity` | время активности сдвигается | комната истекает во время игры |
| `hostCanBeTransferred` | смена хоста | никто не может начать игру |
| `phaseCanBeChanged` | переходы фаз | застрявшая фаза |

Почему `playersReturnsImmutableCopy` важен: B получает `List<PlayerView>` и теоретически может вызвать `clear()`. Если бы отдавали внутренний список, движок мог бы случайно удалить игроков из комнаты.

Что даёт: комната ведёт себя предсказуемо независимо от того, что делает движок.

---

## 6. `RoomManagerTest` — 27 тестов

Самый важный файл: здесь ловятся почти все крайние случаи.

### 6.1. Создание и поиск (10)

| Тест | Проверяет |
|---|---|
| `createReturnsRoomWithHost` | комната создана, хост внутри, `LOBBY` |
| `createdRoomIsFoundByCode` | поиск по коду |
| `generatedCodeHasExpectedFormat` | длина 5, верхний регистр |
| `twoRoomsGetDifferentCodes` | две комнаты — разные коды |
| `findByCodeIsCaseInsensitiveAndTrims` | `"  abc12  "` находит `ABC12` |
| `findByCodeReturnsNullForUnknown` | неизвестный код → `null` |
| `findByCodeHandlesNull` | `null` не роняет |
| `createdRoomIsFoundByPlayer` | поиск по игроку |
| `findByPlayerReturnsNullForUnknown` | чужой игрок → `null` |
| `expiredRoomIsNotFoundAndDropped` | истёкшая комната не находится и удаляется |

### 6.2. Вход (9)

| Тест | Проверяет |
|---|---|
| `joinAddsPlayerAndBindsIt` | игрок в комнате **и** в реестре |
| `joinAcceptsCodeInAnyCase` | регистр и пробелы |
| `joinUnknownCodeReturnsNotFound` | `NOT_FOUND` |
| `joinBlankCodeReturnsNotFound` | пустой/`null` код |
| `joinFullRoomReturnsFull` | пятый получает `FULL` |
| `joinSameRoomTwiceReturnsAlreadyInRoom` | повторный вход игнорируется |
| `joinWhileInAnotherRoomIsRejected` | одна комната на игрока |
| `joinAfterGameStartedIsRejected` | нельзя ворваться в партию |
| `joinExpiredRoomReturnsNotFound` | истёкшая чужая комната вычищается |

### 6.3. Выход (6)

| Тест | Проверяет |
|---|---|
| `leaveInLobbyRemovesPlayer` | в лобби игрок удаляется |
| `leaveHostTransfersHostToFirstActive` | хост переходит первому |
| `leaveLastPlayerDropsRoom` | пустая комната удаляется |
| `leaveDuringGameMarksPlayerInactive` | в партии только `active=false` |
| `leaveAllDuringGameDropsRoom` | вышли все — комнаты нет |
| `leaveUnknownPlayerDoesNothing` | выход «не в комнате» безопасен |

### 6.4. TTL и утилиты (2)

| Тест | Проверяет |
|---|---|
| `cleanupExpiredRemovesOnlyExpiredRooms` | удаляет только истёкшие |
| `normalizeCodeUppercasesAndTrims` | нормализация кода |

Как тестируется TTL без ожидания часа:

```java
Field field = Room.class.getDeclaredField("lastActivity");
field.setAccessible(true);
field.set(room, Instant.now().minus(Duration.ofHours(2)));
```

Рефлексия здесь оправдана: иначе тест шёл бы час. Альтернатива — внедрять `Clock`, но это усложнило бы продакшн-код ради теста.

Что даёт: регистр не теряет комнаты и игроков, а все правила входа/выхода проверены.

---

## 7. `RoomServiceTest` — 17 тестов

Что тестируем: сценарии бота поверх комнат. Движок подменён на `FakeRoomGame`, чтобы не зависеть от B.

### 7.1. Создание (3)

| Тест | Проверяет |
|---|---|
| `createStartsRoom` | комната, сессия `IN_ROOM`, код в сессии |
| `createRejectsUnknownGame` | неизвестная игра не создаёт комнату |
| `createTwiceIsRejected` | «ты уже в комнате» |

### 7.2. Вход (3)

| Тест | Проверяет |
|---|---|
| `joinAddsPlayerAndNotifiesOthers` | игрок вошёл, хост получил уведомление |
| `joinUnknownCode` | понятный текст |
| `joinFullRoom` | отказ при 4/4 |

### 7.3. Старт (3)

| Тест | Проверяет |
|---|---|
| `beginByNonHost` | только хост |
| `beginWithOnePlayer` | минимум 2 |
| `beginStartsGame` | `broadcast` уходит всем |

### 7.4. Ходы (2)

| Тест | Проверяет |
|---|---|
| `moveInLobbyIsRejected` | до старта ходов нет |
| `moveDeliversMessages` | общий текст всем + личный адресату |

### 7.5. Статистика (3)

| Тест | Проверяет |
|---|---|
| `resultsAreRecordedOnce` | `WIN`/`LOSS` попали в БД |
| `repeatedResultsAreNotDuplicated` | повтор не пишет второй раз |
| `drawIsMapped` | `DRAW` → `GameResult.DRAW` |

Почему отдельно проверяем маппинг: `PlayerResult` и `Database.GameResult` — разные типы. Ошибка в `switch` тихо испортила бы статистику.

### 7.6. Выход (3)

| Тест | Проверяет |
|---|---|
| `leaveLobbyNotifiesOthers` | игрок удалён, остальные уведомлены |
| `leaveDuringGameCountsLoss` | поражение записано |
| `leaveWithoutRoom` | «ты не в комнате» |

Почему `FakeRoomGame`: настоящий движок случайный. Фейк возвращает заранее заданный `RoomUpdate`, поэтому тест проверяет **сервис**, а не покер.

Что даёт: все сценарии бота проверены без Telegram, БД и настоящей игры.

---

## 8. `MultiplayerBlackJackTest` (B) — 5 тестов

| Тест | Проверяет |
|---|---|
| `startDealsCardsAndSetsFirstTurn` | раздача, первый ход, неактивные не участвуют |
| `wrongTurnAndInvalidInputDoNotAdvanceTurn` | чужой ход и мусор не меняют очередь |
| `standAndHitUntilBustThenDealerPlays` | перебор, дилер, итоги |
| `playerLeaveMarksLossAndFinishesWhenAllLeave` | выход = поражение, последний завершает |
| `personalMessagesDoNotLeakOtherPlayersCards` | чужие карты не утекают |

Что даёт: правила игры работают независимо от инфраструктуры. Это зона B.

---

## 9. `MultiplayerBlackJackResultTextTest` — 5 тестов

| Тест | Проверяет | Какую ошибку ловит |
|---|---|---|
| `broadcastAnnouncesWinnerAndLoser` | «🏆 Итоги», очки и результат | «партия завершена» без победителя |
| `personalMessagesAnnounceOwnResult` | «🎉 Вы выиграли» / «😞 Вы проиграли» | игрок не понимает исход |
| `drawIsAnnounced` | «ничья» в общем и личном | ничья выглядит как поражение |
| `bustIsShownAsLoss` | «перебор — поражение» | перебор без пояснения |
| `noResultsBeforeFinish` | в старте нет «Итоги» | преждевременный итог |

Почему фиксируем руки: иначе результат зависит от тасовки.

Что даёт: игрок всегда видит, кто выиграл и почему.

---

## 10. `CommandHandlerTest` (комнаты) — 12 тестов

Проверяем роутинг и стык всех слоёв.

| Тест | Проверяет | Какую ошибку ловит |
|---|---|---|
| `createRoomCommand` | `/create` → `IN_ROOM`, есть код | команда не доходит до сервиса |
| `joinRoomCommand` | `/join` + уведомление хосту | второй игрок не входит |
| `joinUnknownRoomCommand` | неверный код | падение на `null` |
| `beginByNonHostIsRejected` | не-хост не стартует | любой запускает игру |
| `beginAloneIsRejected` | один игрок | партия на одного |
| `roomInfoCommand` | `/room` показывает код | команда недоступна |
| `otherCommandsUnavailableInRoom` | `/help` в комнате | обычные команды ломают партию |
| `leaveRoomCommand` | `/leave` сбрасывает сессию | игрок застревает в `IN_ROOM` |
| `roomPlayerIsNotRoutedToSoloGame` | `/play` в комнате не запускает одиночную | два состояния одновременно |
| `fullRoomGameFlowWithRealEngine` | create→join→begin→ходы→итоги→БД | стык A и B сломан |
| `moveKeyboardOnlyForCurrentPlayer` | кнопки только ходящему | все жмут «взять» |
| `moveKeyboardPassesToNextPlayer` | кнопки переходят дальше | ход застревает |

### Почему `fullRoomGameFlowWithRealEngine` особенный

Все остальные тесты комнат используют фейки. Этот — единственный, где реально работают:

```text
CommandHandler → RoomService → RoomManager → Room
              → MultiplayerBlackJack → Database (mock)
```

Он ловит несовпадение контрактов между A и B: если B поменяет сигнатуру или смысл `RoomUpdate`, упадёт именно он.

### Почему проверяем клавиатуры через перехват

`sentTo` видит только текст. Клавиатура — третий аргумент, поэтому:

```java
verify(bot, atLeast(0)).sendText(eq(chatId), anyString(), captor.capture());
```

Ищем кнопку с `callbackData`, начинающимся на `move:`. Если проверять просто «markup не null», тест прошёл бы и на клавиатуре лобби.

---

## 11. `KeyboardsTest` — 1 новый тест

| Тест | Проверяет |
|---|---|
| `roomLobbyHasStartAndLeaveButtons` | кнопки «Начать игру» → `room:begin`, «Выйти» → `room:leave` |

Зачем: callback-строки — контракт между клавиатурой и `CommandHandler`. Опечатка в `room:begin` ломает кнопку молча.

---

## 12. Инструменты и почему именно они

| Инструмент | Где | Почему |
|---|---|---|
| Mockito `mock(Database)` | RoomServiceTest, CommandHandlerTest | не нужен реальный PostgreSQL |
| Mockito `mock(GameBot)` | CommandHandlerTest | перехват отправленных сообщений |
| `FakeRoomGame` | RoomServiceTest | изолирует сервис от правил игры |
| `TestRoomContext` | тесты движка | изолирует правила от реестра комнат |
| `ArgumentCaptor` | CommandHandlerTest | проверка текстов и клавиатур |
| Рефлексия | TTL, `sessions` | сдвиг времени и доступ к приватному полю |
| Реальный движок | `fullRoomGameFlowWithRealEngine` | проверка стыка A и B |

---

## 13. Что НЕ покрыто (осознанно)

| Что | Почему |
|---|---|
| Реальная отправка в Telegram | требует живого бота и токена |
| Реальный PostgreSQL | интеграционные тесты вынесены в отдельную задачу |
| Внешний вид клавиатур | проверяются callback-коды, не расположение |
| Таймер хода | функции ещё нет |
| Реванш | функции ещё нет |
| Параллельные апдейты | `HashMap` пока не потокобезопасен |

---

## 14. Как запускать

Только нужное:

```powershell
mvn "-Dtest=RoomManagerTest" test
mvn "-Dtest=RoomServiceTest,CommandHandlerTest" test
```

Всё перед коммитом:

```powershell
mvn test
```

Ожидаемо: **216 тестов, 0 падений**.

---

## 15. Как читать падение

- `RoomCodeGeneratorTest` — сломан формат кода или уникальность.
- `RoomPlayerTest` — имя или флаг активности.
- `RoomTest` — состояние комнаты.
- `RoomManagerTest` — реестр, вход, выход, TTL.
- `RoomServiceTest` — сценарий бота, статистика.
- `MultiplayerBlackJackTest` — правила игры (зона B).
- `MultiplayerBlackJackResultTextTest` — текст итогов.
- `CommandHandlerTest` — роутинг, команды, клавиатуры, стык A+B.
- `KeyboardsTest` — callback-коды кнопок.

---

## 16. Короткая шпаргалка

- **Юнит-тесты** (`Room`, `RoomPlayer`, `Generator`) — проверяют один класс.
- **Тесты реестра** (`RoomManager`) — проверяют правила комнат.
- **Сценарные** (`RoomService`) — проверяют, что бот делает в каждой ситуации.
- **Тесты движка** (B) — проверяют правила Blackjack.
- **Интеграционный** (`fullRoomGameFlowWithRealEngine`) — проверяет, что всё соединено.

Формула покрытия: **формат → состояние → реестр → сценарий → правила → стык**.