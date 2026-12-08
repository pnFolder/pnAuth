# BaronessAuth: полная карта классов конфигурации (авто-извлечено из kotlinx.serialization дескрипторов)

Извлечено скриптом из строковых констант `PluginGeneratedSerialDescriptor("<полное_имя>", ...)` и
`.addElement("<имя_поля>", ...)` внутри декомпилированных `$serializer`-классов. Эти строки R8 не
обфусцирует (нужны самой библиотеке kotlinx.serialization в рантайме), поэтому и полное имя класса,
и имена полей — настоящие, 1:1 с оригинальным кодом и YAML-ключами. Порядок полей в каждом классе
— порядок объявления в конструкторе (важно для позиционных форматов kotlinx.serialization).

Дефолтные значения и русские комментарии здесь НЕ включены (это отдельный, более медленный проход
по каждому классу) — это карта имён и структуры, а не полных значений.

## (top-level).AdvancedConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration`): defaultPlayerParameters, database, backupCompressionLevel, forceSetPlayerUuid, logServerPingFailures, updateServersEvery, sendToDeadServersIfNoChoice, noApplicableServerFoundKickReason, genericErrorKickReason, serverConnectErrorKickReason, noApplicableAuthMethodKickReason, unknownTemporaryCommand, unsupportedSocketAddressType, dateFormat, geoLite, genericHttpClient, durationFormat, smartListSeparators, instantMethodsDelay, enableEmbeddedServerPinging, embeddedServerHealthCheckFailuresBeforeRestart, delayBeforeSendingFirstVisuals, debug, trace
- **Database** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.Database`): maxThreads, connectionArgs, enableMariadbRecognition, maxConnectionLifetime
- **DateFormat** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DateFormat`): pattern, locale, zone
- **DefaultPlayerParameters** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DefaultPlayerParameters`): 2fa, notifications
- **DelayBeforeSendingFirstVisuals** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.DelayBeforeSendingFirstVisuals`): chat, title, bossBar
- **GenericHttpClient** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.GenericHttpClient`): timeout, proxy
- **GeoLite** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.GeoLite`): unknownCountry, unknownCity, locales, cache
- **GeoLite.Cache** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.GeoLite.Cache`): maximumSize, expireAfterAccess
- **SmartListSeparators** (`io.github.blackbaroness.baronessauth.bungee.configuration.AdvancedConfiguration.SmartListSeparators`): normal, last

## (top-level).GeneralConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration`): database, servers, permissionManagement, automaticBackup, linkReminder, generalLogs
- **AutomaticBackups** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.AutomaticBackups`): enabled, interval
- **Database** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Database`): type, address, port, database, username, password
- **GeneralLogs** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.GeneralLogs`): registrations, logins, passwordChanges
- **GeneralLogs.Logins** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.GeneralLogs.Logins`): printToFile, printToConsole, compressionThreshold
- **GeneralLogs.PasswordChanges** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.GeneralLogs.PasswordChanges`): printToFile, printToConsole, compressionThreshold
- **GeneralLogs.Registrations** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.GeneralLogs.Registrations`): printToFile, printToConsole, compressionThreshold
- **LinkReminder** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.LinkReminder`): enabled, delay, message
- **PermissionManagement** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.PermissionManagement`): enabled, preserveBeforeLogin, revokeAfterLogin
- **Servers** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers`): auth, lobby, embeddedServers, requireLink
- **Servers.EmbeddedServerConfig.Java** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers.EmbeddedServerConfig.Java`): xmx, provider, overrideFlags
- **Servers.RequireLink** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers.RequireLink`): list, allowedLinkMethods, message, bypassPermission
- **Servers.RequireLink.BypassPermission** (`io.github.blackbaroness.baronessauth.bungee.configuration.GeneralConfiguration.Servers.RequireLink.BypassPermission`): enabled, value

## commands.AuthCommandConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration`): helpHeader, helpFooter, reload, playerInfo, playerRegister, playerSetPassword, playerSetTelegram, playerSetVk, playerSetDiscord, playerSetPremium, playerLogout, playerDelete, findPlayerByIp, findLoginByPlayer, backupInfo, backupCreate, backupLoad, migrate, unsafeDeveloperCommands
- **BackupCreate** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.BackupCreate`): help, progress, success
- **BackupInfo** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.BackupInfo`): help, output
- **BackupLoad** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.BackupLoad`): help, progress, success
- **FindLoginByPlayer** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindLoginByPlayer`): help, navigation
- **FindLoginByPlayer.Navigation** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindLoginByPlayer.Navigation`): pageSize, header, entry, footer, start, previous, next, end
- **FindPlayerByIp** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindPlayerByIp`): help, navigation
- **FindPlayerByIp.Navigation** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.FindPlayerByIp.Navigation`): pageSize, header, entry, footer, start, previous, next, end
- **Migrate** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.Migrate`): help, unknownMigration, expectedFail, unexpectedFail, progress, success
- **PlayerDelete** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerDelete`): help, kickReason, success
- **PlayerInfo** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerInfo`): help, output, premiumYes, premiumNo
- **PlayerLogout** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerLogout`): help, kickReason, success
- **PlayerRegister** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerRegister`): help, success
- **PlayerSetDiscord** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetDiscord`): help, success
- **PlayerSetPassword** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetPassword`): help, success
- **PlayerSetPremium** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetPremium`): help, success
- **PlayerSetTelegram** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetTelegram`): help, success
- **PlayerSetVk** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.PlayerSetVk`): help, success
- **Reload** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.Reload`): help, failure, success
- **UnsafeDeveloperCommands** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.AuthCommandConfiguration.UnsafeDeveloperCommands`): enabled, helpEmbeddedServersInfo, helpKillEmbeddedServer, helpInternalEventSubscribersInfo, helpCreateRandomAssProfiles, helpCreateRandomAssLogins, helpFixLimboAuthSha256PasswordsFalselyRecognizedAsBcrypt, setTelegram2faFalseForEveryone, setVk2faFalseForEveryone, setDiscord2faFalseForEveryone

## commands.ChangePasswordCommandConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.ChangePasswordCommandConfiguration`): aliases, cooldown, permissions, arguments, messages
- **Arguments** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.ChangePasswordCommandConfiguration.Arguments`): oldPassword, newPassword
- **Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.ChangePasswordCommandConfiguration.Messages`): success

## commands.LinkCommandConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.LinkCommandConfiguration`): aliases, cooldown, permissions, arguments, messages
- **Arguments** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.LinkCommandConfiguration.Arguments`): service, code
- **Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.LinkCommandConfiguration.Messages`): availableServices, noAvailableServices, unknownCode, unknownService, alreadyLinked

## commands.LogoutCommandConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.LogoutCommandConfiguration`): aliases, cooldown, permissions, messages
- **Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.LogoutCommandConfiguration.Messages`): success

## commands.SharedCommandsConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration`): messages, checkingPasswordTitleAnimation, shortcuts, progressBar
- **Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.Messages`): playerOnly, permission, cooldown, unknownBackupFile, invalidBackupFile, specifyBackupFile, unknownMigrationSource, targetPlayerMustBeOffline, targetPlayerIsNotRegistered, targetPlayerIsAlreadyRegistered, processMayTakeAWhile, invalidIpAddress, invalidNumber, temporaryCodeRateLimit, previousCommandExecutionStillActive, slowOperation, invalidUsageHeader, invalidUsageEntry, invalidUsageCauses
- **ProcessingPassword** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.ProcessingPassword`): animationSpeed, parts
- **ProgressBar** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.SharedCommandsConfiguration.ProgressBar`): segmentCount, segmentFilled, segmentEmpty

## commands.UnregisterCommandConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.UnregisterCommandConfiguration`): aliases, cooldown, permissions, arguments, messages
- **Arguments** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.UnregisterCommandConfiguration.Arguments`): password
- **Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.commands.UnregisterCommandConfiguration.Messages`): success

## methods.BypassAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.BypassAuthMethodConfiguration`): enabled, delay, displayName, message, title
- **Delay** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.BypassAuthMethodConfiguration.Delay`): mode, minimum

## methods.DiscordAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration`): enabled, displayName, bot, link, inGameMessages, login
- **DiscordBot** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot`): token, commands, handleValidCodeEvenWhenCommandIsInvalid, handleUnknownButtonClick, ignoreMessagesStartingWith, requireServerMembership, linkUsingChannel, setNameAfterLink, setRoleAfterLink, removeRoleAfterLink, timeout, proxy, messages, buttons
- **DiscordBot.DiscordButtons** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.DiscordButtons`): mainKeyboardLayout, settingsKeyboardLayout, 2faRequest, status, resetPassword, settings, toggleBlock, unlink, kick, help, enable-2fa, disable-2fa, enableNotifications, disableNotifications, enableSessions, disableSessions, closeSettings
- **DiscordBot.DiscordMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.DiscordMessages`): invalidAction, tooManyLinksForAccount, playerIsOffline, linkConfirmationRequired, successfulLink, selectAccount, 2faRequestStart, 2faRequestAccept, 2faRequestDecline, 2faRequestCancel, notificationLogin, actionRateLimit, previousActionStillActive, invalidInput, unknownCode
- **DiscordBot.LinkUsingChannel** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.LinkUsingChannel`): enabled, channelIds
- **DiscordBot.RemoveRoleAfterLink** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.RemoveRoleAfterLink`): enabled, serverIdToRoleId
- **DiscordBot.RequireServerMembership** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.RequireServerMembership`): enabled, serverIds, message
- **DiscordBot.SetNameAfterLink** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.SetNameAfterLink`): enabled, serverIds
- **DiscordBot.SetRoleAfterLink** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordBot.SetRoleAfterLink`): enabled, serverIdToRoleId
- **DiscordInGameMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.DiscordInGameMessages`): 2faDeclined, connectRejectedBecauseOfBlock, chatBlocked
- **Link** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Link`): acceptNew, maxLinksPerAccount, inGameStartMessage, inGameSuccessMessage, inGameTooManyLinksForAccount, confirmation, executeConsoleCommandsAfterSuccessfulLink
- **Link.Confirmation** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Link.Confirmation`): enabled, inGameMessage
- **Login** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login`): before, afterFull, afterPartial
- **Login.AfterFull** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.AfterFull`): delay, title, message
- **Login.AfterPartial** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.AfterPartial`): delay, title, message
- **Login.Before** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.Before`): timeout, message, title
- **Login.Before.Message** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.Before.Message`): enabled, rate, contents
- **Login.Before.Timeout** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.DiscordAuthMethodConfiguration.Login.Before.Timeout`): maximumTime, kickMessage, bossbar

## methods.GenericKeyboardBotMethodConfiguration

- **Bot.Buttons.2faRequestConfig** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.2faRequestConfig`): accept, decline
- **Bot.Buttons.CloseSettings** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.CloseSettings`): label
- **Bot.Buttons.Disable2fa** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Disable2fa`): label, success
- **Bot.Buttons.DisableNotifications** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.DisableNotifications`): label, success
- **Bot.Buttons.DisableSessions** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.DisableSessions`): label, success
- **Bot.Buttons.Enable2fa** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Enable2fa`): label, success
- **Bot.Buttons.EnableNotifications** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.EnableNotifications`): label, success
- **Bot.Buttons.EnableSessions** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.EnableSessions`): label, success
- **Bot.Buttons.Help** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Help`): label, message, urlButton, url
- **Bot.Buttons.Kick** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Kick`): label, success, targetOffline, kickReason
- **Bot.Buttons.ResetPassword** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.ResetPassword`): label, inProgress, success
- **Bot.Buttons.Settings** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Settings`): label, open, close
- **Bot.Buttons.Status** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Status`): label, output, online, notifications, 2fa, sessions, block
- **Bot.Buttons.Status.YesNo** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Status.YesNo`): yes, no
- **Bot.Buttons.ToggleBlock** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.ToggleBlock`): label, success, enabled, disabled
- **Bot.Buttons.Unlink** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.GenericKeyboardBotMethodConfiguration.Bot.Buttons.Unlink`): label, confirmationDescription, confirmationYes, confirmationNo, success, cancel

## methods.PasswordAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration`): enabled, displayName, registration, login, experimental
- **Experimental** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Experimental`): replaceWithBots
- **Login** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login`): command, before, afterFull, afterPartial, messages
- **Login.AfterFull** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.AfterFull`): delay, title, message
- **Login.AfterPartial** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.AfterPartial`): delay, title, message
- **Login.Before** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Before`): timeout, message, title
- **Login.Before.Message** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Before.Message`): enabled, rate, contents
- **Login.Before.Timeout** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Before.Timeout`): maximumTime, kickMessage, bossbar
- **Login.Command** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Command`): aliases, cooldown, arguments
- **Login.Command.Arguments** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Command.Arguments`): password
- **Login.Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Login.Messages`): noNeed
- **Registration** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration`): command, before, after, messages
- **Registration.After** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.After`): delay, title, message
- **Registration.Before** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Before`): timeout, message, title
- **Registration.Before.Message** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Before.Message`): enabled, rate, contents
- **Registration.Before.Timeout** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Before.Timeout`): maximumTime, kickMessage, bossbar
- **Registration.Command** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Command`): aliases, cooldown, arguments
- **Registration.Command.Arguments** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Command.Arguments`): password, passwordRepeat, passwordRepeatRequired
- **Registration.Messages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PasswordAuthMethodConfiguration.Registration.Messages`): passwordsDoNotMatch, noNeed

## methods.PremiumMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration`): enabled, displayName, command, enabling, disabling, login, requireLink
- **Command** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Command`): aliases, cooldown
- **Disabling** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Disabling`): warning, success
- **Enabling** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Enabling`): warning, start, success
- **Login** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.Login`): message, title
- **RequireLink** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.PremiumMethodConfiguration.RequireLink`): enabled, message

## methods.SessionAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration`): enabled, displayName, maxTime, disableByPermission, disableByAddress, message, title
- **DisableByAddress** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration.DisableByAddress`): enabled, addresses
- **DisableByPermission** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.SessionAuthMethodConfiguration.DisableByPermission`): enabled, permission

## methods.TelegramAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration`): enabled, displayName, bot, link, inGameMessages, login
- **Link** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Link`): acceptNew, maxLinksPerAccount, inGameStartMessage, inGameSuccessMessage, inGameTooManyLinksForAccount, confirmation, executeConsoleCommandsAfterSuccessfulLink
- **Link.Confirmation** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Link.Confirmation`): enabled, inGameMessage
- **Login** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login`): before, afterFull, afterPartial
- **Login.AfterFull** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.AfterFull`): delay, title, message
- **Login.AfterPartial** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.AfterPartial`): delay, title, message
- **Login.Before** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.Before`): timeout, message, title
- **Login.Before.Message** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.Before.Message`): enabled, rate, contents
- **Login.Before.Timeout** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.Login.Before.Timeout`): maximumTime, kickMessage, bossbar
- **TelegramBot** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramBot`): token, commands, handleValidCodeEvenWhenCommandIsInvalid, handleUnknownButtonClick, ignoreMessagesStartingWith, requireChannelSubscription, parseMode, timeout, proxy, apiUrl, messages, buttons
- **TelegramBot.RequireChannelSubscription** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramBot.RequireChannelSubscription`): enabled, ids, message
- **TelegramBot.TelegramButtons** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramBot.TelegramButtons`): mainKeyboardLayout, settingsKeyboardLayout, 2faRequest, status, resetPassword, settings, toggleBlock, unlink, kick, help, enable-2fa, disable-2fa, enableNotifications, disableNotifications, enableSessions, disableSessions, closeSettings
- **TelegramBot.TelegramMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramBot.TelegramMessages`): invalidAction, tooManyLinksForAccount, playerIsOffline, linkConfirmationRequired, successfulLink, selectAccount, 2faRequestStart, 2faRequestAccept, 2faRequestDecline, 2faRequestCancel, notificationLogin, actionRateLimit, previousActionStillActive, invalidInput, unknownCode
- **TelegramInGameMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.TelegramAuthMethodConfiguration.TelegramInGameMessages`): 2faDeclined, connectRejectedBecauseOfBlock, chatBlocked

## methods.VKAuthMethodConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration`): enabled, displayName, bot, link, inGameMessages, login
- **Link** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Link`): acceptNew, maxLinksPerAccount, inGameStartMessage, inGameSuccessMessage, inGameTooManyLinksForAccount, confirmation, executeConsoleCommandsAfterSuccessfulLink
- **Link.Confirmation** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Link.Confirmation`): enabled, inGameMessage
- **Login** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login`): before, afterFull, afterPartial
- **Login.AfterFull** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login.AfterFull`): delay, title, message
- **Login.AfterPartial** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login.AfterPartial`): delay, title, message
- **Login.Before** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login.Before`): timeout, message, title
- **Login.Before.Message** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login.Before.Message`): enabled, rate, contents
- **Login.Before.Timeout** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.Login.Before.Timeout`): maximumTime, kickMessage, bossbar
- **VKBot** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot`): token, commands, handleValidCodeEvenWhenCommandIsInvalid, handleUnknownButtonClick, ignoreMessagesStartingWith, requireGroupSubscription, optimizeLongPollSettings, timeout, proxy, messages, buttons
- **VKBot.RequireGroupSubscription** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot.RequireGroupSubscription`): enabled, ids, message
- **VKBot.TelegramMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot.TelegramMessages`): invalidAction, tooManyLinksForAccount, playerIsOffline, linkConfirmationRequired, successfulLink, selectAccount, 2faRequestStart, 2faRequestAccept, 2faRequestDecline, 2faRequestCancel, notificationLogin, actionRateLimit, previousActionStillActive, invalidInput, unknownCode
- **VKBot.VKButtons** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKBot.VKButtons`): mainKeyboardLayout, settingsKeyboardLayout, 2faRequest, status, resetPassword, settings, toggleBlock, unlink, kick, help, enable-2fa, disable-2fa, enableNotifications, disableNotifications, enableSessions, disableSessions, closeSettings
- **VKInGameMessages** (`io.github.blackbaroness.baronessauth.bungee.configuration.methods.VKAuthMethodConfiguration.VKInGameMessages`): 2faDeclined, connectRejectedBecauseOfBlock, chatBlocked

## security.ConnectionFiltersSecurityConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration`): rejoinDelay, playerNameRegex, playerNameOriginalCase
- **PlayerNameOriginalCase** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.PlayerNameOriginalCase`): enabled, message
- **PlayerNameRegex** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.PlayerNameRegex`): enabled, regex, message
- **RejoinDelay** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.ConnectionFiltersSecurityConfiguration.RejoinDelay`): enabled, cooldown, message

## security.MultiAccountsSecurityConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration`): enabled, limit, maxLoginAge, kickReason, addressWhitelist, notify
- **Notify** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration.Notify`): onDisconnect, onRegister
- **Notify.OnDisconnect** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration.Notify.OnDisconnect`): enabled, permission, message
- **Notify.OnRegister** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.MultiAccountsSecurityConfiguration.Notify.OnRegister`): enabled, permission, message

## security.PasswordsSecurityConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration`): incorrectPassword, length, playerName, onlyDigits, withoutDigits, haveIBeenPwned, hashing
- **Hashing** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.Hashing`): maxThreads, cost, benchmark
- **Hashing.Benchmark** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.Hashing.Benchmark`): enabled, target, range
- **HaveIBeenPwned** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.HaveIBeenPwned`): enabled, threshold, maxCacheSize, message, title
- **IncorrectPassword** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.IncorrectPassword`): message, title, antiBruteForce
- **IncorrectPassword.AntiBruteForce** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.IncorrectPassword.AntiBruteForce`): enabled, permits, kicksBeforeBan, banDuration, kickReason, banReason
- **Length** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.Length`): minimum, maximum, message, title
- **OnlyDigits** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.OnlyDigits`): enabled, message, title
- **OwnName** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.OwnName`): enabled, message, title
- **WithoutDigits** (`io.github.blackbaroness.baronessauth.bungee.configuration.security.PasswordsSecurityConfiguration.WithoutDigits`): atLeast, message, title

## type.DurationlessTitleConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.DurationlessTitleConfiguration`): title, subtitle

## type.HttpTimeoutConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.HttpTimeoutConfiguration`): connect, socket, request

## type.Navigation

- **Option** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.Navigation.Option`): available, unavailable

## type.ToggleableBossBarConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableBossBarConfiguration`): enabled, content, progress, color, overlay, flags

## type.ToggleableParsedMessageConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableParsedMessageConfiguration`): enabled, content

## type.ToggleableRawMessageConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableRawMessageConfiguration`): enabled, content

## type.ToggleableTitleConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.ToggleableTitleConfiguration`): enabled, title, subtitle, durationFadeIn, durationStay, durationFadeOut

## type.WebProxyConfiguration

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.WebProxyConfiguration`): enabled, protocol, extraHeaders

## type.WorldLocation

- **(корень)** (`io.github.blackbaroness.baronessauth.bungee.configuration.type.WorldLocation`): x, y, z, yaw, pitch

