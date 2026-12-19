# Minecraft Wealth

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-green.svg)](https://www.minecraft.net/)
[![Loaders](https://img.shields.io/badge/Loaders-Fabric%20%7C%20NeoForge-blue.svg)](#)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Minecraft Wealth** calculates each player's net worth across their inventory, armor, offhand, ender chest (recursively inside shulker boxes up to depth 8), and a persistent bank balance. Prices are fully customizable via JSON without recompiling (`config/minecraftwealth/prices.json`, live reload with `/wealth reload`).

- **Fabric & NeoForge (full parity):** Crisp `2×` HiDPI `Graphics2D` history/rank & donut composition charts (no external charting library), top valuable items with 3D icons & tooltips, clickable leaderboard GUI (`/forbes`), player comparison (`/wealth compare`), default-on toggleable HUD, item price tooltips, 7 milestone advancements (`$1M`–`$1T`), configurable commands (`commands.json`), all **1,332** Minecraft 1.21.1 items priced by default, optional Discord webhook, optional built-in web dashboard, and a public API. Mod Menu / Cloth Config integration is included on Fabric.
- **Per-world storage:** `economy.json`, `leaderboard.json`, and `history.json` are stored under `<world>/minecraftwealth/` so singleplayer worlds stay isolated; configs (`prices.json`, `prices.d/*.json`, `commands.json`, `discord.json`, `web.json`) live in `config/minecraftwealth/`.
- **Open for modding & forks:** See [MODDING.md](MODDING.md) for drop-in addon price files (`prices.d/*.json`), dynamic item value resolvers, extra wealth sources, and fork guide.

---

## Описание (RU)

Мод, который подсчитывает состояние игрока на основе стоимости игровых
ресурсов: инвентарь, экипировка, оффхенд, эндер-сундук (включая предметы
**внутри шалкеров**, рекурсивно) и банковский баланс. Цены настраиваются
через JSON без перекомпиляции. Есть графики (XChart), GUI-таблица лидеров,
HUD, тултип цены, достижения за состояние и публичный API для других модов.

Поддерживает **Fabric** (полностью, включая весь клиентский GUI) и
**NeoForge** (первый черновик, серверная часть — команды/экономика/лидерборд/
достижения/Discord/веб-дэшборд, без GUI-графиков; статус и риски описаны в
секции [Совместимость с NeoForge](#совместимость-с-neoforge--текущий-статус)).

## Структура репозитория

```
minecraft-wealth/
├── common/     # чистая Java, без единого импорта Minecraft -- economy/storage/
│               # discord/web логика, шарится между fabric и neoforge как есть
├── fabric/     # Fabric-загрузчик (Yarn-маппинги), полный функционал вкл. GUI
├── neoforge/   # NeoForge-загрузчик (Mojang-маппинги), первый черновик, без GUI
├── gradle/, gradlew, settings.gradle, gradle.properties  # общие для всех модулей
└── README.md, LICENSE
```

Сборка конкретного модуля: `./gradlew :fabric:build` или `./gradlew :neoforge:build`.
`./gradlew build` (без указания модуля) собирает всё сразу.

## Стек

| Компонент          | Версия / выбор                              | Почему |
|---------------------|----------------------------------------------|--------|
| Загрузчики модов     | **Fabric** (Loader 0.16.9) + **NeoForge** (21.1.x, черновик) | Fabric — самый лёгкий и быстрый вариант без тяжёлых интеграций; NeoForge — для серверов, которые уже завязаны на его экосистему |
| Minecraft            | **1.21.1**                                    | Текущий стабильный modding-таргет с максимальной поддержкой экосистемы обоих загрузчиков |
| Java                 | **21** (LTS)                                  | Требование текущего Fabric Loom / NeoForge ModDevGradle toolchain |
| Сборка               | **Gradle 8.10**, multi-module: Fabric Loom 1.8.13 (`fabric/`) + ModDevGradle 2.0.141 (`neoforge/`) | Официальные тулчейны каждого загрузчика; `common/` — обычный `java-library`, без Minecraft-плагинов вообще |
| Fabric API           | 0.116.19+1.21.1                                | Команды, лайфсайкл-события, датаген |
| Конфиг-GUI (опц., только Fabric) | Cloth Config API 15.x + Mod Menu 11.x | Стандарт де-факто для GUI-конфигов на Fabric |
| Графики (только Fabric) | XChart 3.8.7 (embedded, jar-in-jar)        | Красивый line/pie/bar-рендер без переписывания GL-пайплайна; результат выводится как обычная текстура |
| Хранилище цен        | JSON (`config/minecraftwealth/prices.json`)   | Человекочитаемо, легко версионировать в git, не требует миграций |
| Хранилище лидерборда | JSON (`<world>/minecraftwealth/leaderboard.json`), асинхронная запись с дебаунсом | Датасет крошечный (по записи на игрока), embedded DB была бы overkill; при росте до тысяч игроков — заменить `LeaderboardService` на SQLite-реализацию за тем же интерфейсом |

## Структура кода

Пакет `com.mcwealth.mod` одинаковый во всех трёх модулях (Java не против того,
что классы одного пакета физически лежат в разных Gradle-модулях — главное,
чтобы каждый класс существовал только в одном месте на классе-пути сборки).
Тег `[common]` — класс общий для fabric и neoforge, `[fabric]`/`[neoforge]` —
свой для загрузчика.

```
com.mcwealth.mod
├── MinecraftWealthMod / MinecraftWealthModClient        [fabric]
├── MinecraftWealthModNeoForge                            [neoforge]
├── economy/
│   ├── PriceRegistry, ContainerScanner, WealthCalculator,
│   │   InventoryFingerprint, WealthCache                [fabric] и [neoforge] -- своя копия у каждого
│   │   (трогают ItemStack/ServerPlayer -- маппинги разные, шарить нельзя)
│   ├── WealthCategory, WealthResult                      [common]
├── advancement/
│   ├── WealthMilestoneCriterion, ModAdvancements         [fabric] и [neoforge] -- своя копия
├── config/
│   ├── ConfigManager                                     [fabric] и [neoforge] -- своя копия
│   └── WealthModMenuIntegration (src/client)              [fabric]
├── storage/
│   ├── LeaderboardEntry/Service, HistoryPoint,
│   │   WealthHistoryService, EconomyService              [common]
├── schedule/
│   └── AutoUpdateService                                  [fabric] и [neoforge] -- своя копия
├── web/            WebDashboardServer/Config(Loader)      [common]
├── discord/        DiscordWebhookService/Config(Loader)   [common]
├── network/        S2C payloads (Fabric CustomPayload)     [fabric]
│                   DTO-шки (ChartData, ForbesData, ...)   [common]
├── command/
│   ├── ModCommands                                        [fabric] и [neoforge] -- своя копия
│   └── RateLimiter                                        [common]
├── price/, gui/, hud/ (src/client)                        [fabric] -- клиентский GUI, XChart, HUD, тултип
└── api/
    ├── WealthAPI                                           [fabric] и [neoforge] -- своя копия (разные события)
    └── WealthChangeCallback [fabric] / WealthChangeEvent [neoforge]
```



## Команды

- `/wealth` — ваше состояние (в `$`) с разбивкой по категориям (включая банковский баланс).
- `/wealth <player>` — состояние другого игрока.
- `/wealth reload` — (op, уровень 2) перечитать `prices.json` без рестарта; обновлённые цены сразу же расходятся всем онлайн-игрокам (для тултипов).
- `/wealth graph [player]` — открывает на клиенте окно с тремя панелями: состояние + место в рейтинге во времени (два ряда на одном графике, свои оси; XChart), состав по категориям (XChart pie), самое ценное имущество — список с настоящими 3D-иконками предметов (не текстовыми подписями), горизонтальными барами и наведением-тултипом как в инвентаре.
- `/wealth pay <player> <amount>` — перевод из своего банковского баланса другому игроку.
- `/wealth economy give|take|set <player> <amount>` — (op, уровень 2) начислить/списать/установить банковский баланс игрока.
- `/wealth discord test` — (op, уровень 2) отправить тестовое сообщение в настроенный Discord-вебхук.
- `/wealth compare <player>` — сравнение своего состояния с любым игроком по нику (с автодополнением): если игрок сейчас онлайн — открывается график с группированными барами по категориям, если офлайн — сравнение по последнему известному значению из лидерборда (без разбивки по категориям).
- `/forbes [count]` — открывает кликабельную прокручиваемую GUI-таблицу лидеров (топ 50 по умолчанию, максимум 100); клик по строке открывает график этого игрока. Из консоли/командного блока — выводит список в чат.

`/wealth graph`, `/forbes` и `/wealth compare` ограничены кулдауном ~2 секунды на игрока (`RateLimiter`), чтобы спам-вызовы не грузили сеть и клиентский рендер чартов.

## Пересчёт в реальном времени

Вместо фиксированного 30-секундного цикла на игрока, `AutoUpdateService` каждый тик считает **дешёвый хэш** инвентаря (`InventoryFingerprint`) для нескольких онлайн-игроков по кругу (round-robin). Хэш учитывает инвентарь, броню, оффхенд, эндер-сундук и содержимое шалкеров — если он изменился с прошлой проверки (что-то подняли, положили в сундук, скрафтили), полный пересчёт стоимости запускается немедленно, а не по расписанию. Хэширование в разы дешевле полного прайсинга, поэтому даже при большом онлайне нагрузка остаётся предсказуемой (константное число проверок за тик), а задержка реакции на изменение — обычно меньше секунды при обычном онлайне.

**Смерть игрока** обрабатывается отдельно и мгновенно (`ServerLivingEntityEvents.AFTER_DEATH`), а не через пассивный fingerprint-цикл: как только предметы выпадают из игрока в мир, они физически покидают его инвентарь — значит `WealthCalculator` их больше не видит и не учитывает, это чистая математика подсчёта, а не отдельный штраф. Что действительно сделано отдельно: (1) пересчёт запускается в момент смерти, а не когда до игрока дойдёт очередь в round-robin, и (2) в историю сразу пишется снимок состояния "после смерти", поэтому падение видно на графике как отдельная точка, а не размывается между плановыми 5-минутными снимками. Если на сервере включён `keepInventory` — инвентарь не меняется, соответственно и состояние не падает, что тоже корректно.

## HUD

Клавиша (по умолчанию не назначена, задаётся в Controls → Minecraft Wealth) переключает маленький счётчик `$...` в углу экрана. Обновляется автоматически вместе с фоновым пересчётом состояния, без дополнительных запросов к серверу.

## Тултип цены

При наведении на предмет в инвентаре под названием появляется его цена (`$X`, а для стака — ещё и `$X (x16 = $Y)`). Цены синхронизируются с сервера при входе и при каждом `/wealth reload`, так что тултип всегда актуален даже если сервер поменял `prices.json`.

## Достижения

7 vanilla-advancement'ов за общее состояние: `$1,000,000` → `$10,000,000` → `$100,000,000` → `$1,000,000,000` → `$10,000,000,000` → `$100,000,000,000` → `$1,000,000,000,000` (последнее — "challenge"-рамка). Достижение проверяется через кастомный criterion (`WealthMilestoneCriterion`), который триггерится при каждом пересчёте состояния — вручную выдавать не нужно.

## Экономика (Vault-подобный API)

Помимо считаемого по предметам состояния, есть отдельный **банковский баланс** — простой персистентный леджер (`<world>/minecraftwealth/economy.json`), не привязанный к инвентарю. Он суммируется в общий `total` как категория `BANK` и доступен другим модам через `WealthAPI`:

```java
double balance = WealthAPI.getBankBalance(playerUuid);
WealthAPI.depositToBank(playerUuid, 500.0);
boolean ok = WealthAPI.withdrawFromBank(playerUuid, 200.0);
WealthAPI.transferBankBalance(fromUuid, toUuid, 100.0);
```

Это самое близкое к Vault (Bukkit) API, что имеет смысл для чисто "внутриигровой" валюты — если на сервере уже стоит своя экономика, `EconomyService` можно расширить мостом к ней (например, синхронизировать баланс в обе стороны), не трогая остальной мод.

## Кэш результата (TTL)

`WealthCache` держит последний результат на игрока 3 секунды: повторные вызовы `/wealth`, `/wealth graph` или `WealthAPI.getWealth(...)` в этом окне не пересчитывают инвентарь заново, а фоновый `AutoUpdateService` сам наполняет тот же кэш при плановом пересчёте — так что часто вызов вообще ничего не считает, а просто отдаёт свежее значение.

## История рангов

Раз в ~5 минут `AutoUpdateService` делает снимок в историю (`history.json`) для каждого игрока, чьё состояние уже известно — сохраняется не только `$`, но и **место в лидерборде на тот момент** (`LeaderboardService#rankOf`), поэтому график `/wealth graph` показывает динамику состояния и рейтинга одновременно, на общей временной шкале. Между снимками актуальное значение всё равно доступно мгновенно — см. "Пересчёт в реальном времени" выше.

## Визуализация

Графики строит **XChart** (пиксельно точный line/pie/bar-рендер с антиалиасингом), результат конвертируется в `NativeImage`/`NativeImageBackedTexture` и выводится как обычная GUI-текстура — без изменений в рендер-пайплайне игры. Библиотека встроена в джар мода (`include`), отдельно устанавливать не нужно.

> Технический нюанс для мейнтейнера: `DrawContext#drawTexture`, `NativeImage#setColorArgb`, `NativeImageBackedTexture`, кодек-класс `WealthMilestoneCriterion.Conditions` (advancement API на DFU-кодеках) и `ItemTooltipCallback` — это внутренний/полуофициальный API Minecraft и Fabric API, который иногда меняет сигнатуры между патч-версиями и который здесь **не был скомпилирован и протестирован** (в этой среде нет доступа к Maven-репозиториям с артефактами игры). Если сборка падает именно на этих участках — сверьтесь с декомпилированными классами (`./gradlew genSources`) и поправьте вызовы в соответствующих файлах; остальная логика (экономика, хранилище, команды, кэш) от этого API не зависит и должна собираться без изменений.

## Discord-вебхук

Опциональный (по умолчанию **выключен**) — уведомление в Discord-канал при смене #1 в лидерборде. Включается через `config/minecraftwealth/discord.json`:

```json
{
  "enabled": true,
  "webhookUrl": "https://discord.com/api/webhooks/...",
  "notifyOnNewRichest": true
}
```

Как настроить: в Discord — Настройки канала → Интеграции → Вебхуки → создать → скопировать URL → вставить в `webhookUrl` → выставить `enabled: true` → перезапустить сервер (или дождаться следующего `SERVER_STARTED`). Проверить, что всё работает, можно без ожидания реальной смены лидера: **`/wealth discord test`** (op, уровень 2) отправляет тестовое сообщение в канал.

Важные детали реализации:
- Отправка асинхронная (`HttpClient.sendAsync`), не блокирует серверный поток; ошибки доставки (неверный URL, сеть недоступна) просто пишутся в лог, а не роняют сервер.
- Событие "новый #1" не спамит на каждый чих: `LeaderboardService` хранит закэшированного текущего лидера и пересчитывает его только когда это действительно может измениться (новый претендент побил его рекорд, или сам лидер обновился и мог просесть) — не полная пересортировка при каждом вызове `update()`.
- При старте сервера с уже существующим `leaderboard.json` подписчик регистрируется **до** `load()`, поэтому загрузка старых данных никогда не считается "новым событием" — вебхук не выстрелит просто потому, что сервер перезапустился.
- Использован только встроенный в JDK `java.net.http.HttpClient` — как и с веб-дэшбордом, никаких новых зависимостей в джаре.

Реально протестировано: сборка JSON-эмбеда (`DiscordWebhookService.buildEmbedJson`, вынесена в чистую тестируемую функцию) и логика "когда считать смену #1 событием" (`LeaderboardService`, юнит-тесты на все граничные случаи: обгон, свой же апдейт лидера, загрузка с диска). Не протестирован (и не может быть здесь) сам факт доставки на реальный Discord-сервер — это внешний API, которого у меня в песочнице нет.

## Веб-дэшборд

Опциональный (по умолчанию **выключен**) встроенный HTTP-сервер — просмотр лидерборда в браузере без захода в игру. Включается через `config/minecraftwealth/web.json`:

```json
{
  "enabled": true,
  "port": 8642
}
```

После рестарта сервера (или перезахода в конфиг при следующем `SERVER_STARTED`) на `http://<адрес-сервера>:8642/` открывается автообновляющаяся таблица лидеров; `GET /api/leaderboard?count=100` отдаёт то же самое как JSON. Реализовано на встроенном в JDK `com.sun.net.httpserver.HttpServer` — **без сторонних зависимостей** (в отличие от XChart, тут ничего не пришлось добавлять в джар).

Важно: доступ **без авторизации** — это осознанное решение, поскольку данные (никнеймы и абстрактные внутриигровые `$`) не чувствительны, но если хочется ограничить видимость, стандартный путь — поставить reverse-proxy (nginx/Caddy) с базовой аутентификацией перед портом дэшборда или просто не пробрасывать порт наружу файрвола.

## Тестирование

Юнит-тесты (JUnit 5, `./gradlew :common:test`) живут теперь в модуле `common` вместе с классами, которые они проверяют — это значит они гоняются как **обычные Java-тесты**, вообще без Fabric/NeoForge dev-окружения (не нужен `:fabric:test`, оно устроено чуть иначе и требует Minecraft classpath). Покрывают чисто-логическую часть: подсчёт категорий и топ-предметов (`WealthResult`), банковский леджер (`EconomyService`), лидерборд, `rankOf`/`findByName` и детект смены #1 (`LeaderboardService`), капы и персист истории (`WealthHistoryService`), сборку JSON-эмбеда для Discord (`DiscordWebhookService`) — включая round-trip персистентности там, где она есть. Веб-дэшборд (`WebDashboardServer`) тоже полностью протестирован реальными HTTP-запросами (`java.net.http.HttpClient` на эфемерный порт) — он не трогает ни одного класса Minecraft, поэтому это честный интеграционный тест, а не заглушка. Поскольку и `fabric`, и `neoforge` используют этот же код из `common` без изменений, эти тесты страхуют оба загрузчика одновременно.

**Осознанно не стал делать:** полноценные `GameTest`-интеграционные тесты (те, что реально спавнят игрока/мир и гоняют `WealthCalculator` на настоящих `ItemStack`). Это требует поднятия игрового окружения в тестах (`Bootstrap.initialize()` + структуры мира), а `fabric-loader-junit`/GameTest API в этой части версионно нестабильны и я не могу их здесь ни собрать, ни проверить. Юнит-тестов на чистую логику достаточно, чтобы ловить регрессии в самых хрупких местах (округления сумм, капы, сортировки); экономика/хранилище/команды теперь тоже прикрыты. Если понадобится покрыть сам `WealthCalculator`/`ContainerScanner` (те, что трогают `ItemStack`) — это отдельный, более рискованный шаг, причём отдельный для каждого загрузчика (маппинги разные).

## CI/CD

`.github/workflows/build.yml` — два job'а на каждый push/PR: `build-stable` (собирает и тестирует `common`+`fabric`, обязательный) и `build-neoforge` (собирает `neoforge`, помечен `continue-on-error: true` — ошибки будут видны в логах, но не покрасят весь пайплайн в красный, пока модуль обкатывается). Оба используют `gradle/actions/setup-gradle`, который сам ставит нужный Gradle из `gradle-wrapper.properties`, так что отсутствующий `gradle-wrapper.jar` в архиве этому не мешает.

`.github/workflows/release.yml` — на пуш тега `v*` собирает `common`+`fabric` (обязательно) и `neoforge` (best-effort), публикует джары как GitHub Release, и **опционально** заливает Fabric-версию на Modrinth через плагин Minotaur (`./gradlew :fabric:modrinth`). Чтобы включить публикацию на Modrinth:
1. Замените `projectId = "CHANGE_ME_MODRINTH_PROJECT_ID"` в `fabric/build.gradle` на реальный ID проекта.
2. Добавьте секрет `MODRINTH_TOKEN` в настройках репозитория (Settings → Secrets and variables → Actions).

Без этих двух шагов workflow всё равно отработает — просто пропустит шаг публикации на Modrinth и сделает только GitHub Release.

## Цены и покрытие предметов

`prices.json` поставляется с ~780 предметами: все руды и слитки, инструменты/оружие/броня по всем материалам (включая незерит), еда, редстоун-механизмы, стройблоки, деревянные наборы для всех пород, цветные блоки (шерсть/бетон/терракота/шалкеры и т.д. на все 16 цветов), мобовский лут, диски, зачарованные книги, трофейные предметы (тотем, нэзер стар, яйцо дракона, элитры) и предметы испытаний (mace, breeze rod, heavy core и т.д.). Всё это лишь стартовое приближение — правьте `$`-цены в JSON и накатывайте `/wealth reload`.

## Конфигурация цен

`config/minecraftwealth/prices.json` создаётся автоматически при первом
запуске из встроенного шаблона:

```json
{
  "default_price": 0.0,
  "prices": {
    "minecraft:netherite_ingot": 2500,
    "minecraft:diamond": 250
  }
}
```

Любой предмет, не указанный явно, оценивается по `default_price`.
Изменения применяются через `/wealth reload` — рестарт сервера не нужен.

## API для других модов

```java
// build.gradle другого мода (Fabric)
modImplementation "com.mcwealth:minecraft-wealth-fabric:1.0.0"
```

```java
WealthResult result = WealthAPI.getWealth(serverPlayer);
double total = result.total();

WealthAPI.registerPrice(MyMod.MY_ITEM, 999.0);

WealthChangeCallback.EVENT.register((player, res) -> {
    if (res.total() > 1_000_000) {
        player.sendMessage(Text.literal("Millionaire!"));
    }
});
```

## Сборка и запуск

> Примечание: в архиве присутствует `gradle/wrapper/gradle-wrapper.properties`,
> но не бинарный `gradle-wrapper.jar` (среда сборки не имеет доступа к
> services.gradle.org). Перед первой сборкой выполните один раз, имея
> установленный Gradle 8.10+ и интернет:
> ```bash
> gradle wrapper --gradle-version 8.10
> ```
> либо просто откройте проект в IntelliJ IDEA с Fabric/Gradle-плагином — он
> сделает это автоматически.

```bash
# unix -- Fabric
./gradlew :fabric:build
./gradlew :fabric:runClient   # тестовый клиент с модом
./gradlew :fabric:runServer   # тестовый dedicated-сервер

# unix -- NeoForge (черновик, см. секцию ниже)
./gradlew :neoforge:build
./gradlew :neoforge:runClient
./gradlew :neoforge:runServer

# всё сразу
./gradlew build

# windows: то же самое через gradlew.bat
```

Готовый Fabric-jar появится в `fabric/build/libs/minecraft-wealth-fabric-1.0.0.jar`,
NeoForge-jar (если собрался) — в `neoforge/build/libs/minecraft-wealth-neoforge-1.0.0.jar`.
Актуальные версии Fabric Loader/API/Yarn — https://fabricmc.net/develop; актуальные версии
NeoForge/ModDevGradle — https://projects.neoforged.net/neoforged/neoforge и
https://github.com/neoforged/ModDevGradle. При обновлении правьте значения в `gradle.properties`.

## Совместимость с NeoForge — текущий статус

**Первый черновик готов, но НЕ скомпилирован.** Проект теперь multi-module: `common` (чистая Java, без единого импорта Minecraft) + `fabric` (как раньше, на Yarn-маппингах) + `neoforge` (новый, на официальных Mojang-маппингах — это единственный технически верный способ реально шарить код с Fabric без Architectury, потому что NeoForge всегда использует Mojang-маппинги, а Fabric можно собрать либо на Yarn, либо тоже на Mojang; я оставил `fabric` на Yarn как есть, чтобы не трогать уже написанный и более-менее обкатанный код, и просто заново написал `neoforge` под Mojang-имена).

### Что реально шарится между Fabric и NeoForge (модуль `common`)

Все классы, которые не касаются классов Minecraft вообще — `EconomyService`, `LeaderboardService` (+ детект смены #1), `WealthHistoryService`, `DiscordWebhookService`, `WebDashboardServer`, `RateLimiter`, DTO-шки для сети (`ChartData`, `ForbesData`, `CompareData`, `PriceTableData`), `WealthResult`/`WealthCategory` — переехали в `common` **буквально без изменений** (только логгер отвязан от `MinecraftWealthMod.LOGGER`, каждый класс завёл свой `LoggerFactory.getLogger(...)`). И `fabric`, и `neoforge` используют один и тот же байткод для всего этого — вот тут риска рассинхронизации нет вообще, это просто Java.

### Что написано заново под NeoForge (модуль `neoforge`)

Всё, что трогает `ItemStack`/`ServerPlayer`/команды/advancement — переписано под Mojang-именование: `PriceRegistry`, `ContainerScanner`, `WealthCalculator`, `InventoryFingerprint`, `ConfigManager`, `ModCommands` (текстовые ответы в чат — см. ниже про GUI), `WealthMilestoneCriterion`/`ModAdvancements`, `AutoUpdateService`, `WealthAPI`/`WealthChangeEvent`, главный класс `MinecraftWealthModNeoForge`.

### Что НЕ портировано в этот заход

**Клиентская часть целиком** (GUI-графики на XChart, `/wealth graph`, GUI-таблица `/forbes`, `CompareScreen`, HUD, тултип цены). Причины: (1) это самый рискованный, специфичный для рендер-API код даже в Fabric-версии — переносить его на другой набор маппингов вслепую means удваивать риск на то, что я и так не мог проверить; (2) у NeoForge своя система пакетов (`PacketDistributor`/`IPayloadHandler`) и клиентских ивентов, ещё один незнакомый мне API поверх уже рискованного рендеринга. `/wealth`, `/forbes`, `/wealth compare` на NeoForge поэтому пока **текстовые**, без GUI — что вполне рабочий MVP.

### Где именно ждать ошибок компиляции (по убыванию риска)

1. **`neoforge/.../advancement/WealthMilestoneCriterion.java`** — самый рискованный файл во всём модуле. Точное имя реестра триггеров, форма `SimpleCriterionTrigger`/`SimpleInstance`, имя `ContextAwarePredicate` — то, в чём я минее всего уверен. В файле есть подробный комментарий прямо наверху. Если сломается — можно закомментировать два вызова `.trigger(...)` (в `AutoUpdateService` и `ModCommands`) и всё остальное соберётся и будет работать без выдачи достижений.
2. **`neoforge/.../economy/ContainerScanner.java` и `InventoryFingerprint.java`** — имя компонента шулкер-бокса (`DataComponents.CONTAINER` / `ItemContainerContents#nonEmptyItems()`) — второе по неопределённости место.
3. **`neoforge/.../MinecraftWealthModNeoForge.java`** — точные пакеты/имена ивентов (`ServerTickEvent.Post`, `LivingDeathEvent`, `PlayerEvent.PlayerLoggedInEvent`) — NeoForge периодически переименовывает тик-ивенты (Pre/Post vs старый `TickEvent.Phase`), я не уверен, какая версия актуальна для 21.1.
4. **`neoforge/build.gradle`** — строка `jarJar(project(':common'))`. Синтаксис jarJar для *проектных* (а не Maven) зависимостей — то, что я не смог свериться с документацией на 100%.
5. Всё остальное (`PriceRegistry`, `WealthCalculator`, `ConfigManager`, `ModCommands`, `WealthAPI`) — гораздо более стабильный/предсказуемый vanilla API (`ServerPlayer`, `Component`, `Commands`, `CommandSourceStack`, `BuiltInRegistries.ITEM`), уверенность заметно выше, но тоже не 100%, поскольку ничего из этого физически не компилировалось.

### Версии

`gradle.properties`: `neoforge_version=21.1.172`, `moddevgradle_version=2.0.141` — обе взяты из веб-поиска на момент написания, сверьте с https://projects.neoforged.net/neoforged/neoforge и https://github.com/neoforged/ModDevGradle перед сборкой, могли выйти новее.

### CI

`.github/workflows/build.yml` теперь два job'а: `build-stable` (common+fabric, обязательный) и `build-neoforge` (`continue-on-error: true` — не блокирует пайплайн, но ошибки будут видны в логах). Это осознанно: NeoForge-модуль — черновик, и я не хочу, чтобы он красил CI в красный на каждый коммит, пока не обкатан.

## Возможное развитие

- Рыночная экономика (плавающие цены на основе спроса/предложения).
- Data-driven цены через datapack (переопределение без правки JSON руками).
- GameTest-юниты для `WealthCalculator`/`ContainerScanner`.
- Портировать клиентскую часть (GUI/графики/HUD/тултип) на NeoForge после того, как серверная часть обкатана.
