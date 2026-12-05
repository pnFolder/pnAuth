# Карта кода

Где что лежит. Пакеты начинаются с `ru.privatenull.pnauth`.

## Куда идти

| Что меняете | Где |
|---|---|
| Настройку | `config.files` (ключ и комментарий), затем `config.AuthConfig` и `config.settings` |
| Текст игроку | `config.texts`: по классу на файл `texts/*.yml`, русский в полях, английский в `english()` |
| Команду | `command`: `AdminCommands`, `PlayerCommands`, `LinkCommand` |
| Что происходит при входе | `flow`, `service` |
| Порядок запуска | `platform.PnAuthBootstrap` и классы `*Startup` |
| Бота | `verification.bot` (`ChatBot`, `BotAdminPanel`, `BotMiniApp`) и пакет мессенджера |

## shared

Всё, что не зависит от платформы. Решения принимаются здесь.

| Пакет | Что внутри |
|---|---|
| `api` | То, чем пользуются другие плагины: интерфейсы pnAuth и его результаты. |
| `cluster` | Несколько прокси: события между ними и выбор того, кто принимает сообщения бота. |
| `cluster.transport` | Как события доходят до других прокси: общая база, Hub или никак. |
| `cluster.transport.redis` | События между прокси через Redis. |
| `command` | Команды игроков и админов: разбор, права, ответы. |
| `config` | Чтение настроек: сборка файлов, общий вход `Config`, секреты, ошибки. |
| `config.files` | По классу на файл настроек: ключи, значения по умолчанию и комментарии. |
| `service.premium` | проба лицензионного режима и её откат |
| `config.layout` | классы файлов настроек: настройки функции и её тексты |
| `config.settings` | Проверенные настройки, с которыми работает код. |
| `config.texts` | Тексты игрокам: классы файлов `texts/*.yml` и их чтение. |
| `config.yaml` | Разбор YAML. |
| `dialog` | Окна клиента (диалоги): показ и ответы. |
| `dialog.model` | Из чего состоит окно: поля, кнопки, тело. |
| `display` | Что игрок видит на экране: боссбар, крупные надписи, строка над хотбаром. |
| `display.handle` | Управление уже показанными элементами экрана. |
| `display.model` | Параметры элементов экрана. |
| `event` | События pnAuth, на которые можно подписаться. |
| `extension` | Расширения: свои проверки и шаги входа. |
| `flow` | Путь игрока по прокси: подключение, ожидание входа, переходы, журнал и предупреждения. |
| `flow.request` | Запросы платформы к пути игрока без привязки к Velocity или Bungee. |
| `hub.client` | Прокси в режиме HUB: запросы к Hub. |
| `hub.client.wire` | Ответы Hub в том виде, в каком они приходят по сети. |
| `limbo` | Встроенный Limbo: общий порядок запуска и передача данных игрока. |
| `limbo.nanolimbo` | Limbo на NanoLimbo. |
| `limbo.paper` | Limbo на настоящем Paper. |
| `limbo.picolimbo` | Limbo на PicoLimbo. |
| `limbo.process` | Запуск Limbo отдельным процессом: загрузка файлов и Java. |
| `message` | Тексты игрокам: этапы входа, фигуры, форматы дат и времени. |
| `message.render` | Превращение текста с разметкой в сообщение. |
| `platform` | Запуск pnAuth: сборка частей по шагам и то, что отличает платформы. |
| `routing` | Выбор сервера для игрока. |
| `security` | Защита: капча, баны по IP, заморозка, задержки. |
| `security.authority` | Кто принимает решения о паролях и 2FA: этот сервер или Hub. |
| `security.password` | Хеширование и правила паролей. |
| `security.totp` | Коды 2FA и ключ их шифрования. |
| `service` | AuthService — главный вход ко всем действиям с аккаунтами. |
| `service.account` | Регистрация, пароль, удаление аккаунта. |
| `service.admission` | Пускать ли подключающегося. |
| `service.core` | Общее для сервисов: состояние, попытки, проверка пароля. |
| `service.preference` | Личные настройки игрока. |
| `service.secondfactor` | 2FA: включение, проверка, запасные коды. |
| `service.session` | Сессии: вход без пароля и выход. |
| `storage` | База данных: аккаунты, копии, перенос из других плагинов. |
| `ui` | Экран входа: что показать игроку и что делать с его ответом. |
| `verification` | Подтверждение входа вторым способом и привязки. |
| `verification.bot` | Общая часть ботов мессенджеров. |
| `verification.discord` | Бот Discord. |
| `verification.telegram` | Бот Telegram. |
| `verification.vk` | Бот VK. |

## velocity

Velocity.

| Пакет | Что внутри |
|---|---|
| `velocity` | pnAuth на Velocity: запуск и перезагрузка. |
| `velocity.listener` | События Velocity. |
| `velocity.request` | События Velocity в виде запросов shared. |

## bungeecord

BungeeCord.

| Пакет | Что внутри |
|---|---|
| `bungee` | pnAuth на BungeeCord: запуск и перезагрузка. |
| `bungee.listener` | События BungeeCord. |
| `bungee.request` | События BungeeCord в виде запросов shared. |

## paper

Paper и Folia.

| Пакет | Что внутри |
|---|---|
| `paper` | pnAuth на Paper и Folia без прокси. |
| `paper.listener` | События Paper. |

## plugin

Сборка общего jar и то, что ему нужно.

| Пакет | Что внутри |
|---|---|
| `dependency` | Загрузка PacketEvents. |
| `integration` | Подключение к pnLibrary. |
| `transport.experiment` | Опыты с пакетами, в работе плагина не участвуют. |
| `transport.packetevents` | Всё, что делается пакетами: окна, капча, запрет движения. |

## hub

Отдельное приложение для нескольких прокси.

| Пакет | Что внутри |
|---|---|
| `hub` | pnAuth Hub — центр для нескольких прокси: запуск. |
| `hub.addon` | Дополнения Hub. |
| `hub.bot` | Боты, работающие в Hub. |
| `hub.config` | Настройки Hub. |
| `hub.http` | HTTP API Hub и проверка подписи запросов. |
| `hub.service` | Что Hub делает по запросу прокси. |
| `hub.wire.request` | Тела запросов к Hub. |
| `hub.wire.response` | Тела ответов Hub. |
