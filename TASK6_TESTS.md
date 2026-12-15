# Тесты задачи 6: карты картинками, график и подсказки

Разбор всех тестов задачи 6: что проверяем, зачем, каким способом.

В задаче 6 добавлено **64 новых теста**; всего в проекте **280**.

---

## 1. Карта тестов

| Файл | Тестов | Уровень |
|---|---:|---|
| `hints/HintEngineTest` | 10 | правила подсказки |
| `games/ScoreCalculatorTest` | 7 | подсчёт очков |
| `cards/CardImagesTest` | 6 | URL картинки карты |
| `bot/BotAttachmentTest` | 5 | вложение |
| `bot/BotReplyTest` | 5 | ответ с вложениями |
| `bot/StatsChartRendererTest` | 5 | рендер PNG |
| `hints/OddsCalculatorTest` | 4 | вероятность перебора |
| `commands/HintCommandTest` | 4 | команда `/hint` |
| `commands/StatsCommandTest` | 4 | `/stats` с графиком |
| `cards/FallbackCardSourceTest` | 4 | откат внешней колоды |
| `cards/HttpDeckOfCardsClientTest` | 3 | разбор ответа API |
| `bot/DatabaseTest` | +2 | сырые цифры для графика |
| `bot/CommandHandlerTest` | +5 | роутинг, картинки, кнопка, график |
| `bot/KeyboardsTest` | обновлён | кнопка «Подсказка» |

---

## 2. Принципы

1. **Сеть не трогаем.** HTTP-клиент заменён фейком, который либо отдаёт карту, либо бросает
   исключение. Поэтому тесты не зависят от интернета и не падают без него.
2. **Детерминизм.** Руки задаются вручную, колода для расчёта шансов строится из
   стандартной колоды за вычетом известных карт.
3. **Без Telegram.** `BotReply` и вложения — обычные записи; `GameBot` в тестах
   подменяется моком, поэтому проверяем содержимое ответа, а не сеть.
4. **Каждый слой отдельно.** Подсказка тестируется без бота, рендер графика — без БД,
   команда — без Telegram.

---

## 3. `HintEngineTest` — 10 тестов

Проверяем правило выбора хода для «жёстких» рук: без удвоения и сплита.

| Тест | Что проверяет | Зачем |
|---|---|---|
| `standsOnTwenty` | 20 → хватит | базовое правило |
| `hitsOnFive` | 5 → взять, перебор 0% | мало очков — берём |
| `standsOnTwentyOne` | 21 → хватит | перебор невозможен |
| `standsOnTwelveAgainstFour` | 12 против 4 → хватит, перебор < 50%, причина про слабую карту | главный спорный случай: процент перебора не единственный критерий |
| `hitsOnTwelveAgainstTwo` | 12 против 2 → взять | исправленная ошибка старого правила |
| `standsOnSixteenAgainstFive` | 16 против 5 → хватит | дилер слабый |
| `hitsOnSixteenAgainstTen` | 16 против 10 → взять | у дилера сильная карта |
| `standsOnTwelveAgainstWeakDealer` | 12 против 6 → хватит | слабая карта дилера |
| `hitsOnTwelveAgainstStrongDealer` | 12 против 10 → взять | сильная карта дилера |
| `percentIsInRange` | процент всегда 0..100 | защита от деления на ноль и выхода за диапазон |

Почему так: в блэкджеке решение зависит не только от шанса перебора, но и от
открытой карты дилера. 12 против 4 — стой, хотя перебор при доборе всего ~33%:
дилер с 4 часто перебирает.

---

## 4. `OddsCalculatorTest` — 4 теста

Проверяем расчёт вероятности перебора при доборе одной карты по оставшейся колоде.

| Тест | Что проверяет | Зачем |
|---|---|---|
| `noBustOnFive` | с 5 очками перебор невозможен | граница «всегда можно брать» |
| `highBustOnTwenty` | с 20 очками перебор > 90% | верхняя граница |
| `mediumBustOnSixteen` | с 16 очками примерно 40–70% | разумный диапазон |
| `chanceIsAlwaysInRange` | результат всегда 0..100 | корректность округления |

Почему так: из полной колоды вычитаются известные карты (рука + открытая карта дилера),
затем перебираются все оставшиеся карты и считается, какие дают перебор.

---

## 5. `ScoreCalculatorTest` — 7 тестов

Общий подсчёт очков для игры и подсказки.

| Тест | Что проверяет |
|---|---|
| `emptyHandIsZero` | пустая рука и `null` → 0 |
| `sumsPlainCards` | 10 + 7 = 17 |
| `aceCountsElevenWithoutBust` | A + 10 = 21, A + 6 = 17 |
| `aceDropsToOneOnBust` | A + 10 + 10 = 21, а не 31 |
| `twoAces` | два туза = 12 |
| `threeAces` | три туза = 13 |
| `bustStaysAboveTwentyOne` | 10+10+5 = 25, 10+10+3 = 23 |

Почему так: если сломается подсчёт тузов, сломаются и игра, и подсказка. Тесты
фиксируют оба поведения: туз 11 и понижение до 1 при переборе.

---

## 6. `HintCommandTest` — 4 теста

| Тест | Что проверяет | Зачем |
|---|---|---|
| `nameIsHint` | имя команды `/hint` | регистрация в реестре |
| `noHintWithoutGame` | вне партии — «нечего подсказывать» | нет падения без сессии |
| `hintUsesHandAndDealerCard` | с рукой 20 и дилером 5 — совет, причина и процент | связка команды с движком |
| `noHintForOtherGame` | для Ride the Bus подсказки нет | не подсовываем блэкджековую логику другой игре |

---

## 7. `BotAttachmentTest` — 5 тестов

| Тест | Что проверяет |
|---|---|
| `imageUrlCreatesUrlAttachment` | `imageUrl` даёт тип `URL`, байтов нет |
| `imageBytesCreatesBytesAttachment` | `imageBytes` даёт тип `BYTES` и подпись |
| `urlAttachmentRequiresUrl` | URL без ссылки запрещён |
| `bytesAttachmentRequiresData` | BYTES без данных запрещены |
| `kindIsRequired` | тип обязателен |

Зачем: вложение не должно создаваться «пустым», иначе Telegram вернёт ошибку в рантайме.

---

## 8. `BotReplyTest` — 5 тестов

| Тест | Что проверяет |
|---|---|
| `textHasNoAttachments` | `text(...)` — без вложений и клавиатуры |
| `nullAttachmentsBecomeEmpty` | `null` превращается в пустой список |
| `keepsAttachmentOrder` | порядок вложений сохраняется |
| `attachmentsAreImmutable` | снаружи список не изменить |
| `withKeyboardKeepsAttachments` | `withKeyboard` не теряет вложения |

Зачем: `BotReply` — новый контракт ответа, на нём держатся картинки, график и клавиатуры.

---

## 9. `CardImagesTest` — 6 тестов

| Тест | Что проверяет | Зачем |
|---|---|---|
| `buildsUrlFromCard` | URL по карте | основной сценарий |
| `tenIsEncodedAsZero` | десятка кодируется как `0` | особенность Deck of Cards API |
| `acceptsSuitWithoutVariationSelector` | масть без `\uFE0F` | в `Deck` символы с вариационным селектором |
| `returnsNullForUnknownCombination` | неизвестная карта → `null` | чтобы не отправить битую ссылку |
| `everyDeckCardHasImage` | у каждой из 52 карт есть URL | защита от пропущенного ранга или масти |
| `backUrlIsKnown` | ссылка на рубашку | задел на будущее |

Почему так: ошибка в одной масти или ранге ломает картинки во всех играх. Тест
`everyDeckCardHasImage` проходит по всей колоде и ловит это сразу.

---

## 10. `FallbackCardSourceTest` — 4 теста

| Тест | Что проверяет |
|---|---|
| `usesRemoteWhileItWorks` | пока внешний источник работает — берём карту оттуда |
| `switchesToLocalWhenRemoteFails` | при ошибке переключаемся на локальную колоду |
| `triesRemoteAgainAfterReset` | после `reset` снова пробуем внешний |
| `localSourceKeepsDealingWhenDeckRunsOut` | локальная колода не заканчивается (200 карт) |

Почему так: главное требование — игра не должна падать без интернета. Тест
`switchesToLocalWhenRemoteFails` это фиксирует.

---

## 11. `HttpDeckOfCardsClientTest` — 3 теста

| Тест | Что проверяет |
|---|---|
| `parsesCardFromApiResponse` | JSON ответа → карта `10♥` с 10 очками |
| `mapsFaceCardsAndAces` | `ACE/SPADES` → `A♠` 11, `JACK/DIAMONDS` → `J♦` 10, `QUEEN/CLUBS` → `Q`, `KING/HEARTS` → `K` |
| `failsOnBrokenResponse` | пустой JSON, `null`, неизвестная масть, неизвестный ранг → исключение |

Почему так: разбор стороннего API — самое хрупкое место. Все неожиданные ответы
должны приводить к исключению, которое поймает `FallbackCardSource`.

---

## 12. `StatsChartRendererTest` — 5 тестов

| Тест | Что проверяет |
|---|---|
| `rendersPngForStats` | PNG-сигнатура, размеры `WIDTH x HEIGHT`, картинка читается `ImageIO` |
| `rendersPlaceholderForEmptyStats` | пустая карта и `null` → валидный PNG |
| `handlesZeroLines` | нулевые значения → не падает |
| `handlesManyGames` | 12 игр с длинными названиями → не падает |
| `negativeValuesDoNotCrash` | отрицательные значения → не падает |

Почему так: сгенерированную картинку нельзя проверить «на глаз» в юнит-тесте, зато
можно проверить формат, размеры и устойчивость к граничным данным.

---

## 13. `StatsCommandTest` — 4 теста

| Тест | Что проверяет | Зачем |
|---|---|---|
| `nameIsStats` | имя `/stats` | реестр команд |
| `noChartWithoutStats` | без данных график не строится | не слать пустую картинку |
| `chartIsAttached` | с данными приходит один `BYTES`-вложение | график реально приложен |
| `executeReturnsText` | `execute` возвращает текст | старый контракт команд не сломан |

---

## 14. `DatabaseTest` — +2 теста

| Тест | Что проверяет |
|---|---|
| `getStatsReturnsRawNumbers` | `getStats` отдаёт `StatLine` по игре |
| `getStatsReturnsEmptyMapOnError` | ошибка SQL → пустая карта, не исключение |

Зачем: графику нужны сырые цифры, а не готовый текст. Ошибка БД не должна ронять `/stats`.

---

## 15. `CommandHandlerTest` — +5 тестов

| Тест | Что проверяет |
|---|---|
| `hintOutsideGame` | `/hint` вне партии говорит, что подсказывать нечего |
| `hintDuringBlackjack` | `/hint` в партии возвращает совет и процент |
| `blackjackStartSendsCardsSeparately` | карты игрока и дилера уходят разными сообщениями, с подписями; в тексте есть подсказка про `/hint` |
| `hintButtonWorks` | callback `hint` возвращает совет и отвечает на callback |
| `statsSendsChart` | `/stats` уходит через `BotReply` с вложением |

Почему так: это проверка стыка всех слоёв — команда, клавиатура, обработчик, `BotReply`.

---

## 16. `KeyboardsTest` — обновлён

`blackjackMoveHasTakeAndStopButtons` теперь дополнительно проверяет кнопку
«💡 Подсказка» с callback `hint`.

Зачем: callback-строка — контракт между клавиатурой и `CommandHandler`. Опечатка
ломает кнопку молча.

---

## 17. Что не покрыто

| Что | Почему |
|---|---|
| Реальный HTTP к Deck of Cards API | в тестах сеть запрещена, ответ разбирается отдельно |
| Реальная отправка фото и альбома в Telegram | требует токена и живого бота, проверяется вручную |
| Как выглядит график | проверяются формат, размеры и отсутствие падений |
| Ручной E2E | отдельный шаг приёмки |

---

## 18. Запуск

Только задача 6:

```powershell
mvn "-Dtest=HintEngineTest,OddsCalculatorTest,HintCommandTest,StatsCommandTest,BotAttachmentTest,BotReplyTest,CardImagesTest,FallbackCardSourceTest,HttpDeckOfCardsClientTest,StatsChartRendererTest,ScoreCalculatorTest" test
```

Всё вместе с покрытием:

```powershell
mvn verify
```

Ожидаемо:

```text
Tests run: 280, Failures: 0, Errors: 0
All coverage checks have been met
```

---

## 19. Как читать падения

| Упал файл | Где искать |
|---|---|
| `HintEngineTest` | правило выбора хода |
| `OddsCalculatorTest` | расчёт вероятности перебора |
| `ScoreCalculatorTest` | подсчёт очков и тузы |
| `HintCommandTest` | текст и условия `/hint` |
| `StatsCommandTest` | сборка ответа `/stats` с графиком |
| `CardImagesTest` | формат URL картинки |
| `FallbackCardSourceTest` | откат на локальную колоду |
| `HttpDeckOfCardsClientTest` | разбор JSON API |
| `StatsChartRendererTest` | рендер PNG |
| `DatabaseTest` | выборка статистики из БД |
| `CommandHandlerTest` | роутинг, картинки, кнопка, график |
| `KeyboardsTest` | callback-коды кнопок |

---

## 20. Короткая шпаргалка

- **Правила** — `HintEngineTest`, `OddsCalculatorTest`, `ScoreCalculatorTest`.
- **Сеть** — `HttpDeckOfCardsClientTest`, `CardImagesTest`, `FallbackCardSourceTest`.
- **Транспорт** — `BotAttachmentTest`, `BotReplyTest`.
- **График** — `StatsChartRendererTest`.
- **Команды и стык** — `HintCommandTest`, `StatsCommandTest`, `CommandHandlerTest`.
