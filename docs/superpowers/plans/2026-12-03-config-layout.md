# Раскладка конфигов pnAuth: план работ

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Перевести конфиги pnAuth на 10 понятных файлов настроек и папку `texts/` с автопереносом старых раскладок.

**Architecture:** `PnAuthYamlConfig` становится набором классов файлов (`config/files/*File.java`), по одному полю на файл. `AuthConfig.fromYaml` читает уже новые классы. Тексты лежат в `texts/*.yml`, загружаются как `ConfigDocument`, `MessageLayout` указывает на эти файлы. Новый `ConfigRelayout` переносит dev-раскладку в новую. Цепочка `LegacyConfigSplit` и `LegacyMessagesSplit` для 1.3.3 запускается перед ним, только если старая раскладка найдена.

**Tech Stack:** Java 17, pnLibrary config API (`ConfigScope.yaml`, `@ConfigComment`, `ConfigDocument`, `Duration`), JUnit 5, Gradle (`./gradlew build --offline -q`).

**Spec:** `docs/superpowers/specs/2026-12-03-config-layout-design.md`

## Global Constraints

- Ключи kebab-case, комментарии по-русски, одна-две строки. В шапке каждого файла через `@ConfigComment` на классе сказано, что в нём лежит.
- Время хранится как `java.time.Duration` и пишется `60s`, `700ms`, `5m`, `24h`. В имени ключа нет единиц.
- Поведение плагина не меняется: значения по умолчанию те же, что сейчас.
- Ничего не коммитить без просьбы пользователя. Никаких `Co-Authored-By`.
- Чужие незакоммиченные изменения в pnLibrary и pnTest не трогать. pnTest не собирать.

## Review Focus

1. Админ правил dev-раскладку (например `security/password.yml: min-length: 12` и свой текст `result.invalid-password`): после переноса оба значения на месте. Тест в задаче 5.
2. Старый `config.yml` 1.3.3 одним файлом: проходит обе ступени и оказывается в новой раскладке. Тест в задаче 5.
3. Админ написал время числом (`timeout: 60`): читается как секунды, не падает. Тест в задаче 1.
4. Повторный запуск после переноса ничего не трогает, `old-config/` не перезаписывается. Тест в задаче 5.
5. `/pnauth reload` после правки `texts/login.yml` применяет новый текст. Тест в задаче 4.

---

### Task 1: pnLibrary — короткое время и служебная строка

**Files:**
- Modify: `pnLibrary/modules/features/config-runtime/src/main/java/org/pnfolder/pnlibrary/config/BuiltInConfigSerializers.java`
- Modify: `pnLibrary/modules/features/config-runtime/src/main/java/org/pnfolder/pnlibrary/config/yaml/YamlMigrationEngine.java` (и место, где вызывается `stampDefaults`)
- Test: `pnLibrary/modules/features/config-runtime/src/test/java/org/pnfolder/pnlibrary/config/DurationFormatTest.java`, поправить `YamlConfigurationsTest` (строка 110)

**Interfaces:**
- Produces: `Duration` в YAML пишется как `60s` / `1h30m` / `700ms` / `0s`. Читаются: составные `1h30m`, число без единиц (секунды), ISO `PT1M`.

- [ ] Тест `durationWritesCompact`: `Duration.ofSeconds(60)` → `"60s"`, `ofMinutes(90)` → `"1h30m"`, `ofMillis(700)` → `"700ms"`, `ZERO` → `"0s"`.
- [ ] Тест `durationReadsForms`: `"1h30m"` → 90 мин, `60` (Integer) → 60 с, `"PT1M"` → 1 мин, `"5m"` → 5 мин.
- [ ] Реализовать: сериализатор `Duration` с `serialize` в составную запись (d, h, m, s, ms), разбор составной записи и голого числа.
- [ ] Тест `noMarkerWithoutSteps`: файл без `ConfigSteps` (или только с базовой версией) не получает `_config-version` и баннер. Файл с шагами получает одну строку `# Служебная строка pnLibrary: номер версии файла. Не меняйте.` и маркер.
- [ ] Реализовать, поправить ожидание в `YamlConfigurationsTest`.
- [ ] `./gradlew apiCheck :distribution:build publishToMavenLocal -q` — проходит (при изменении API — `apiDump`).

### Task 2: Классы файлов настроек и AuthConfig

**Files:**
- Create: `shared/src/main/java/ru/privatenull/pnauth/config/files/` — `MainFile`, `DatabaseFile`, `ServersFile`, `CommandsFile`, `SecurityFile`, `LoginMethodsFile`, `MessengersFile`, `NetworkFile`, `LimboFile`, `PaperFile`
- Modify: `PnAuthYamlConfig.java` (поля = файлы + `Map<String, Object> texts`), удалить `PnAuthMainYamlConfig.java`, `AuthConfig.java`, `PnAuthConfiguration.java`, `ConfigLayout.java` (список новых файлов с описаниями), `AuthConfigSteps.java` (удалить; миграция маршрутов уже есть в `migrateLegacyServers`)
- Modify: `TelegramConfig`, `VkConfig`, `DiscordConfig` (только настройки), `PnAuthBootstrap.startBots` (настройки ботов из `config.messengers()`)
- Test: `AuthConfigTest`, `ServerRoutingConfigTest`, `HttpSettingsTest` — пути и ключи под новую раскладку

**Interfaces:**
- Produces: `PnAuthYamlConfig { MainFile main; DatabaseFile database; ServersFile servers; CommandsFile commands; SecurityFile security; LoginMethodsFile methods; MessengersFile messengers; NetworkFile network; LimboFile limbo; PaperFile paper; Map<String,Object> texts; }`
- Produces: `ConfigLayout.FILES: List<ConfigLayout.File(String path, String description)>` в порядке ниже; `ConfigLayout.TEXTS = "texts/"`.
- Produces: `AuthConfig.messengers()` → `MessengersFile` (боты берут оттуда `telegram`, `vk`, `discord`).

Ключи (старое поле → новое; время — `Duration`):

```
config.yml
  locale
  text-format                      ← messages.format
  login: timeout ← session.timeout-seconds; register-timeout ← session.register-timeout-seconds;
         remind-every ← session.reminder-seconds; password-in-chat ← commands.password-in-chat
  before-login: block-chat; block-movement ← block-horizontal-movement; allowed-commands ← unauthenticated-commands
  interface: dialogs{…как было}; title; actionbar; bossbar{…}; ghast{…} ← formats.ghast
  formats: date{pattern, locale, zone}; duration ← duration-style; list{separator, last-separator}
  logs: folder; rotate-size-mb ← rotate-megabytes; registrations/logins/password-changes{file, console}
database.yml
  type; file; url; connection{host, port (0 = стандартный для type), database, username, password, ssl ← use-ssl, timezone ← server-timezone}
  backup{enabled ← automatic, every ← interval-hours, keep, folder}
servers.yml
  auth; backend; balancer ← balancer-mode; require-auth-before-server; forced-hosts
commands.yml
  auth/register/login/logout/changepassword/totp/unregister/status/link: {enabled, aliases, cooldown ← cooldown-millis, permission}
  shortcuts
security.yml
  password{min-length, max-length, repeat-on-register, forbid-username, forbid-common, forbid-only-digits,
           min-digits, min-letters, forbidden-words,
           leaks{check-on-register ← check-leaked, warn-on-login ← warn-leaked-on-login, min-count ← leak-min-count,
                 url ← leak-check-url, fallback-url ← leak-fallback-url, timeout ← leak-check-timeout-millis, cache-size ← leak-cache-size}}
  attempts{max ← max-attempts, lockout ← lockout-seconds, ip-ban ← ban-on-failed-login, ip-ban-time ← ban-seconds}
  rejoin-delay{after-failed-login ← rejoin-delay-seconds, after-play ← rejoin-delay-after-play-seconds}
  nickname{pattern ← username-pattern, check-on-join, require-original-case}
  accounts-per-ip{max-online, max-registered, ignore-ips ← excluded-ips, show-names ← show-account-names, recent-days,
                  alerts{enabled ← notify-admins, from ← notify-from, on-register ← notify-on-register, on-refused ← notify-on-refused}}
  hashing{algorithm, pbkdf2-iterations, bcrypt-cost, argon2{iterations, memory-kb, parallelism}}
login-methods.yml
  session{enabled ← restore-on-same-ip, lifetime ← lifetime-minutes, ignore-ips ← disabled-ips, client{…, wait ← wait-seconds}}
  premium{enabled}
  totp{enabled, max-attempts, lockout ← lockout-seconds, setup-time ← setup-lifetime-seconds, issuer, recovery-codes}
  captcha{enabled, modes, answer-time ← protection.answer-seconds,
          protection{enabled, max-failures, window ← window-minutes, block-times ← block-seconds, forget-after ← forget-hours, free-rerolls, ignore-ips ← exempt-ips},
          map{…как было}, chat{tasks ← types, styles}}
messengers.yml
  link{remind, remind-after ← remind-delay-seconds, required-on-servers ← require-link-servers, bypass-permission ← require-link-bypass-permission}
  telegram{enabled, token, api-url, max-accounts ← max-accounts-per-chat, code-lifetime ← link-code-minutes, login-timeout ← login-timeout-seconds}
  vk{тот же набор + group-id, api-version}; discord{тот же набор}
network.yml
  proxy{address ← proxy, services{telegram, discord, vk, leak-check, hub, downloads: true/false/адрес}, timeout ← connect-timeout-seconds, headers ← proxy-headers}
  cluster{mode, node-id, redis{uri, stream}, hub{url, client-id, client-secret, timeout ← connect-timeout-millis}}
limbo.yml
  как network/limbo.yml
paper.yml
  waiting-point ← teleport; after-login{destination, delay ← delay-millis, world, x…pitch} ← success-teleport; block ← restrictions
```

- [ ] Поправить тесты `AuthConfigTest`, `ServerRoutingConfigTest`, `HttpSettingsTest` под новые пути и ключи. Новый тест `freshFolderCreatesNewLayout`: чистая папка → есть ровно файлы из `ConfigLayout.FILES` (без `paper.yml` на прокси), нет `security/`, `methods/`, `system/`, `network/`, `messengers/`; в `config.yml` нет `config-version` и `texts:`.
- [ ] Тест `numberWithoutUnitIsSeconds`: `login-methods.yml` с `totp: {lockout: 90}` → `totpLockout()` = 90 с.
- [ ] Создать классы файлов, переписать `PnAuthYamlConfig`, `AuthConfig.fromYaml`, `PnAuthConfiguration` (регистрирует `ConfigLayout.FILES`; `paper.yml` — только если передан флаг `paperPlatform`).
- [ ] Перенести настройки ботов в `MessengersFile`, бот собирается из настроек и текстов (задача 3).
- [ ] Обновить пути в сообщениях: `ChatBot` (`messengers.yml`, `network.yml`), `DiscordBot`, `AuthConfig` («network/proxy.yml» → «network.yml»), `PnLibraryRuntime` (диагностика `limbo.yml`, `network.yml`), `PacketEventsBootstrap` (`network.yml`, ключ `proxy.address`).
- [ ] `./gradlew :shared:test --offline -q` — тесты задачи проходят.

### Task 3: Тексты в texts/

**Files:**
- Modify: `MessageLayout.java` (RULES → `texts/*.yml`, `FALLBACK = "texts/commands.yml"`, `ADMIN = "texts/admin.yml"`), `PnAuthConfiguration.java` (файлы текстов как `ConfigDocument`), `AuthConfig.texts`
- Create: `verification/bot/BotTextsFile.java` (`BotTexts messages; BotButtons buttons`)
- Test: `MessageTextsTest`

**Interfaces:**
- Produces: `MessageLayout.TEXT_FILES: List<String>` = `texts/login.yml, texts/security.yml, texts/2fa.yml, texts/captcha.yml, texts/session.yml, texts/messengers.yml, texts/commands.yml, texts/admin.yml`; бот: `texts/telegram.yml`, `texts/vk.yml`, `texts/discord.yml`.
- Правила: всё из нынешних `ConfigLayout.MAIN`, `servers.yml`, `database.yml` → `texts/login.yml` (экран входа и доступ), кроме `admin.backup.` → `texts/admin.yml`; `security/*` → `texts/security.yml`; `methods/totp` → `texts/2fa.yml`; `methods/captcha` → `texts/captcha.yml`; `methods/session` → `texts/session.yml`; `messengers/link` → `texts/messengers.yml`.

- [ ] Тест `everyKeyHasTextFile`: каждый ключ встроенного перевода попадает в файл из `TEXT_FILES`. Тест `textFileHasNoWrapper`: `texts/2fa.yml` начинается с раздела, а не с `texts:`.
- [ ] Тест `botTextsSeparate`: `messengers.yml` не содержит `texts`/`buttons`, `texts/telegram.yml` содержит `messages:` и `buttons:`.
- [ ] Реализовать. Удалить `TextSection` и поля `texts` из классов настроек. `@Deprecated AuthMessagesConfiguration` удалить, если на него нет ссылок.
- [ ] `./gradlew :shared:test --offline -q` — проходит.

### Task 4: Перезагрузка и просмотр

**Files:**
- Modify: места, где `/pnauth config` или reload перечисляют файлы (`grep -rn "documents()" shared`)
- Test: `MessageTextsTest.reloadPicksUpEditedText`

- [ ] Тест `reloadPicksUpEditedText`: загрузить, переписать `welcome.unregistered` в `texts/login.yml`, `reload()` → новый текст в `AuthConfig.texts()`.
- [ ] Реализовать: `documents()` возвращает файлы настроек и текстов. Список в команде показывает файл и описание из `ConfigLayout`.
- [ ] `./gradlew :shared:test --offline -q`.

### Task 5: Перенос старых раскладок

**Files:**
- Create: `shared/src/main/java/ru/privatenull/pnauth/config/ConfigRelayout.java`
- Modify: `PnAuthConfiguration` (порядок: если `ConfigRelayout.oldLayout(folder)` → `LegacyConfigSplit` + `LegacyMessagesSplit` + `nestTexts` → `ConfigRelayout.run`), `LegacyConfigSplit` (пути старой раскладки — в своей константе `OLD_PARTS`, а не в `ConfigLayout`)
- Test: `shared/src/test/java/ru/privatenull/pnauth/config/ConfigRelayoutTest.java`

**Interfaces:**
- Produces: `static boolean ConfigRelayout.oldLayout(Path folder)` — в `config.yml` есть `config-version` или есть хоть один из старых файлов (`security/`, `methods/`, `system/`, `network/`, `messengers/link.yml`, `messages/`).
- Produces: `static List<String> ConfigRelayout.run(Path folder) throws IOException` — новые файлы, в которые что-то перенесено.

Алгоритм: прочитать каждый старый файл (SafeYaml). По таблице из задачи 2 (старый файл + старый ключ → новый файл + новый ключ) собрать значения. Время из целых чисел перевести в строку с единицей старого ключа (`-seconds` → `s`, `-millis` → `ms`, `-minutes` → `m`, `-hours` → `h`). Секции `texts` разложить по `MessageLayout.fileOf`. Боты: настройки → `messengers.yml`, `texts`/`buttons` → `texts/<бот>.yml` как `messages`/`buttons`. Записать новые файлы, только если их ещё нет (иначе дописать недостающие ключи). Старые файлы перенести в `old-config/` с той же относительной дорожкой. Если `old-config/<файл>` уже есть — добавить суффикс времени.

- [ ] Тест `devLayoutMoves`: dev-папка с `security/password.yml {min-length: 12, texts: {result: {invalid-password: X}}}`, `methods/totp.yml {lockout-seconds: 90}`, `commands.yml {login: {cooldown-millis: 1500}}` → `security.yml password.min-length: 12`, `login-methods.yml totp.lockout: 90s`, `commands.yml login.cooldown: 1500ms`, `texts/security.yml` содержит X, `old-config/security/password.yml` есть, `security/` нет.
- [ ] Тест `release133Moves`: единый `config.yml` 1.3.3 с `security.password.min-length: 10` → `security.yml password.min-length: 10`.
- [ ] Тест `secondRunTouchesNothing`: второй запуск не меняет файлы и `old-config/`.
- [ ] Тест `botsMove`: `messengers/telegram.yml {enabled: true, token: t, link-code-minutes: 7, texts: {…}}` → `messengers.yml telegram {enabled: true, token: t, code-lifetime: 7m}`, `texts/telegram.yml messages` = те тексты.
- [ ] Реализовать.
- [ ] `./gradlew build --offline -q` — проходит.

### Task 6: README, dependencies.yml, проверка на сервере

**Files:**
- Modify: `README.md` (раздел «Настройки»: дерево файлов, что где, примеры времени, `network.yml` с форматами адреса прокси — закрывает п.1 из handoff), `plugin/.../PacketEventsBootstrap.java` (комментарии `dependencies.yml` по-русски), `handoff.md` (новое состояние)

- [ ] Обновить README и handoff.
- [ ] Собрать: pnLibrary `./gradlew apiCheck :distribution:build publishToMavenLocal -q`, pnAuth `./gradlew build --offline -q`.
- [ ] Положить jar в `C:\Users\lpvan\Downloads\Server\Velocity\plugins`. Прогнать перенос на копии нынешней папки `pnauth` (временная папка, `ConfigRelayout.run` через тест или запуск) и показать пользователю получившиеся файлы.
