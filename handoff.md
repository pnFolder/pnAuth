# pnAuth: передача дел

## СЕЙЧАС: новая раскладка конфигов (2026-12-04, не доделано)

Пользователь сказал, что конфиги запутанные. Согласовали новую раскладку.
- Устройство: `docs/superpowers/specs/2026-12-03-config-layout-design.md`.
- План: `docs/superpowers/plans/2026-12-03-config-layout.md`.
- Журнал: `C:\Users\lpvan\AppData\Local\Temp\claude\s\746052348274\scratchpad\sdd\progress.md` (может пропасть, главное записано здесь).

Ничего не закоммичено: коммитить только по просьбе пользователя.

**Новая раскладка.** В корне 10 файлов настроек без подпапок:
- `config.yml`: `locale`, `text-format`, `login`, `before-login`, `interface`, `formats`, `logs`;
- `database.yml`, `servers.yml`, `commands.yml`, `security.yml`, `login-methods.yml`, `messengers.yml`, `network.yml`, `limbo.yml`;
- `paper.yml`: создаётся только на Paper.

Тексты лежат в `texts/`: `login.yml`, `security.yml`, `2fa.yml`, `captcha.yml`, `session.yml`, `messengers.yml`, `commands.yml`, `admin.yml`. Тексты ботов: `texts/telegram|vk|discord.yml` (разделы `messages:` и `buttons:`). Время пишется так: `60s`, `700ms`, `5m`.

### Сделано
- **pnLibrary** (ветка `dev/config-sections`). `apiCheck`, `:distribution:build`, `publishToMavenLocal` проходят.
  - `Duration` пишется коротко (`1m`, `1h30m`, `700ms`) и читается так же, ещё числом секунд и в виде ISO.
  - `_config-version` пишется только в файлы, у которых есть шаги миграции, с одной строкой комментария.
  - Тесты `DurationFormatTest` и правки в `YamlConfigurationsTest`, `ConfigCatalogTest`, `YamlMigrationEngineTest`. Обновлены `docs/configuration.md` и CHANGELOG.
- **pnAuth: классы файлов настроек** — `shared/.../config/files/*File.java`. `PnAuthYamlConfig` теперь просто держит эти файлы и `texts`.
  - `AuthConfig.fromYaml` переписан. Добавлены `AuthConfig.messengers()` и публичный `AuthConfig.parseDuration`.
  - `PnAuthConfiguration` регистрирует `ConfigLayout.FILES` и `MessageLayout.FILES`. Тексты грузятся как `ConfigDocument`. Пятый параметр `paper` передаёт `PnAuthPaperRuntime`.
- **pnAuth: перенос старых раскладок.**
  - `ConfigRelayout` переносит dev-раскладку по таблице «старый файл и ключ → новый файл и ключ». Старые файлы уходят в `old-config/`.
  - Цепочка 1.3.3 (`LegacyConfigSplit` → `LegacyMessagesSplit` → `ConfigRelayout`) запускается, только если `ConfigRelayout.oldLayout(folder)`.
  - `LegacyMessagesSplit` теперь пишет изменённые тексты в `texts:` старого `config.yml`, оттуда их разносит `ConfigRelayout`.
  - Старый список частей перенесён в `LegacyConfigSplit.OLD_PARTS`.
- **pnAuth: удалено** — `AuthConfigSteps`, `PnAuthMainYamlConfig`, `AuthMessagesConfiguration` (вместе с его тестом), `LegacyConfigSplit.nestTexts`, `MessageLayout.TextSection` и `withTexts`.
- **pnAuth: боты.** `TelegramConfig`, `VkConfig` и `DiscordConfig` теперь собираются в памяти через `of(настройки, BotTextsFile)` и `forLocale`. Сами файлы читает `PnAuthBootstrap.startBots`.
- **pnAuth: пути в сообщениях** обновлены в `ChatBot`, `DiscordBot`, `PnLibraryRuntime` (диагностика новых файлов, `address` и `proxy` скрываются), `PacketEventsBootstrap` и `HttpSettings.loadQuick`. `loadQuick` понимает `network.yml` и старый `network/proxy.yml`.
- **pnAuth: тесты.** Новые и переписанные `AuthConfigTest`, `MessageTextsTest`, `ConfigRelayoutTest` проходят. `ServerRoutingConfigTest` и `HttpSettingsTest` правлены, после правки не запускались.

### Сделано 2026-12-04 (вторая часть)
- Все тесты и `./gradlew build --offline -q` проходят. Старые пути в коде, сообщениях и README заменены на новые.
- `/pnauth config` (право `pnauth.admin.commands.config`): все файлы настроек и текстов с описаниями, отсутствующие помечены, `paper.yml` только если есть. Тексты ботов вынесены в `MessageLayout.BOT_FILES`.
- Диагностика pnLibrary берёт список файлов из `ConfigLayout.FILES`, `MessageLayout.FILES` и `BOT_FILES` (`PnLibraryRuntime.diagnosticFiles`).
- Шапки `texts/*.yml` дописывает `PnAuthConfiguration.writeTextHeaders`.
- Перенос (`ConfigRelayout`): время пишется коротко (`1m`, `1m30s`), файл пишется полностью и в порядке полей класса, после шапки пустая строка, копии `*.before-sync-*.bak` удаляются, `admin-help` не переносится. Удалённые ключи свободных карт перенос не возвращает.
- README: раздел «Конфигурация» переписан под новую раскладку. `dependencies.yml` и сообщение о первом запуске на русском.
- Перенос на копии живой папки `pnauth`: 21 файл без мусора; итог совпадает с файлами по умолчанию, кроме правок админа; повторный запуск ничего не меняет; токены на месте.

### Осталось
1. Velocity был запущен, поэтому jar на сервер не положен. Остановить прокси, скопировать `plugin/build/libs/pnAuth-1.3.3-universal-java17.jar` в `...\Velocity\plugins`, запустить.
2. pnLibrary: `YamlDefaultsMerger` дописывает удалённые записи свободных карт (`shortcuts`) обратно из значений по умолчанию, да ещё с пустыми строками между ними. Нужен учёт модели: в карты `Map<String, ?>` не заходить.
3. Тексты в `texts/` застывают: новые строки в списках по умолчанию (например `admin-help`) у старых установок не появляются.
4. Ревью всей ветки свежим взглядом.

### Решения, принятые без пользователя
- 60 секунд пишутся как `1m`, а не `60s`. Так короче, читаются оба варианта.
- `messages.format` стал `text-format`. Сам формат оставлен: кто-то пишет тексты в `&`-кодах.
- Сроки блокировок капчи `block-times` хранятся списком строк (`1m`, `5m`, …), разбираются в `AuthConfig`.
- `admin.alts.*` перенесены в `texts/admin.yml`: это уведомления для админа.
- Старый `paper:` переносится в `paper.yml`, только если отличался от значений по умолчанию.
- Порт `0` в `database.yml → connection` означает стандартный порт для выбранного типа базы.

---

Дата: 2026-12-03. Цель: функции BaronessAuth в стиле pnAuth, а местами лучше. 2FA остаётся внутри pnAuth.

## Состояние

- Ничего не закоммичено ни в pnAuth (ветка `refactor/pnauth-structure`), ни в pnLibrary (ветка `dev/config-sections`).
- pnAuth: `./gradlew build --offline -q` проходит. Тест в `hub` иногда падает на удалении временной `hub-e2e.db`, повторный запуск проходит.
- pnLibrary: `./gradlew apiCheck :distribution:build publishToMavenLocal -q` проходит. pnAuth берёт её из mavenLocal.
- Оба jar стоят в `C:\Users\lpvan\Downloads\Server\Velocity\plugins`, прежние jar и настройки в `...\Velocity\old-jars`.
- После последней замены прокси не перезапускался. В игре не проверено ничего из раздела «Действия, гаст, чат».
- pnTest не собирается из-за незакоммиченных чужих изменений в нём; не трогать.

## Что сделано

Каждый раздел настроек лежит в своём файле. Тексты раздела хранятся в том же файле, в секции `texts:`.

Папки: в корне `config.yml`, `database.yml`, `servers.yml`, `commands.yml`; дальше `security/`, `methods/`, `messengers/` (привязка и боты), `network/` (proxy, limbo, cluster), `system/` (admin, formats, logs). Переезда из плоской раскладки нет: она не выходила в релиз.

| Файл | Что внутри |
| --- | --- |
| `system/formats.yml` | формат даты (шаблон, язык, часовой пояс), вид длительностей SHORT/MEDIUM/FULL/CLOCK, разделители списков |
| `commands.yml` | для каждой команды: вкл/выкл, алиасы, кулдаун и право; ярлыки (`vk: link vk`); общие тексты команд |
| `system/admin.yml` | только тексты админ-команд, уведомлений и перезагрузки |
| `system/logs.yml` | журналы регистраций, входов и смен пароля в файл и/или консоль, сжатие в `.gz` |
| `messengers/link.yml` | напоминание о привязке после входа, серверы только для игроков с привязкой, право обхода |
| `network/proxy.yml` | прокси для Telegram, VK, Discord, проверки утечек и Hub, свой прокси для отдельного сервиса, таймаут |
| `security/nickname.yml` | `check-on-join` (отказ сразу при входе), `require-original-case` (Steve ≠ steve) |
| `security/password.yml` | `forbid-only-digits`, `min-digits`, `min-letters`, `leak-min-count`, `leak-cache-size` |
| `methods/session.yml` | `register-timeout-seconds`, `disabled-ips` (по умолчанию `127.0.0.0/8`) |
| `security/accounts.yml` | `notify-on-register`, `notify-on-refused`, `recent-days` |
| `security/login.yml` | задержка перезахода (`rejoin-delay-*`), `/pnauth unlock` |

Тексты:
- Раскладка ключей по файлам задана в `config/MessageLayout.java`. Тест `MessageTextsTest` проверяет, что у каждого ключа есть файл с `texts`.
- Тексты создаются на языке из `locale`. Его до загрузки частей читает `LegacyMessagesSplit.readLocale`.
- Сообщения собирает `AuthMessagesYamlConfig.compose(locale, config.texts(), format)` в `PnAuthBootstrap`.
- Старый `messages/messages_<язык>.yml` при запуске разносится по файлам (`LegacyMessagesSplit`). Переносятся только изменённые тексты. Старый файл сохраняется как `*.moved-to-texts`.
- `AuthMessagesConfiguration` помечен `@Deprecated`, в работе не используется.
- В любом тексте рядом с `{seconds}` есть `{duration}`, рядом с `{timeout}` есть `{timeout_duration}`.

Прокси (`config/settings/HttpSettings.java`):
- Схемы: `http://`, `https://`, `socks4://`, `socks5://`, логин и пароль, `proxy-headers`.
- SOCKS и HTTPS-прокси работают через локальный мост на 127.0.0.1 (`ProxyTunnelBridge`).
- Действующие настройки задаются через `HttpSettings.activate()` в `PnAuthBootstrap`.
- Если бот не подключился, `ChatBot` пишет в лог подсказку про `network/proxy.yml`.

## Что осталось

1. README: описать `network/proxy.yml` (форматы адреса, `proxy-for`, `service-proxies`, `proxy-headers`, SOCKS через мост). Сейчас README о нём не упоминает.
2. Проверить в игре на Velocity/Bungee:
   - первый запуск с чистой папкой: тексты в файлах;
   - перенос старого `messages_ru.yml`;
   - кулдауны и ярлыки (`/vk`);
   - отказ по регистру ника;
   - сервер с обязательной привязкой;
   - журналы;
   - бот через прокси.
3. Коммит — только когда пользователь попросит, без строк `Co-Authored-By` и «Generated with Claude Code».
4. pnLibrary (отдельный репозиторий): pnLibrary ломает YAML, когда дописывает комментарии в файл, если в нём есть длинная строка в кавычках на несколько строк. В pnAuth это обойдено в `LegacyConfigSplit.dumper()` (такие строки пишутся блоком `|`), но саму ошибку надо исправить в библиотеке.

## Ограничения

- Задержка перезахода хранится в памяти прокси: сбрасывается при перезапуске, у каждого прокси своя.
- В режиме Hub проверка регистра ника и `recent-days` не работают, а ники в отказах и уведомлениях берутся только из локальной базы.
- Сессию нельзя отключить правом: на момент входа прав ещё нет. Есть `/logout` и `disabled-ips`.
- Ярлыки команд ведут только на команды pnAuth: pnLibrary не умеет запускать чужие команды.
- Если сменить `locale`, тексты в файлах останутся на старом языке. Чтобы перевести, нужно удалить секции `texts`.
- Ботов включать только на одном прокси сети.

## Бэклог (не просили)

- миграции из JPremium и LibreLogin;
- `/premium` для игроков;
- блокировка входа из бота;
- `docs/custom-verification` ещё упоминает external-verification.

## Этап: паритет с BaronessAuth
План в docs/parity-plan.md. Этап 1 (мир и forwarding PicoLimbo) сделан, в игре не проверен.

## Действия, гаст, чат (вечер 2026-12-03)

pnLibrary (0.1.0-dev.14):
- `ConfigLines`: текст строкой или списком.
- `ActionTextForm`: действие строкой (`[message]`, `[sound] ключ громкость тон`, `[title] a | b`, `[actionbar]`, `[command]`); обычная строка — сообщение; одно действие можно без списка.
- Velocity: звук играется с `Sound.Emitter.self()` (клиенты 1.19.3+). На BungeeCord звука нет.

pnAuth:
- Сообщения игроку в `texts:` — списки действий (`MessageLayout.SENT`). Строки-действия выполняет `AuthMessages.play`. Объекты `{type: delay}` внутри `texts` не поддерживаются.
- `[ghast] idle|success|error|urgent` в тексте рисует гаста; без строки (в новом формате) его нет. Рисунок и выключение: `system/formats.yml`, `ghast`.
- Приветствие переделано; `{how}` подставляет подсказку про чат или команду.
- `commands.yml: password-in-chat` (по умолчанию true): пароль и код 2FA прямо в чат.
- `unregister` по умолчанию выключен. `/auth <команда>` проверяет enabled, право и кулдаун. Неверный пароль в changepassword и 2FA считается попыткой.
- Утечки: `warn-leaked-on-login` (true), `leak-fallback-url` (по умолчанию GWDG; они просят написать в поддержку перед встраиванием — не сделано).
- PicoLimbo: отключена надпись «You have reached the bottom of the world» (`world.boundaries`).

### Не доделано
- Действия не выполняются у `usage.*`, `status.*`, ответов админу и уведомлений о мультиаккаунтах.
- Ввод пароля из чата без тестов.
- Игрок в limbo падает — причина не разбиралась.
- Не проверялись на безопасность: боты, окна авторизации, Hub HTTP, защита до входа.
- Предложено, не просили: несколько именованных фигур вместо одной (`[ghast] urgent heart`).


## 2026-12-05: настройки по функциям

Настройки и тексты функции лежат в одном файле (`config.yml`, `login/`, `messengers/`, `protection/`, `admin.yml`).
Перенос старых раскладок удалён по просьбе пользователя (плагин ещё не выпущен), `config-version: 1`.
`./gradlew build --offline` проходит. Не сделано: смена языка без потери правок, README, проверка на живом прокси.
