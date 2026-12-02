# pnAuth

pnAuth — плагин авторизации для прокси BungeeCord и Velocity. Один JAR поддерживает обе платформы и включает регистрацию, вход, опциональные сессии по IP, 2FA/TOTP, recovery-коды, CAPTCHA, миграции, лимиты по IP и встроенный auth-limbo.

Для сетей дополнительно собирается `pnAuth-hub-<version>.jar`: центральный auth-сервис, который хранит аккаунты в своей SQL-базе, проверяет пароли/TOTP и синхронизирует узлы. Redis никогда не используется для паролей, password hash, TOTP-секретов или recovery-кодов.

## pnLibrary и устройство плагина

Для этой локальной сборки требуется pnLibrary `0.1.0-dev.11`: дополнена передача title,
bossbar и очистки UI через библиотечные аудитории на Bukkit, BungeeCord и Velocity.
Версия подготовлена локально; релиз на GitHub и каталог автообновлений не публиковались.
Устанавливайте pnAuth вместе с соответствующей pnLibrary из этой сборки.

pnAuth регистрирует плагин и модуль один раз. Полученный `ModuleContext` владеет
командами, задачами, событиями и сервисом `AuthApi`. Отдельные ID плагина и event scope
не создаются. При `/pnauth reload` снимаются обработчики команд, подписки и задачи
старого ядра, затем в тот же модуль подключается новое ядро.

- Прокси и серверы: непосредственно `NetworkProxy`/`NetworkServer` pnLibrary.
- Игроки и показ UI: `OnlinePlayer`, `Audiences`, Adventure; одна реализация анимаций
  `AuthDisplay` вместо отдельных Bungee/Velocity/Paper дисплеев.
- Команды: `ModuleContext.registerCommand`, библиотечные DSL, aliases, права и подсказки;
  в pnAuth остались обработчики операций авторизации.
- Задачи: `TaskScope`/`TaskSpec`, включая напоминания, таймауты, UI и фоновые операции.
  HTTP/JDBC получают Java executor contract `ModuleExecutor`, который не создаёт потоков,
  а направляет работу в task scope модуля. Обычные executors остаются только для запуска
  автономных компонентов Hub и изолированных тестов без платформенного рантайма.
- События: классы событий наследуют `Event`/`ResultedEvent` библиотеки и вызываются
  непосредственно в `module.events`; собственной шины и пересылающей обёртки нет.

Сценарии ядра расположены по смыслу: `service/session`, `account`, `secondfactor`,
`admission`, `presentation`, `execution`, `policy`. Небольшие уведомления сгруппированы
в файлы событий сессий, аккаунтов, безопасности и операций.

Сохранены форматы SQL-базы, `totp.key`, конфигурации и команды игроков.
Расширения, использовавшие прежние `Player`/`Platform`/`Proxy`, шину событий или реестр
команд pnAuth, нужно перевести на API pnLibrary и пересобрать. Уже полученный `AuthApi`
после перезагрузки ядра следует запросить заново.

Очередь хеширования и SQL ограничена; запоздалый результат не переносится на новое
подключение и не восстанавливает отозванную сессию. При остановке репозиторий закрывается
после выполняющихся операций. Исправлена проверка импортированных
[AuthMe SHA256-хешей](https://github.com/AuthMe/AuthMeReloaded/blob/master/samples/website_integration/Sha256.php).

## Логирование и диагностика

Рабочие сервисы получают `PnLogger` из существующего `ModuleContext` pnAuth.
Собственные `Log.Sink`, `PlatformLoggerAdapter` и SLF4J-адаптер удалены. Нативный
логгер используется при подготовке зависимостей до регистрации модуля.

`info`, `warning`, `error` и `critical` поступают в консоль и чёрный ящик pnLibrary;
`debug` сохраняет подробности auth UI и транспорта dialogs без вывода в консоль.
Исключения передаются со стеком, дополнительный контекст содержит имя компонента
и операции. Аргументы команд, пароли и коды форм не записываются.

Диагностический контейнер принадлежит тому же модулю. Он отдаёт платформу,
версию, доступность API и счётчики сессий, загрузок и ожидающих подтверждений;
запросов в SQL, файловых операций и данных аккаунтов в этом снимке нет.
Логи, наблюдения, ошибки и конфигурация с `ConfigSecret` попадают в штатный отчёт
`/pn debug --local`. Отдельного буфера или архива диагностики pnAuth не создаёт.

## Возможности

- Русский и английский интерфейс: `locale: ru` или `locale: en`.
- Пароли PBKDF2, BCrypt или Argon2id; PBKDF2-HMAC-SHA256 с 600 000 итераций используется по умолчанию.
- Двухфакторная аутентификация с зашифрованными TOTP-секретами и одноразовыми recovery-кодами.
- Ограничение неудачных попыток, временная блокировка и лимиты аккаунтов по IP.
- Command- и native dialog-интерфейсы, CAPTCHA, title/actionbar-напоминания.
- Встроенное подтверждение входа и опасных действий через Discord, Telegram или VK.
- SQLite, H2, MySQL, MariaDB, PostgreSQL или произвольный JDBC URL.
- Импорт из AuthMe, nLogin, LimboAuth, McAuth и TiaAuth.

## Установка

1. Соберите pnAuth и соответствующую pnLibrary (для этой сборки — `0.1.0-dev.11`).
2. Поместите оба JAR в каталог `plugins` BungeeCord, Velocity или Paper/Folia.
3. Запустите прокси один раз. Будет создан `plugins/pnAuth/config.yml` и каталог `messages`.
4. Настройте `config.yml`, затем перезапустите прокси.

Требуется Java 17 или новее. На сети из нескольких прокси используйте общую MySQL/MariaDB/PostgreSQL базу и одинаковый файл `totp.key` на всех узлах. Не публикуйте этот ключ: без него нельзя расшифровать 2FA-секреты.

## Основные команды

| Команда | Назначение |
| --- | --- |
| `/register <пароль> <повтор>` | Регистрация аккаунта |
| `/login <пароль>` | Вход |
| `/logout` | Выход из текущей сессии |
| `/changepassword <старый> <новый>` | Смена пароля |
| `/unregister <пароль>` | Удаление аккаунта |
| `/totp enable <пароль>` | Начать настройку 2FA (пароль обязателен) |
| `/totp verify <код>` | Подтвердить настройку или войти с 2FA |
| `/totp disable <пароль> <код>` | Отключить 2FA |
| `/status` | Показать статус авторизации |
| `/auth ui <auto\|on\|off>` | Выбрать dialog UI или команды |

### Администрирование

Админ-команды требуют соответствующее право `pnauth.admin.commands.<имя>`.

| Команда | Право |
| --- | --- |
| `/pnauth reload` | `pnauth.admin.reload` |
| `/auth unregister <игрок>` | `pnauth.admin.commands.unregister` |
| `/auth changepassword <игрок> <пароль>` | `pnauth.admin.commands.changepassword` |
| `/auth forcelogin <игрок>` | `pnauth.admin.commands.forcelogin` |
| `/auth forceregister <игрок> <пароль>` | `pnauth.admin.commands.forceregister` |
| `/auth forcepremium <игрок>` | `pnauth.admin.commands.forcepremium` |
| `/auth broadcast <сообщение>` | `pnauth.admin.commands.broadcast` |
| `/auth migrate <источник> <JDBC URL> [user] [password]` | `pnauth.admin.commands.migrate` |

Команду `pnauth reload` можно выполнить непосредственно в консоли без начального `/`.
Перед применением pnAuth проверяет новый YAML; при ошибке действующая конфигурация продолжает работать.
Успешная перезагрузка пересоздаёт сервисы, зависящие от настроек, но сохраняет уже работающий
встроенный PicoLimbo. Изменение provider, адреса или порта limbo требует перезапуска прокси.

Premium-режим меняет режим аутентификации прокси, поэтому он доступен только администратору через `/auth forcepremium`; обычной команды самообслуживания нет.

## Конфигурация

Конфигурация описана в `PnAuthYamlConfig` аннотациями pnLibrary (`ConfigComment`, `ConfigSecret`);
сериализатор формата сообщений подключён через `ConfigScope.serializer`. Один `ManagedConfig` регистрируется через
`ModuleContext.configs` существующего модуля pnAuth. Библиотека создаёт YAML с
комментариями, читает его, проверяет и освобождает вместе с модулем. Файлового
загрузчика и Elytrium Serializer в основном плагине больше нет.

Существующий YAML с актуальными маршрутами сохраняет значения, неизвестные ключи,
порядок и комментарии. Отсутствующие параметры берутся из кода в памяти. Старые
`auth-server`/`auth-servers` и `backend-server`/`backend-servers` переводятся в группы
`auth` и `backend` через `ConfigSteps` pnLibrary; перед изменением библиотека создаёт
`config.yml.before-sync-*.bak`. Служебный `_config-version` принадлежит pnLibrary,
`config-version` обозначает прежнюю схему pnAuth.

При `/pnauth reload` сначала проверяется новый снимок, включая доступность маршрутов
на прокси. Ошибка YAML или проверки оставляет последнее корректное значение
`ManagedConfig` и работающие сервисы. Платформа и ядро получают один проверенный
снимок; повторного чтения файла после остановки старого ядра нет. Пароли, токены,
Redis URI и webhook отмечены `ConfigSecret` и скрываются библиотечной диагностикой.

```yaml
config-version: 14
locale: ru

messages:
  # LEGACY, MINI_MESSAGE, JSON или PLAIN
  # MINI_MESSAGE также поддерживает интерактивные теги pnAuth.
  format: MINI_MESSAGE

database:
  # SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC
  type: SQLITE
  file: auth.db
  mysql:
    host: 127.0.0.1
    port: 3306
    database: minecraft_auth
    username: ""
    password: ""
    use-ssl: true
    server-timezone: UTC

servers:
  auth:
    - server: auth
      online: 100
  backend:
    - server: hub
      online: 200
  # Включите на публичной сети, чтобы игрок не попал на backend до входа.
  require-auth-before-server: true

security:
  password:
    min-length: 8
    max-length: 64
    repeat-on-register: true
  login:
    max-attempts: 5
    lockout-seconds: 60
    ban-on-failed-login: true
    ban-seconds: 60
  hashing:
    algorithm: PBKDF2
    pbkdf2-iterations: 600000

features:
  session:
    # Выключено по умолчанию: один IP не является надёжным вторым фактором на NAT/VPN.
    restore-on-same-ip: false
    lifetime-minutes: 60
    timeout-seconds: 60
    reminder-seconds: 10
  totp:
    enabled: true
    max-attempts: 3
    lockout-seconds: 60
    setup-lifetime-seconds: 300
    issuer: "Minecraft Server"
    recovery-codes: 16
  captcha:
    enabled: false
    lifetime-seconds: 30
    max-attempts: 3

external-verification:
  # По умолчанию выключено: сначала настройте HTTPS callback и транспорт.
  enabled: false
  operations:
    - LOGIN
  lifetime-seconds: 300
  callback:
    host: 127.0.0.1
    port: 8765
    public-url: https://auth.example.com
  discord:
    enabled: false
    webhook-url: ""
  telegram:
    enabled: false
    bot-token: ""
    chat-id: ""
  vk:
    enabled: false
    access-token: ""
    peer-id: ""
    api-version: "5.199"
  custom:
    enabled: false
    url: https://auth.example.com/integrations/pnauth
    secret: "${ENV:PNAUTH_CUSTOM_PROVIDER_SECRET}"

cluster:
  # STANDALONE, SHARED_DATABASE, REDIS или HUB
  mode: STANDALONE
  node-id: proxy-1
  redis:
    uri: "${ENV:PNAUTH_REDIS_URI}"
    stream: pnauth:events
  hub:
    url: https://auth.example.com
    client-id: proxy-1
    client-secret: "${ENV:PNAUTH_HUB_CLIENT_SECRET}"
    connect-timeout-millis: 5000
```

`messages/messages_ru.yml` и `messages/messages_en.yml` создаются автоматически. Меняйте значения и оформление свободно. При обновлении отсутствующие ключи берутся из встроенного перевода. При одноразовой миграции старых раздельных `dialog.error`, `dialog.retry` и `dialog.retry_hover` создаётся файл `.bak`, после чего они объединяются в один `dialog.error`.

Командные ответы (`usage`, `prompt`, `result`, `status`, `access`, `admin`), сообщения CAPTCHA и причины отключения также находятся в этих файлах. Стандартные белые строки автоматически получают редактируемый MiniMessage-префикс и цвет; перед одноразовым обновлением существующего файла создаётся `.bak`. Paper, Folia, BungeeCord и Velocity используют один и тот же компонентный конвейер — платформенные адаптеры не отправляют форматированные строки через `sendMessage(String)`.

### MiniMessage и действия pnAuth

Рекомендуемый формат сообщений — `MINI_MESSAGE`. Он поддерживает стандартные теги Adventure MiniMessage: цвета, HEX, градиенты, decorations, hover, click и вложенные компоненты. pnAuth добавляет к ним безопасное пространство действий `auth`. Строка, содержащая `<auth:...>`, всегда разбирается как MiniMessage даже при другом общем формате, поэтому интерактивное действие одинаково работает на всех поддерживаемых платформах.

Синтаксис действия:

```text
<auth:название_действия>видимый текст или другие MiniMessage-теги</auth>
```

| Действие | Назначение |
|---|---|
| `open_dialog` | Повторно открыть нативное окно регистрации или входа для текущего игрока |

pnAuth самостоятельно преобразует действие в совместимый click event для BungeeCord, Velocity и Paper; внутренняя служебная команда в конфигурации не раскрывается. При неизвестном действии pnAuth выводит в консоль ошибочное имя и список доступных действий, а действие не выполняется.

Полное сообщение об ошибке, включая префикс, причину, hover и кнопку, хранится одной строкой:

```yaml
dialog:
  error: "<dark_gray>[<light_purple><bold>pnAuth</bold></light_purple>]</dark_gray> <red>{error}</red> <gray>Окно закрыто.</gray> <auth:open_dialog><hover:show_text:'<gray>Нажмите, чтобы снова открыть окно</gray>'><gradient:#a855f7:#38bdf8><bold>[Повторить вход]</bold></gradient></hover></auth>"
```

Плейсхолдер `{error}` заменяется безопасно: содержимое ошибки не интерпретируется как новый MiniMessage-тег. Неизвестные `auth`-действия не выполняются. Для немедленного автоматического повторного открытия формы без сообщения используйте:

```yaml
ui:
  dialogs:
    reopen-on-failure: true
```

### Анимация проверки пароля

Во время фактической проверки пароля pnAuth показывает непрерывный title без очистки между кадрами. Стандартный пресет содержит 48 уникальных фаз и обновляется каждые 2 игровых тика. `stay-millis` задаёт время естественного исчезновения title, а не скорость кадра.

```yaml
ui:
  processing-title:
    enabled: true
    animation:
      # NONE — без анимации; GRADIENT — плавные фазы; FRAMES — собственный список кадров.
      type: GRADIENT
      colors: ["#7c3aed", "#a855f7", "#6366f1", "#38bdf8", "#7c3aed"]
      frame-count: 48
      # Для FRAMES каждый элемент поддерживает MiniMessage и плейсхолдер {text}.
      frames: []
    timings:
      # 2 тика = 100 мс. Меньшее значение обновляет title быстрее.
      frame-interval-ticks: 2
      stay-millis: 5000
```

Пользовательские `colors`, `frame-count`, `frames` и timings не заменяются обновлением. Автоматическая миграция применяется только к точным старым стандартным пресетам pnAuth.

## База данных

Для одиночного прокси достаточно SQLite. Для сети используйте одну общую базу:

```yaml
database:
  type: MYSQL
  mysql:
    host: 127.0.0.1
    port: 3306
    database: minecraft_auth
    username: minecraft
    password: change-me
    use-ssl: true
    server-timezone: UTC
```

Не храните `config.yml`, базы данных и `totp.key` в публичном репозитории. Они уже исключены через `.gitignore`.

Для MySQL, MariaDB и PostgreSQL TLS включён по умолчанию и проверяет сертификат сервера. Отключайте `use-ssl` только для локальной доверенной базы; для PostgreSQL установите корректный корневой сертификат в настройках драйвера/системы.

## Внешнее подтверждение

Модуль находится внутри pnAuth и использует общий verification-ticket ядра. Отдельный JAR или платформенная копия логики не нужны. Для выбранных операций плагин отправляет в Discord, Telegram и/или VK две кнопки: разрешить и отклонить. Ссылка одноразовая и подписана HMAC. Обычное открытие выполняет только безопасный просмотр; окончательное решение отправляется отдельным POST-нажатием, поэтому предпросмотр ссылок мессенджером не может случайно подтвердить вход.

Перед включением:

1. Направьте публичный HTTPS-адрес, например `https://auth.example.com`, через reverse proxy на `127.0.0.1:8765`.
2. Заполните настройки хотя бы одного транспорта.
3. Выберите действия в `operations` и установите `enabled: true`.
4. Не публикуйте `config.yml`: webhook и токены дают доступ к отправке сообщений от ваших ботов.

Если callback-сервер не может запуститься или конфигурация неполна, pnAuth завершает запуск с ошибкой вместо небезопасного обхода подтверждения.

## Синхронизация сети

- `STANDALONE` — один прокси/сервер и локальная база.
- `SHARED_DATABASE` — небольшая сеть использует общую MySQL/MariaDB/PostgreSQL базу. Служебная таблица передаёт только события сброса локальных сессий.
- `REDIS` — узлы используют общий SQL и Redis Streams как fan-out транспорт событий. Каждый узел читает поток со своей позиции; consumer group намеренно не используется, иначе событие получил бы только один прокси.
- `HUB` — пароли, password hash, TOTP и recovery-коды находятся только в SQL-базе Hub. Прокси отправляет пароль по HTTPS в момент операции; запрос подписывается HMAC-SHA256 с timestamp и nonce. Hub никогда не возвращает hash.

`REDIS` поддерживает `redis://` и `rediss://`; для удалённого Redis используйте только TLS. В событиях программно запрещены поля, содержащие `password`, `hash`, `secret`, `token`, `credential` или `recovery`.

Изменение безопасности (смена пароля или удаление аккаунта) сначала фиксируется в авторитетной SQL-базе/Hub и немедленно отзывает локальную сессию. Событие синхронизации атомарно сохраняется в каталоге `cluster-outbox` и повторяется до тех пор, пока Redis, Hub или SQL-транспорт не подтвердит запись. Недоступность транспорта не откатывает новый пароль к старому. После смены пароля также очищается trusted-IP session, поэтому повторное подключение всегда требует уже новый пароль. Дубликаты событий безопасны: операции отзыва сессии идемпотентны.

Запуск Hub:

```bash
java -jar pnAuth-hub-1.1.0.jar /path/to/pnauth-hub
```

При первом запуске создаётся документированный русский `hub.yml`. Hub рекомендуется слушать на `127.0.0.1` за HTTPS reverse proxy. Секрет каждого node указывается через переменную окружения и должен содержать минимум 32 символа.

Пользовательский `custom` provider получает событие `pnauth.verification.v1`. Подписываются HTTP method, path, timestamp, nonce и SHA-256 тела. Это позволяет подключить собственный сайт, панель или бота без доступа к SQL и паролям.

Пошаговый старт и готовые примеры для PHP, Python, Node.js, Java/Spring и Go: [docs/custom-verification/README.md](docs/custom-verification/README.md). Полная спецификация, SQL-схема, nginx и production checklist: [docs/CUSTOM_VERIFICATION_RU.md](docs/CUSTOM_VERIFICATION_RU.md).

## Автономная авторизация на Paper/Folia

Paper/Folia — полноценный самостоятельный режим pnAuth без BungeeCord или Velocity. Плагин сам обрабатывает join, регистрацию, вход, TOTP и native dialog, а до авторизации блокирует настроенные действия игрока.

После завершения асинхронной загрузки профиля Paper автоматически запускает общий auth UI. Native dialog передаётся через единый PacketEvents-транспорт, одинаковый для Paper/Folia, BungeeCord и Velocity; отдельные ванильные команды `dialog show/clear` не используются. На неподдерживаемом клиенте игрок получает оформленную командную подсказку из `messages_<locale>.yml`. Внутренняя команда `_pnauthui` объявлена самим плагином и используется только безопасными действиями `<auth:...>`.

```yaml
paper:
  teleport:
    enabled: true
    world: auth
    x: 0.5
    y: 100.0
    z: 0.5
    yaw: 0.0
    pitch: 0.0

  success-teleport:
    # ORIGINAL, SPAWN, CUSTOM или NONE
    destination: ORIGINAL
    delay-millis: 500
    world: world
    x: 0.5
    y: 80.0
    z: 0.5
    yaw: 0.0
    pitch: 0.0

  restrictions:
    movement: true
    chat: true
    commands: true
    interaction: true
    breaking: true
    placing: true
    inventory: true
```

- `ORIGINAL` возвращает игрока в сохранённую точку входа.
- `SPAWN` отправляет на spawn указанного мира.
- `CUSTOM` использует заданные координаты.
- `NONE` не выполняет телепортацию после авторизации.

Планировщики телепортации совместимы с региональной моделью Folia. Для автономного Paper не нужен proxy-сервер; используется тот же универсальный JAR pnAuth.

## Limbo

Встроенный PicoLimbo отключён по умолчанию. При включении `limbo.enabled: true` добавьте его `server-name` в `servers.auth`; pnAuth распознает Limbo по совпадению имени автоматически. Поле `type` у маршрутов не требуется. Имена в `servers.backend` должны отличаться от `limbo.server-name`. Бинарный файл загружается только из заданного URL и проверяется SHA-256.

## API

Расширение получает собственный `ModuleContext` при регистрации в pnLibrary.
Используйте его задачи, команды, события и сервисы; создавать `PluginId` или новый
scope вручную не требуется. После запуска pnAuth сервис доступен как
`module.services.require(AuthApi::class.java)`. После `/pnauth reload` получите его заново.

### События

Подписки принадлежат модулю расширения и снимаются при его закрытии. Отдельную
подписку можно закрыть раньше через `EventSubscription.close()`.

```kotlin
import org.pnfolder.pnlibrary.api.events.listener.EventSubscription
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import ru.privatenull.pnauth.event.PreAuthOperationEvent
import ru.privatenull.pnauth.event.UserAuthenticatedEvent
import ru.privatenull.pnauth.extension.AuthOperation

fun watchLogins(module: ModuleContext, log: (String) -> Unit): EventSubscription =
    module.events.subscribe(UserAuthenticatedEvent::class.java) { event ->
        log("${event.username()} authenticated via ${event.cause}")
    }

fun guardMaintenance(module: ModuleContext, maintenance: () -> Boolean): EventSubscription =
    module.events.subscribe(PreAuthOperationEvent::class.java) { event ->
        if (event.context.operation == AuthOperation.SERVER_ACCESS && maintenance()) {
            event.cancel("maintenance")
        }
    }
```

События сессий, аккаунтов и безопасности наследуют `AuthEvent`; пользовательские
уведомления также наследуют `UserAuthEvent`. Отменяемый `PreAuthOperationEvent`
наследует `ResultedEvent<ComponentResult>` pnLibrary и регистрируется отдельно.
Приоритеты и параметры подписки задаются библиотечными `EventScope.on(...)` или
перегрузками `subscribe(...)`. Собственных `ListenerOptions`, decision history
и шины pnAuth больше нет.

Обработчик работает в потоке, завершившем операцию. Для UI, телепортации и другого
платформенного кода выберите соответствующий `TaskExecution` через задачи модуля.

### Игроки, задачи и dialogs

`AuthEnvironment` предоставляет `Audiences`, `NetworkProxy`, dialogs и display.
Игроки — библиотечные `OnlinePlayer`; прокси-операции используют `NetworkPlayer`.
На Paper/Folia для `TaskExecution.entity(...)` нужен нативный игрок из
`environment.taskTarget(id)`, поскольку сам `OnlinePlayer` не является нативной entity.

```kotlin
import net.kyori.adventure.text.Component
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import org.pnfolder.pnlibrary.api.tasks.TaskHandle
import org.pnfolder.pnlibrary.api.tasks.spec.TaskExecution
import org.pnfolder.pnlibrary.api.tasks.spec.TaskSpec
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.dialog.model.DialogForm
import java.util.UUID

fun showVerificationForm(
    module: ModuleContext,
    api: AuthApi,
    playerId: UUID,
    verify: (String) -> Unit
): TaskHandle? {
    val environment = api.platform() ?: return null
    val target = environment.taskTarget(playerId)
    // На Paper игрок уже мог отключиться до получения нативной entity.
    if (environment.proxy == null && target == null) return null
    val execution = if (target == null) TaskExecution.global() else TaskExecution.entity(target)
    return module.tasks.schedule(TaskSpec.builder().execution(execution).action {
        val player = environment.audiences.player(playerId) ?: return@action
        if (!environment.dialogs.supported(player)) return@action
        val form = DialogForm.builder(Component.text("Проверка входа"))
            .text("code", Component.text("Код подтверждения"), 32, 200)
            .button(Component.text("Подтвердить")) { response ->
                response.string("code").ifPresent { verify(it) }
            }
            .build()
        environment.dialogs.show(player, form)
    }.build())
}
```

Transport ID формы генерируется для каждого показа; это идентификатор ответа
клиента, а не ID плагина или модуля. `PlayerDialogs` выполняет маршрутизацию ответов
и проверку принадлежности подключению. Для точной vanilla-схемы доступен `PlayerDialog`.
PacketEvents передаёт одинаковую структуру dialogs на всех поддерживаемых платформах.

Повторяющиеся задачи задаются через `TaskSpec.delay(...).interval(...)`; отмена —
через возвращённый `TaskHandle.cancel()`. Для связи с игроком и отмены при его выходе
расширение хранит handle и закрывает его в своём обработчике выхода. Системы
`platform.tasks().repeating/find/cancelAll` в pnAuth больше нет.

### Внешнее подтверждение и display

`api.extensions().register(id, priority, hook)` регистрирует policy hook. Он возвращает
`CompletionStage<AuthPolicyDecision>` с разрешением, отказом или
`requireVerification(provider, message, lifetime)`. Регистрацию следует закрыть
при отключении расширения. `VerificationRequiredEvent` сообщает о новом ticket;
`approve(ticketId)` и `deny(ticketId)` завершают проверку.

Для login/TOTP внешняя проверка начинается в фазе `CREDENTIAL_VERIFIED`, после
проверки пароля или кода. Ticket связан с поколением сессии и имеет TTL; старое
подтверждение после переподключения не авторизует новую сессию. Пароли, коды TOTP
и recovery-коды не передаются в события или tickets.

`api.display()` управляет actionbar, title и bossbar. Идентификатор display
локален для игрока; `find...`, изменение handle и `close/remove...` позволяют
продолжать или завершать показ. `Duration.ZERO` означает показ до явного удаления.
Все платформы отправляют UI через аудитории pnLibrary и Adventure.

`ExtensionKernel` объединяет доступ к событиям, библиотечному `ServiceManager`,
display, окружению и auth policy hooks. Для собственного сервиса используйте
`module.services.register(MyService::class.java, implementation, priority)`;
для получения — `module.services.require(MyService::class.java)`. Регистрации
принадлежат модулю расширения и удаляются при его закрытии.

## Сборка и проверка

Для локальной dev.11 сначала выполните `gradlew.bat publishToMavenLocal` в pnLibrary,
затем в pnAuth:

```powershell
./gradlew.bat clean test dist
```

Итоговый универсальный JAR появится в `build/dist/`.

### Тюнинг производительности

В плагине операции выполняются задачами pnLibrary; pnAuth ограничивает число ожидающих
операций. Свойство ниже задаёт бюджет активных работников в этом лимите, а при
автономном использовании `AuthService` — размер его собственного пула (1–64):

```text
-Dpnauth.workerThreads=8
```
