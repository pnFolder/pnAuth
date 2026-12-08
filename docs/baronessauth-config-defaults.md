# BaronessAuth: дефолтные значения и комментарии конфига (авто-извлечено, 2026-12-08)

Дополняет `baronessauth-config-map.md` (там только имена). Извлечено тем же методом (строки в
constant pool, которые R8 не трогает), но для дефолтов — по синтетическому `kotlinx.serialization`
конструктору с битовой маской `n2`, где каждый бит соответствует отсутствующему аргументу (его
позиция = порядок поля из `addElement`). Удалось разобрать **дефолты для 101 из 187 классов** и
**текст комментария (`@YamlHeader`) для 18** (это ожидаемо меньше — комментарий такого вида
есть только у корневых классов файлов настроек, не у каждой вложенной секции). Для остальных 86
классов без дефолтов — либо у них нет полей с значением по умолчанию (все обязательные), либо
скрипт не распознал синтетический конструктор (не разбирался вручную почему именно — следующий шаг,
если понадобится 100% покрытие). Значение вида `t11`/`i11` и т.п. означает "вложенный объект со
своими дефолтами" (сам объект создаётся как `new <Тип>(null, null, 3, null)` — все его поля тоже по
умолчанию) — такие не разворачивались рекурсивно в этом проходе.

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.Database`

**Дефолты:**

- `maxThreads` = `-1`
- `connectionArgs` = `CollectionsKt.emptyList()`
- `enableMariadbRecognition` = `true`
- `maxConnectionLifetime` = `Duration.ofMinutes(15L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DateFormat`

**Комментарий:**
```
┌────────────────────────────────
│ Продвинутые настройки BaronessAuth.
│ 
│ Сюда попадают только небольшие настройки, которые некуда направить.
│ Большая часть настроек находится в других файлах.
│ 
│ В отличие от general.yml, в этом файле перечислены настройки, которые редко меняют.
└────────────────────────────────


```

**Дефолты:**

- `pattern` = `"dd-MM-yyyy HH:mm"`
- `locale` = `Locale.forLanguageTag("ru-RU")`
- `zone` = `ZoneId.of("Europe/Moscow")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DefaultPlayerParameters`

**Дефолты:**

- `2fa` = `true`
- `notifications` = `true`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DelayBeforeSendingFirstVisuals`

**Дефолты:**

- `chat` = `Duration.ofMillis(500L)`
- `title` = `Duration.ZERO`
- `bossBar` = `Duration.ofMillis(1500L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.GenericHttpClient`

**Дефолты:**

- `timeout` = `rp2`
- `proxy` = `cX2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.GeoLite`

**Дефолты:**

- `unknownCountry` = `"неизвестная страна"`
- `unknownCity` = `"неизвестный город"`
- `locales` = `CollectionsKt.listOf("ru", "en")`
- `cache` = `t11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.SmartListSeparators`

**Дефолты:**

- `normal` = `", "`
- `last` = `" и "`

## `io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Общие настройки BaronessAuth.
│ 
│ Сюда попадают только небольшие настройки, которые некуда направить.
│ Большая часть настроек находится в других файлах.
└────────────────────────────────

----------------------------------------------------------------------
```

**Дефолты:**

- `database` = `n3`
- `servers` = `m2`
- `permissionManagement` = `c2`
- `automaticBackup` = `t11`
- `linkReminder` = `d2`
- `generalLogs` = `i11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.PermissionManagement`

**Дефолты:**

- `enabled` = `true`
- `preserveBeforeLogin` = `SetsKt.emptySet()`
- `revokeAfterLogin` = `SetsKt.emptySet()`

## `io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers`

**Дефолты:**

- `auth` = `CollectionsKt.listOf("auth")`
- `lobby` = `CollectionsKt.listOf("lobby")`
- `embeddedServers` = `MapsKt.mapOf(TuplesKt.to("auth", map))`
- `requireLink` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers.RequireLink`

**Дефолты:**

- `list` = `CollectionsKt.listOf("super-duper-secure-server")`
- `allowedLinkMethods` = `SetsKt.emptySet()`
- `message` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы должны иметь привязку, чтобы войти на этот сервер.\n\nИспользуйте /link, чтобы привязаться.\nИли /premium, если у вас есть лицензия Minecraft.")`
- `bypassPermission` = `t11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.BackupLoad`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("backup load <gray><файл></gray>")`
- `progress` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" Загрузка бекапа ", object, 0, 4, null)`
- `success` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" ✔ Бекап загружен ", object2, 0, 4, null)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindLoginByPlayer`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("find login by player " + io.github.blackbaroness.baronessauth.bungee.S.R("<игрок>"))`
- `navigation` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindPlayerByIp`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("find player by ip <gray><адрес></gray>")`
- `navigation` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindPlayerByIp.Navigation`

**Дефолты:**

- `pageSize` = `io.github.blackbaroness.baronessauth.bungee.S.Code("backup info <gray><файл></gray>")`
- `header` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" Данные о бекапе ", object, 0, 4, null)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.Migrate`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("migrate <gray><источник></gray>")`
- `unknownMigration` = `"<red>Неизвестный источник миграции '<input>'. Доступны: <sources>."`
- `expectedFail` = `"<red>Миграция не удалась: <message>."`
- `unexpectedFail` = `"<red>Миграция не удалась. Проверьте логи, чтобы узнать подробнее."`
- `progress` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" Импорт из <source>       ", object, 0, 4, null)`
- `success` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" ✔ Создан бекап из данных <source> ", object2, 0, 4, null)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerDelete`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> delete")`
- `kickReason` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#EBCF13>Ваша регистрация была удалена, поэтому вам нужно перезайти</color>")`
- `success` = `"<color:#36FC26>Вы успешно удалили регистрацию игрока <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerInfo`

**Комментарий:**
```
┌────────────────────────────────
│ Команда /auth (/baronessauth).
│ Право: BaronessAuth.command.auth.
│ Предназначена для админов.
│
│ Так как команд очень много, детальную настройку каждой субкоманды я убрал - чтобы конфиг не был на тысячу строк.
└────────────────────────────────
```

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> info")`
- `output` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" Информация об игроке ", stringArray, 0, 4, null)`
- `premiumYes` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)io.github.blackbaroness.baronessauth.bungee.S.i("да"))`
- `premiumNo` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>нет")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerLogout`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> logout")`
- `kickReason` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#36FC26>Ваша сессия сброшена.</color>")`
- `success` = `"<color:#36FC26>Вы успешно сбросили сессию игрока <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerRegister`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> register")`
- `success` = `io.github.blackbaroness.baronessauth.bungee.S.Code(" Игрок зарегистрирован ", stringArray2, 0, 4, null)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetDiscord`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> set discord <gray><id или null></gray>")`
- `success` = `"<color:#36FC26>Вы успешно установили Discord ID '<id>' игроку <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetPassword`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> set password <gray><пароль></gray>")`
- `success` = `"<color:#36FC26>Вы успешно сменили пароль игроку <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetPremium`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> set premium <gray><true/false></gray>")`
- `success` = `"<color:#36FC26>Вы успешно переключили режим лицензии на <value> игроку <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetTelegram`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> set telegram <gray><id или null></gray>")`
- `success` = `"<color:#36FC26>Вы успешно установили Telegram ID '<id>' игроку <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetVk`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("player <gray><игрок></gray> set vk <gray><id или null></gray>")`
- `success` = `"<color:#36FC26>Вы успешно установили VK ID '<id>' игроку <target>.</color>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.Reload`

**Дефолты:**

- `help` = `io.github.blackbaroness.baronessauth.bungee.S.Code("reload")`
- `failure` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)io.github.blackbaroness.baronessauth.bungee.S.Code(" Перезагрузка ", stringArray, 0, 4, null))`
- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)io.github.blackbaroness.baronessauth.bungee.S.Code(" Перезагрузка ", stringArray4, 0, 4, null))`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.UnsafeDeveloperCommands`

**Дефолты:**

- `enabled` = `false`
- `helpEmbeddedServersInfo` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev embedded-servers-info")`
- `helpKillEmbeddedServer` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev kill-embedded-server")`
- `helpInternalEventSubscribersInfo` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev internal-event-subscribers-info")`
- `helpCreateRandomAssProfiles` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev create-random-ass-profiles <gray><количество></gray>")`
- `helpCreateRandomAssLogins` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev create-random-ass-logins <gray><количество></gray> <gray><игрок></gray>")`
- `helpFixLimboAuthSha256PasswordsFalselyRecognizedAsBcrypt` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev fix-limboauth-sha256-passwords-falsely-recognized-as-bcrypt")`
- `setTelegram2faFalseForEveryone` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev set-telegram-2fa-false-for-everyone")`
- `setVk2faFalseForEveryone` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev set-vk-2fa-false-for-everyone")`
- `setDiscord2faFalseForEveryone` = `io.github.blackbaroness.baronessauth.bungee.S.Code("dev set-discord-2fa-false-for-everyone")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.ChangePasswordCommandConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Команда /changepassword [старый пароль] [новый пароль].
│ Она позволяет игроку сменить собственный пароль.
└────────────────────────────────
```

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("changepassword")`
- `cooldown` = `Duration.ofSeconds(3L)`
- `permissions` = `CollectionsKt.emptyList()`
- `arguments` = `t11`
- `messages` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.ChangePasswordCommandConfiguration.Messages`

**Дефолты:**

- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<green>Ваш пароль был изменен.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.LinkCommandConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Команда /link [сервис].
│ Она позволяет игроку привязать свой аккаунт к какому-то из включённых сервисов (VK, Telegram, Discord и т.д.).
│ Если у вас не включены никакие сервисы, команда автоматически исчезнет.
└────────────────────────────────
```

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("link")`
- `cooldown` = `Duration.ofMillis(700L)`
- `permissions` = `CollectionsKt.emptyList()`
- `arguments` = `t11`
- `messages` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.LinkCommandConfiguration.Messages`

**Дефолты:**

- `availableServices` = `"<yellow>Доступные сервисы: <white><services></white></yellow>\n<yellow>Введите <white>/link [сервис]</white> для привязки.</yellow>"`
- `noAvailableServices` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<green>У вас уже есть все возможные привязки!")`
- `unknownCode` = `"<red>Неизвестный код. Может, вы хотели отправить его боту, а не сюда?"`
- `unknownService` = `"<red>Неизвестный сервис '<input>'. Доступны: <white><services></white>."`
- `alreadyLinked` = `"<red>Вы уже привязаны к сервису <service>!"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.LogoutCommandConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Команда /logout.
│ Она позволяет сбросить свою сессию,
│ то есть отключить автоматический вход при следующем подключении.
│ 
│ У этого действия есть побочный эффект - последняя дата входа игрока в /auth stats nick исчезает.
└────────────────────────────────
```

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("logout")`
- `cooldown` = `Duration.ofSeconds(10L)`
- `permissions` = `CollectionsKt.emptyList()`
- `messages` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.LogoutCommandConfiguration.Messages`

**Дефолты:**

- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<green>Ваша сессия сброшена.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Общие настройки команд.
└────────────────────────────────


```

**Дефолты:**

- `messages` = `r3`
- `checkingPasswordTitleAnimation` = `n3`
- `shortcuts` = `MapsKt.mapOf(TuplesKt.to("vk", "link vk"), TuplesKt.to("vkontakte", "link vk"), TuplesKt.to("tg", "link telegram"), TuplesKt.to("telegram", "link telegram"), TuplesKt.to("discord", "link discord"))`
- `progressBar` = `i11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.Messages`

**Дефолты:**

- `playerOnly` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Эта команда может быть выполнена только игроком.")`
- `permission` = `"<red>Недостаточно прав (<permission>)."`
- `cooldown` = `"<red>Подождите <duration>, прежде чем использовать эту команду."`
- `unknownBackupFile` = `"<red>Бекап-файла '<input>' не существует."`
- `invalidBackupFile` = `"<red>Бекап-файл '<input>' некорректный."`
- `specifyBackupFile` = `"имя бекап-файла (с расширением) в папке backups"`
- `unknownMigrationSource` = `"<red>Источника миграции '<input>' не существует. Доступны: <gray><variants></gray>."`
- `targetPlayerMustBeOffline` = `"<red>Указанный игрок, <target>, должен быть оффлайн."`
- `targetPlayerIsNotRegistered` = `"<red>Указанный игрок, <target>, не зарегистрирован."`
- `targetPlayerIsAlreadyRegistered` = `"<red>Указанный игрок, <target>, уже зарегистрирован."`
- `processMayTakeAWhile` = `"<gray>Этот процесс может занять некоторое время...."`
- `invalidIpAddress` = `"<red>Некорректный IP-адрес: <input>"`
- `invalidNumber` = `"<red>'<input>' это не число."`
- `temporaryCodeRateLimit` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Подождите, прежде чем запрашивать новый временный код!")`
- `previousCommandExecutionStillActive` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Прошлый вызов команды ещё активен!")`
- `slowOperation` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<yellow>Это может занять некоторое время...")`
- `invalidUsageHeader` = `"<red>[<cause>: <input>]</red> <gray>Использование:</gray>"`
- `invalidUsageEntry` = `"<gray><schematic>"`
- `invalidUsageCauses` = `MapsKt.mapOf(TuplesKt.to(InvalidUsage.Cause.INVALID_ARGUMENT, MiniMessageComponentKt.getAsMiniMessageComponent((String)"Неправильный аргумент")), TuplesKt.to(InvalidUsage.Cause.MISSING_ARGUMENT, MiniMessageComponentKt.getAsMiniMessageComponent((String)"Аргумент отсутствует")), TuplesKt.to(InvalidUsage.Cause.UNKNOWN_COMMAND, MiniMessageComponentKt.getAsMiniMessageComponent((String)"Неизвестная команда")), TuplesKt.to(InvalidUsage.Cause.MISSING_PART_OF_ARGUMENT, MiniMessageComponentKt.getAsMiniMessageComponent((String)"Отсутствует часть аргумента")), TuplesKt.to(InvalidUsage.Cause.TOO_MANY_ARGUMENTS, MiniMessageComponentKt.getAsMiniMessageComponent((String)"Слишком много аргументов")))`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.ProcessingPassword`

**Дефолты:**

- `animationSpeed` = `java.time.Duration.ofSeconds(Duration.getInWholeSeconds-impl(l), Duration.getNanosecondsComponent-impl(l))`
- `parts` = `SequencesKt.toList(SequencesKt.map(SequencesKt.map(SequencesKt.sequenceOf(list, d, object, d2, d3, d4, d5, d6, d7, d8, d9), N::Code), N::Code))`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.ProgressBar`

**Дефолты:**

- `segmentCount` = `36`
- `segmentFilled` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#00ff0d>■")`
- `segmentEmpty` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#a6a6a6>□")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.UnregisterCommandConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Команда /unregister [текущий пароль].
│ Она позволяет игроку удалить свой аккаунт.
│ Это удаляет все данные BaronessAuth о нём (пароль, привязки и так далее), но его игровой прогресс останется.
└────────────────────────────────
```

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("unregister")`
- `cooldown` = `Duration.ofSeconds(5L)`
- `permissions` = `CollectionsKt.listOf("BaronessAuth.command.unregister")`
- `arguments` = `t11`
- `messages` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.commands.UnregisterCommandConfiguration.Messages`

**Дефолты:**

- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<green>Ваша регистрация удалена.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.BypassAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Этот способ аутентификации позволяет вам написать свой быстрый вход через Java API.
│ 
│ Если у вас нет плагинов, которые обеспечивают подобную функцию, вам не следует это включать.
| Подробнее: https://blackbaroness.github.io/docs/pages/baronessauth/guide/api/bypass.html
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `false`
- `delay` = `r3`
- `displayName` = `"bypass"`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.BypassAuthMethodConfiguration.Delay`

**Дефолты:**

- `mode` = `CV.DEFAULT`
- `minimum` = `Duration.ofSeconds(2L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки одного из самых интересных методов аутентификации - бот Discord.
│
│ Его интерфейс знаком многим игрокам, а функции достаточно широки: 2FA, настройки, уведомления и так далее.
│
│ [!] Для настройки вам стоит следовать гайду, это займёт всего пару минут:
│ https://blackbaroness.github.io/docs/pages/baronessauth/guide/discord.html
│
│ Поддерживается форматирование, чтобы, например, делать текст **жирным**:
│ https://support.discord.com/hc/en-us/articles/210298617-Markdown-Text-101-Chat-Formatting-Bold-Italic-Underline
│
│ Этот метод хорошо переносит /auth reload - вы можете даже сменить токен, не перезагружая прокси.
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `false`
- `displayName` = `"2FA в Discord"`
- `bot` = `r3`
- `link` = `i11`
- `inGameMessages` = `n3`
- `login` = `d2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.RequireServerMembership`

**Дефолты:**

- `enabled` = `false`
- `serverIds` = `SetsKt.setOf(1271734438774177864L)`
- `message` = `"⛔ Для использования бота вы должны быть членом сервера <вставьте своё>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.SetNameAfterLink`

**Дефолты:**

- `enabled` = `false`
- `serverIds` = `SetsKt.setOf(1271734438774177864L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.SetRoleAfterLink`

**Дефолты:**

- `enabled` = `false`
- `serverIdToRoleId` = `MapsKt.mapOf(TuplesKt.to(1271734438774177864L, 1407079838207971409L))`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Link`

**Дефолты:**

- `acceptNew` = `false`
- `maxLinksPerAccount` = `SetsKt.setOf(1271734438774177867L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login`

**Дефолты:**

- `before` = `n3`
- `afterFull` = `t11`
- `afterPartial` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.Before.Message`

**Дефолты:**

- `enabled` = `false`
- `rate` = `java.time.Duration.ofSeconds(4L)`
- `contents` = `arrayList.iterator()`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.Before.Timeout`

**Дефолты:**

- `maximumTime` = `java.time.Duration.ofMinutes(2L)`
- `kickMessage` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы не успели подтвердить вход в боте Discord вовремя.")`
- `bossbar` = `d52`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Disable2fa`

**Дефолты:**

- `label` = `"❌ ВЫКЛ 2FA"`
- `success` = `"⭕ Вы выключили 2FA для <name>.\n\nТеперь этот бот не будет требовать никаких подтверждений при попытке входа на ваш аккаунт."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.DisableNotifications`

**Дефолты:**

- `label` = `"❌ ВЫКЛ уведомления"`
- `success` = `"⭕ Вы выключили уведомления для <name>.\n\nТеперь бот не будет уведомлять вас, когда на ваш аккаунт успешно вошли."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.DisableSessions`

**Дефолты:**

- `label` = `"❌ ВЫКЛ сессии"`
- `success` = `"⭕ Вы выключили сессии для <name>.\n\nТеперь ваш вход всегда будет требовать аутентификации, даже если вы входите с того же IP адреса."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Enable2fa`

**Дефолты:**

- `label` = `"✅ ВКЛ 2FA"`
- `success` = `"✔ Вы включили 2FA для <name>.\n\nТеперь, при попытке входа на ваш аккаунт, этот бот будет требовать подтверждение."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.EnableNotifications`

**Дефолты:**

- `label` = `"✅ ВКЛ уведомления"`
- `success` = `"✔ Вы включили уведомления для <name>.\n\nТеперь бот будет уведомлять вас, когда на ваш аккаунт успешно вошли."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.EnableSessions`

**Дефолты:**

- `label` = `"✅ ВКЛ сессии"`
- `success` = `"✔ Вы включили сессии для <name>.\n\nТеперь вы можете мгновенно входить на сервер, если недавно уже входили с того же IP адреса."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Help`

**Дефолты:**

- `label` = `"📞 Помощь"`
- `message` = `"Нажмите, чтобы обратиться за помощью:"`
- `urlButton` = `"📞 Обратиться за помощью"`
- `url` = `"https://blackbaroness.github.io/docs/pages/baronessauth/default_help_link"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Kick`

**Дефолты:**

- `label` = `"💢 Кикнуть"`
- `success` = `"💢 Вы кикнули <name>."`
- `targetOffline` = `"❌ На сервере сейчас нет <name>."`
- `kickReason` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Владелец аккаунта кикнул вас из бота привязки.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.ResetPassword`

**Дефолты:**

- `label` = `"🔐 Сброс пароля"`
- `inProgress` = `"🔐 Генерируем пароль для <name>... ⏳"`
- `success` = `"🔐 Новый пароль для <name>: <password>"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Settings`

**Дефолты:**

- `label` = `"⚙ Настройки"`
- `open` = `"⚙ Вы открыли меню настроек."`
- `close` = `"⚙ Вы закрыли меню настроек."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Status`

**Дефолты:**

- `label` = `"📑 Статус"`
- `output` = `"👤 Аккаунт: <name> — <online>\n\n📅 Последний вход: <last_login_date>\n🌍 Последний IP: <last_ip> (<last_ip_city>, <last_ip_country>)\n\n<notifications>\n\n<2fa>\n\n<sessions>\n\n<block>"`
- `online` = `r7`
- `notifications` = `r8`
- `2fa` = `r9`
- `sessions` = `r10`
- `block` = `r11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.ToggleBlock`

**Дефолты:**

- `label` = `"⛔ Блокировка"`
- `success` = `"️️️⛔️ Вы переключили блокировку <name>, теперь она <status>.\n\nЗаблокированный аккаунт не сможет входить на сервер, пока вы его не разблокируете."`
- `enabled` = `"включена (вход запрещён)"`
- `disabled` = `"выключена (вход разрешён)"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Unlink`

**Дефолты:**

- `label` = `"⭕ Отвязка"`
- `confirmationDescription` = `"⚠ Это действие необратимо!"`
- `confirmationYes` = `"⭕ Я хочу отвязать <name>."`
- `confirmationNo` = `"🟢 Нет, не хочу."`
- `success` = `"⭕ Вы отвязали <name> от этого аккаунта."`
- `cancel` = `"Вы решили не отвязывать <name> от этого аккаунта."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки самого типичного способа аутентификации — по паролю.
│ Здесь всё, что касается /register и /login.
│ 
│ Этот способ — единственный, что позволяет зарегистрироваться.
│ Отключив его, вы запретите незарегистрированным игрокам заходить на сервер.
└────────────────────────────────

```

**Дефолты:**

- `enabled` = `true`
- `displayName` = `"пароль"`
- `registration` = `i11`
- `login` = `n3`
- `experimental` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Command`

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("login", "l")`
- `cooldown` = `java.time.Duration.ofMillis(700L)`
- `arguments` = `t11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Messages`

**Дефолты:**

- `noNeed` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вам не нужно вводить пароль.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Before.Message`

**Дефолты:**

- `enabled` = `false`
- `rate` = `java.time.Duration.ofSeconds(4L)`
- `contents` = `arrayList.iterator()`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Command`

**Дефолты:**

- `aliases` = `CollectionsKt.listOf("register", "reg")`
- `cooldown` = `java.time.Duration.ofMillis(700L)`
- `arguments` = `t11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Messages`

**Дефолты:**

- `passwordsDoNotMatch` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Пароли не совпадают.")`
- `noNeed` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы уже зарегистрированы.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки самого удобного способа аутентификации - через вход с лицензионного аккаунта.
│ 
│ Из-за технических ограничений, заложенных Mojang в клиент игры, нельзя узнать, входит игрок с лицензии или нет.
│ Когда игрок подключается к серверу, мы можем послать один из двух пакетов:
│ — Требование Mojang аккаунта (если клиент пиратский, он САМ кикнется от такого пакета)
│ — Одобрение входа (сразу пустит любой клиент, пиратский или лицензионный)
│ Из-за этого ограничения невозможно убрать регистрацию для лицензионных игроков, потому что мы никак не можем
│ узнать, с лицензии ли они зашли.
│ 
│ Некоторые плагины решают это довольно спорным методом: требуют лицензию для всех лицензионных ников.
│ Я считаю, что это глупая затея: большинство игроков - пираты, и они часто используют лицензионные ники (для скина или просто случайно).
│ 
│ В качестве решения, я предлагаю такую схему:
│ 1. Все игроки проходят регистрацию, всегда.
│ 2. После регистрации игрок может ввести /license, которая объяснит ему, что делать.
│ 3. При следующем входе у игрока потребуют Mojang аккаунт (тот самый кикающий пакет):
│ ——— Если игрок сам кикнется, значит, он вошёл с пиратки - процесс отменён, он вновь пират.
│ ——— Если игрок успешно войдёт, плагин запомнит его как владельца лицензии, и будет всегда приветствовать тем пакетом.
│ Таким образом игроки с лицензией могут за 30 секунд навсегда отказаться от пароля и 2FA.
│ Уведомления от привязок всё ещё будут приходить, привязки останутся для контроля аккаунта, просто без 2FA.
│ 
│ Введя эту команду повторно, игрок может отключить режим лицензии - следующий вход уже будет, как у всех пиратов.
│ 
│ Почему это называется "премиум", а не "лицензия"?
│ В СНГ из-за повсеместного пиратства прижилось такое название, поэтому я использую его для упрощения понимания.
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `true`
- `displayName` = `"лицензию"`
- `command` = `t11`
- `enabling` = `i11`
- `disabling` = `n3`
- `login` = `d2`
- `requireLink` = `c2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Disabling`

**Дефолты:**

- `warning` = `"<color:#ff8d0a>╔</color>\n<color:#ff8d0a>╠</color>        <u>Переключение в режим <b><color:#ff8d0a>ПИРАТА</color></b></u>\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color> 1. Вы сможете входить как с пиратки, так и с лицензии\n<color:#ff8d0a>╠</color> 2. У вас снова появятся пароли, 2FA и прочие проверки\n<color:#ff8d0a>╠</color> 3. Вы сможете вернуться к лицензии, введя <u><color:#ff8d0a>/premium</color></u>\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color>  Нажмите <color:#ff8d0a><click:run_command:'<callback>'>СЮДА</click></color>, чтобы продолжить.\n<color:#ff8d0a>╚</color>"`
- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#ff8d0a>╔</color>\n<color:#ff8d0a>╠</color> <b>Вы переключились в режим <color:#ff8d0a>ПИРАТА</color>!\n<color:#ff8d0a>╚</color>")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Enabling`

**Дефолты:**

- `warning` = `"<color:#ff8d0a>╔</color>\n<color:#ff8d0a>╠</color>        <u>Переключение в режим <b><color:#ff8d0a>ЛИЦЕНЗИИ</color></b></u>\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color> 1. Вы больше не сможете заходить с пиратки\n<color:#ff8d0a>╠</color> 2. Это полностью избавит вас от паролей и 2FA\n<color:#ff8d0a>╠</color> 3. Вы сможете вернуться к пиратке, введя <u><color:#ff8d0a>/premium</color></u>\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color>  Нажмите <color:#ff8d0a><click:run_command:'<callback>'>СЮДА</click></color>, чтобы продолжить.\n<color:#ff8d0a>╚</color>"`
- `start` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#ff8d0a>╔</color>\n<color:#ff8d0a>╠</color>        <u>Переключение в режим <b><color:#ff8d0a>ЛИЦЕНЗИИ</color></b></u>\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color> Процесс начат.\n<color:#ff8d0a>╠</color> Перезайдите на сервер и осуществите логин.\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╠</color> При входе с пиратки, вас кикнет,\n<color:#ff8d0a>╠</color> но после начнёт впускать - процесс будет отменён.\n<color:#ff8d0a>╠</color>\n<color:#ff8d0a>╚</color>")`
- `success` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<color:#ff8d0a>╔</color>\n<color:#ff8d0a>╠</color> <b>Вы переключились в режим <color:#ff8d0a>ЛИЦЕНЗИИ</color>!\n<color:#ff8d0a>╚</color>")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Login`

**Дефолты:**

- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.RequireLink`

**Дефолты:**

- `enabled` = `false`
- `message` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы должны сначала привязаться к любому сервису. Введите /link, чтобы посмотреть доступные.")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки самого простого способа аутентификации — по IP пользователя.
│ Когда игрок входит с того же IP-адреса, что и в прошлый раз, его мгновенно пропускает.
│ Чтобы избежать возможных рисков безопасности, адрес подтверждается не навсегда, а на определённое время.
│ 
│ Хотя такое описание может выглядеть небезопасно, на самом деле 100% таких плагинов так и делают.
│ В Майнкрафте нет других способов реализовать подобное, так как это не веб-браузер, где есть cookie.
│ Однако, это безопасный способ — "подмены IP" не существует.
│ 
│ Риск может реализоваться разве что в случае, если два игрока используют одинаковый прокси-сервер:
│ в таком случае им нужно проявлять сознательность и, совершив привязку, отключить себе сессии.
│
│ Некоторые игроки хотят отключить сессию (чтобы сожитель не зашёл, например), для этого есть:
│ 1. Команда /logout                         —   для одиночного отключения
│ 2. Право (настраивается здесь)             —   для постоянного отключения
│ 3. Кнопка в интерфейсе сервиса привязки    —   для постоянного отключения
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `true`
- `displayName` = `"сессию"`
- `maxTime` = `java.time.Duration.ofSeconds(Duration.getInWholeSeconds-impl(l), Duration.getNanosecondsComponent-impl(l))`
- `disableByPermission` = `n3`
- `disableByAddress` = `r3`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration.DisableByAddress`

**Дефолты:**

- `enabled` = `true`
- `addresses` = `inetAddressMatcher2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration.DisableByPermission`

**Дефолты:**

- `enabled` = `false`
- `permission` = `"BaronessAuth.method.session.disable"`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки одного из самых интересных методов аутентификации - бот Telegram.
│
│ Его интерфейс знаком многим игрокам, а функции достаточно широки: 2FA, настройки, уведомления и так далее.
│
│ [!] Для настройки вам стоит следовать гайду, это займёт всего пару минут:
│ https://blackbaroness.github.io/docs/pages/baronessauth/guide/telegram.html
│
│ Этот бот умеет форматировать сообщения, например, делая текст **жирным**. Вот инструкция:
│ https://blackbaroness.github.io/docs/pages/baronessauth/guide/telegram.html#%D1%84%D0%BE%D1%80%D0%BC%D0%B0%D1%82%D0%B8%D1%80%D0%BE%D0%B2%D0%B0%D0%BD%D0%B8%D0%B5
│
│ Этот метод хорошо переносит /auth reload - вы можете даже сменить токен, не перезагружая прокси.
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `false`
- `displayName` = `"2FA в Telegram"`
- `bot` = `i11`
- `link` = `r3`
- `inGameMessages` = `d2`
- `login` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.Before.Message`

**Дефолты:**

- `enabled` = `false`
- `rate` = `java.time.Duration.ofSeconds(4L)`
- `contents` = `arrayList.iterator()`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramBot.RequireChannelSubscription`

**Дефолты:**

- `enabled` = `false`
- `ids` = `SetsKt.setOf(-1001603471277L)`
- `message` = `"⛔ Для использования бота вы должны подписаться на <вставьте своё>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки одного из самых интересных методов аутентификации - бот ВК.
│
│ Его интерфейс знаком многим игрокам, а функции достаточно широки: 2FA, настройки, уведомления и так далее.
│
│ [!] Для настройки вам стоит следовать гайду, это займёт всего пару минут:
│ https://blackbaroness.github.io/docs/pages/baronessauth/guide/vk.html
│
│ Имейте в виду, такой бот НЕ УМЕЕТ форматировать сообщения, например, делать текст **жирным**.
│ Это ограничение со стороны ВК.
│
│ Этот метод хорошо переносит /auth reload - вы можете даже сменить токен, не перезагружая прокси.
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `false`
- `displayName` = `"2FA в ВК"`
- `bot` = `i11`
- `link` = `r3`
- `inGameMessages` = `d2`
- `login` = `n3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot.RequireGroupSubscription`

**Дефолты:**

- `enabled` = `false`
- `ids` = `SetsKt.setOf(232134054L)`
- `message` = `"⛔ Для использования бота вы должны подписаться на <вставьте своё>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot.TelegramMessages`

**Дефолты:**

- `invalidAction` = `java.time.Duration.ofMinutes(2L)`
- `tooManyLinksForAccount` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы не успели подтвердить вход в боте VK вовремя.")`
- `playerIsOffline` = `d52`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки, касающиеся фильтров подключений игрока.
│ Как правило, стандартные настройки всем подходят.
└────────────────────────────────

-----------------------------------------------------
```

**Дефолты:**

- `rejoinDelay` = `i11`
- `playerNameRegex` = `n3`
- `playerNameOriginalCase` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.PlayerNameOriginalCase`

**Дефолты:**

- `enabled` = `true`
- `message` = `"<red>Вы должны входить с ником <u><correct_name></u>.\n\nВы сейчас входите с ником <u><current_name></u>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.PlayerNameRegex`

**Дефолты:**

- `enabled` = `true`
- `regex` = `regex2`
- `message` = `"<#b5270b><bold>Ник должен содержать от 3 до 16 символов!</bold>\n<gray>Разрешены:\n    <u>латинские буквы</u>,\n    <u>цифры</u>,\n    <u>символ подчеркивания _</u>\n\n<white>Вы сейчас входите с ником <u><current_name></u>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.RejoinDelay`

**Дефолты:**

- `enabled` = `true`
- `cooldown` = `java.time.Duration.ofSeconds(Duration.getInWholeSeconds-impl(l), Duration.getNanosecondsComponent-impl(l))`
- `message` = `MiniMessageComponentKt.getAsMiniMessageComponent((String)"<red>Вы слишком быстро повторно входите на сервер!")`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки, касающиеся защиты от мультиаккаунтов (твинков).
│
│ Учитывая ограничения Майнкрафта (смотрите methods/session.yml), мы видим у игрока только ник и IP-адрес.
│ Соответственно, мы можем понять, мультиаккаунт ли игрок, только по его IP.
│
│ Когда игрок подключается впервые, плагин смотрит, какие входы были с этого же адреса за последнее время.
│ Таким образом мы видим, какие аккаунты наверняка принадлежат этому же человеку.
│
│ У этого метода есть все те же неточности, что и у methods/session.yml, но, так как мы смотрим именно
│ недавние входы, а не все, они незначительны.
│
│ Помните, что у каждого бота привязки есть отдельные настройки на похожее ограничение (не по адресу, а по соцсети).
└────────────────────────────────
```

**Дефолты:**

- `enabled` = `true`
- `limit` = `3`
- `maxLoginAge` = `Duration.ofDays(28L)`
- `kickReason` = `"<red>Вы превысили свой лимит мультиаккаунтов!\nВаши аккаунты: <names> (<accounts>)"`
- `addressWhitelist` = `inetAddressMatcher2`
- `notify` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration.Notify.OnDisconnect`

**Дефолты:**

- `enabled` = `false`
- `permission` = `"BaronessAuth.notify.multiaccounts.disconnect"`
- `message` = `"<yellow>⚠ Отклонён мультиаккаунт: <name>! Остальные аккаунты: <accounts>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration.Notify.OnRegister`

**Дефолты:**

- `enabled` = `false`
- `permission` = `"BaronessAuth.notify.multiaccounts.register"`
- `message` = `"<yellow>⚠ Новый мультиаккаунт: <name>! Остальные аккаунты: <accounts>."`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration`

**Комментарий:**
```
┌────────────────────────────────
│ Настройки, касающиеся паролей.
│ Как правило, стандартные настройки всем подходят.
└────────────────────────────────


```

**Дефолты:**

- `incorrectPassword` = `i11`
- `length` = `d2`
- `playerName` = `m2`
- `onlyDigits` = `c2`
- `withoutDigits` = `y2`
- `haveIBeenPwned` = `n3`
- `hashing` = `r3`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.HaveIBeenPwned`

**Дефолты:**

- `enabled` = `true`
- `threshold` = `100000`
- `maxCacheSize` = `50000L`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.IncorrectPassword`

**Дефолты:**

- `message` = `ct2`
- `title` = `cD2`
- `antiBruteForce` = `t11`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.Length`

**Дефолты:**

- `minimum` = `4`
- `maximum` = `100`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.OnlyDigits`

**Дефолты:**

- `enabled` = `false`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.OwnName`

**Дефолты:**

- `enabled` = `true`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.WithoutDigits`

**Дефолты:**

- `atLeast` = `0`
- `message` = `ct2`
- `title` = `cD2`

## `io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableBossBarConfiguration`

**Дефолты:**

- `progress` = `null`
- `flags` = `null`

## `io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableTitleConfiguration`

**Дефолты:**

- `durationFadeIn` = `Ticks.duration(10L)`
- `durationStay` = `Ticks.duration(70L)`
- `durationFadeOut` = `Ticks.duration(20L)`

## `io.github.blackbaroness.baronessauth.bungee.configuration.type.WebProxyConfiguration`

**Дефолты:**

- `enabled` = `false`
- `protocol` = `t10`
- `extraHeaders` = `MapsKt.emptyMap()`

## `picolimbo`

**Дефолты:**

- `enabled` = `true`
- `port` = `0`
- `dimension` = `R.overworld`
- `schematic` = `"default-auth"`
- `location` = `cE2`
- `gameMode` = `N.adventure`
- `allowFlight` = `false`
- `reducedDebugInfo` = `true`
- `viewDistance` = `4`
- `time` = `23000`
- `forwarding` = `code`

## `socks`

**Дефолты:**

- `username` = `""`
- `password` = `""`

