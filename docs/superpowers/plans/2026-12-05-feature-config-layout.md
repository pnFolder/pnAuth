# Раскладка настроек по функциям (этап 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Настройки и тексты каждой функции лежат в одном файле, `texts/` больше нет, старые файлы переносятся сами.

**Architecture:** Меняется только то, что лежит на диске. Модель в памяти (`Config.*`, `Config.TEXTS.*`, `PnAuthYamlConfig`) остаётся, поэтому места использования не трогаются. Каждый новый файл — класс, который собирает существующие разделы настроек и свои `messages`; `PnAuthConfiguration` раздаёт их обратно в модель.

**Tech Stack:** Java 17, Gradle, конфиги pnLibrary (`ConfigScope.yaml`), JUnit.

**Spec:** `docs/superpowers/specs/2026-12-05-baronessauth-parity-design.md`

## Global Constraints

- Всё настраиваемое — классами в коде; комментарии в файлах на русском, шапка: что это, как проверить, с чем связано.
- Работает без Hub и с Hub; Velocity, BungeeCord, Paper (`paper.yml` только на Paper).
- Старые файлы переносятся сами, копии остаются в `old-config/`; значения владельца не теряются.
- Не коммитить и не пушить без просьбы пользователя; подписи Claude не добавлять; чужие незакоммиченные изменения не откатывать.
- Названия, тексты и устройство свои: из BaronessAuth ничего не копировать.

## Review Focus

- Обновление с 1.3.3 одним запуском (две цепочки переноса подряд): значения доходят до новых файлов.
- Перенос прерван на середине (занятый файл, битый YAML): старые файлы целы, повторный запуск доделывает.
- Смена `locale`: отредактированная фраза не заменяется переводом.
- Hub старой версии отдаёт старые имена файлов: прокси не затирает новые, пишет понятную ошибку.
- Ошибка в одном новом файле после `/pnauth reload`: остаётся прошлое рабочее значение.

## Карта файлов

| Новый файл | Настройки (откуда) | `messages` |
|---|---|---|
| `config.yml` | `MainFile`: `locale`, `text-format`, `formats`; разделы `database` (`DatabaseFile`), `network` (`NetworkFile`), `servers` (`ServersFile`), `limbo` (`LimboFile`); `commands`: `auth`, `status`, `shortcuts` | остальной `CommandTexts` |
| `login/password.yml` | `MainFile.LOGIN` без `PASSWORD_ALERTS`, `BEFORE_LOGIN`; команды `register`, `login`, `changepassword`, `logout`, `unregister` | `CommandTexts`: `logout`, `unregister` |
| `login/session.yml` | `LoginMethodsFile.SESSION` | `SessionTexts` |
| `login/premium.yml` | `LoginMethodsFile.PREMIUM` | нет (появятся на этапе 2) |
| `login/2fa.yml` | `LoginMethodsFile.TOTP`; команда `totp` | `TwoFactorTexts` |
| `login/screen.yml` | `MainFile.INTERFACE`, `FiguresFile` | `LoginTexts` |
| `messengers/common.yml` | `MessengersFile.LINK`, `PROTECTION`; команда `link` | `MessengerTexts` |
| `messengers/telegram.yml` | `TELEGRAM`, `TELEGRAM_WIDGET`, `TELEGRAM_RICH`, `TELEGRAM_MINI_APP`, `BANNERS` | `texts/telegram.yml` (`messages`, `buttons`) |
| `messengers/vk.yml`, `discord.yml` | `VK` / `DISCORD` | тексты своего бота |
| `protection/passwords.yml` | `SecurityFile.PASSWORD`, `ATTEMPTS`, `HASHING`; `LOGIN.PASSWORD_ALERTS` | `SecurityTexts`: `result`, `auth` |
| `protection/captcha.yml` | `LoginMethodsFile.CAPTCHA` | `CaptchaTexts` |
| `protection/accounts.yml` | `REJOIN_DELAY`, `NICKNAME`, `ACCOUNTS_PER_IP` | `SecurityTexts.access` |
| `admin.yml` | `MainFile.LOGS` | `AdminTexts` |
| `paper.yml` | без изменений | нет |

Внутри `messages` пути ключей прежние (`messages.auth.wrong-password` = прежний `auth.wrong-password`). Команда captcha, если есть в `CommandsFile`, идёт в `captcha.yml`.

---

### Task 1: Копия и исходное состояние

**Files:** Create: `C:\Users\lpvan\Desktop\pnFolder-repos\backups\pnAuth-before-feature-layout.zip`

- [ ] **Step 1:** Заархивировать pnAuth без `build/` и `.gradle/`. Проверка: архив открывается, в нём есть `shared/src`.
- [ ] **Step 2:** Run: `./gradlew build --offline -q`. Expected: успех. Если нет — остановиться и сообщить пользователю.

### Task 2: Классы новых файлов и их загрузка

**Files:**
- Create: `shared/src/main/java/ru/privatenull/pnauth/config/layout/` — по классу на строку карты (`ConfigYml`, `PasswordYml`, `SessionYml`, `PremiumYml`, `TwoFactorYml`, `ScreenYml`, `MessengersCommonYml`, `TelegramYml`, `VkYml`, `DiscordYml`, `PasswordsYml`, `CaptchaYml`, `AccountsYml`, `AdminYml`)
- Modify: `config/ConfigLayout.java`, `config/PnAuthConfiguration.java`, `config/texts/MessageLayout.java`, `config/texts/Texts.java`, `platform/PnAuthBootstrap.java` (`startBots`)
- Test: `shared/src/test/java/ru/privatenull/pnauth/config/FeatureLayoutTest.java`, `config/texts/MessageTextsTest.java`, `config/ConfigStyleTest.java`

**Interfaces:**
- Produces: `ConfigLayout.FILES` с путями из карты (описания новые); `interface FeatureFile { void applyTo(PnAuthYamlConfig target); }`; `MessageLayout.fileOf(String key)` возвращает путь нового файла; `MessageLayout.FOLDER` удалён.

- [ ] **Step 1: Тесты** в `FeatureLayoutTest`:
  - `createsExactlyTheNewFiles`: в пустой папке после загрузки есть все пути карты, нет `texts/` и `database.yml`.
  - `settingFromFeatureFileReachesModel`: `login/session.yml` `enabled: true` → `model.methods.SESSION.ENABLED == true`.
  - `messageFromFeatureFileReachesTexts`: изменённый `messages.session.*` виден в `texts` модели под прежним ключом.
  - `everyTextKeyHasExactlyOneFile`: каждый ключ `Texts.declared()` лежит ровно в одном файле.
  - `brokenFileKeepsPreviousValue`: испорченный `protection/passwords.yml` при перезагрузке не меняет значения.
- [ ] **Step 2:** Run: `./gradlew :shared:test --offline --tests '*FeatureLayoutTest'`. Expected: FAIL.
- [ ] **Step 3:** Реализовать классы и регистрацию вместо прежних `add(...)` и `texts(...)`. Команды из `CommandsFile` собираются обратно в одну модель.
- [ ] **Step 4:** Run: `./gradlew :shared:test --offline`. Expected: PASS, кроме тестов переноса (Task 3).

### Task 3: Перенос с нынешней раскладки

**Files:**
- Create: `config/legacy/FeatureRelayout.java`
- Modify: `config/PnAuthConfiguration.java` (`relayout`)
- Test: `config/FeatureRelayoutTest.java`, `config/ConfigRelayoutTest.java`

**Interfaces:**
- Produces: `static boolean FeatureRelayout.oldLayout(Path folder)`; `static List<String> FeatureRelayout.run(Path folder)` — записанные файлы. Запускается после `ConfigRelayout`.

- [ ] **Step 1: Тесты:** `movesSettingsAndTexts` (по значению из каждого старого файла, включая `texts/telegram.yml` и `figures.yml`); `chainFrom133` ; `oldFilesGoToOldConfig`; `secondRunDoesNothing`; `brokenOldFileLeavesEverythingInPlace`; `ownTextKeysSurvive` (ключ, которого нет в классе). `config.yml` старой раскладки не считается признаком сам по себе: признак — любой из `database.yml`, `login-methods.yml`, `network.yml`, `texts/`.
- [ ] **Step 2:** Run: `./gradlew :shared:test --offline --tests '*RelayoutTest'`. Expected: FAIL.
- [ ] **Step 3:** Реализовать таблицей «старый файл и ключ → новый файл и ключ». Сначала прочитать всё, потом писать; старые файлы переносить в `old-config/` последним шагом.
- [ ] **Step 4:** Тот же запуск. Expected: PASS.

### Task 4: Все, кто читает файлы по имени

**Files:**
- Modify: `config/HubConfigSync.java`, `hub/.../config/HubProxyFiles.java`, `config/settings/HttpSettings.java` (`loadQuick`), `plugin/.../integration/PnLibraryRuntime.java` (диагностика, скрытие секретов), `PacketEventsBootstrap`, `ChatBot`, `DiscordBot` (пути в сообщениях)
- Test: `HubConfigTest`, `HttpSettingsTest`, `ServerRoutingConfigTest`

**Interfaces:**
- Consumes: `ConfigLayout.FILES`.
- Produces: `HubConfigSync.sharedFiles()` — все файлы раскладки кроме `paper.yml`; разделы `database` и `network` из `config.yml` Hub на прокси не перезаписывает (остаются локальными).

- [ ] **Step 1: Тесты:** `hubNeverOverwritesLocalDatabaseAndNetwork`; `hubRejectsPathOutsideLayout` (`../x.yml`); `oldHubFileNamesAreRefusedWithMessage`; `loadQuickReadsProxyFromConfigYml`.
- [ ] **Step 2:** Run: `./gradlew test --offline`. Expected: новые тесты FAIL.
- [ ] **Step 3:** Реализовать. Затем найти в коде все старые имена (`database.yml`, `servers.yml`, `security.yml`, `login-methods.yml`, `messengers.yml`, `network.yml`, `limbo.yml`, `figures.yml`, `commands.yml`, `texts/`): остаться они могут только в `legacy/`.
- [ ] **Step 4:** Run: `./gradlew build --offline -q`. Expected: успех.

### Task 5: Смена языка и `/pnauth config`

**Files:**
- Create: `config/texts/LocaleSwitch.java`
- Modify: `config/PnAuthConfiguration.java`, `command/ServerAdminCommands.java` (`configFiles`)
- Test: `config/LocaleSwitchTest.java`

**Interfaces:**
- Produces: `static Object LocaleSwitch.resolve(Object fileValue, Object currentDefault, Object otherDefault)` — `currentDefault`, если `fileValue` равно `otherDefault`, иначе `fileValue`; `List<String> PnAuthConfiguration.editedMessages()` в виде `файл → ключ`.

- [ ] **Step 1: Тесты:** `untouchedPhraseFollowsLocale`, `editedPhraseStays`, `switchBackAndForthKeepsEdits`, `editedListedAfterLoad`.
- [ ] **Step 2:** Run: `./gradlew :shared:test --offline --tests '*LocaleSwitchTest'`. Expected: FAIL.
- [ ] **Step 3:** Реализовать; `/pnauth config` показывает карту файлов с описаниями и число изменённых фраз, `/pnauth config texts` — их список. Право прежнее: `pnauth.admin.commands.config`.
- [ ] **Step 4:** Тот же запуск. Expected: PASS.

### Task 6: Документация и проверка вживую

**Files:** Modify: `README.md`, `docs/code-map.md`, `docs/network-architecture.md`, `handoff.md`

- [ ] **Step 1:** Описать новую раскладку и перенос; старые пути заменить.
- [ ] **Step 2:** Run: `./gradlew build --offline -q`. Expected: успех.
- [ ] **Step 3:** Запустить на тестовом прокси с копией настоящей папки настроек: стартует, значения на месте, `old-config/` заполнена. Если запустить негде — сказать пользователю, что вживую не проверено.
