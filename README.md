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

- Тексты по умолчанию на русском. Язык в конфиге больше не выбирается: свои тексты правьте в `texts/`.
- Пароли PBKDF2, BCrypt или Argon2id; PBKDF2-HMAC-SHA256 с 600 000 итераций используется по умолчанию.
- Защита паролей: без ника, без простых и запрещённых слов, проверка по базе утечек Have I Been Pwned.
- Двухфакторная аутентификация с зашифрованными TOTP-секретами и одноразовыми recovery-кодами.
- Ограничение неудачных попыток, временная блокировка и лимиты аккаунтов по IP.
- Command- и native dialog-интерфейсы, CAPTCHA, title/actionbar-напоминания.
- Боты Telegram, VK и Discord: привязка аккаунта, подтверждение входа кнопкой, меню с киком, новым паролем и отвязкой.
- SQLite, H2, MySQL, MariaDB, PostgreSQL или произвольный JDBC URL.
- Импорт из AuthMe, nLogin, LimboAuth, McAuth и TiaAuth.

## Если виртуальное лобби не скачалось

pnAuth пробует скачать PicoLimbo три раза. Если не вышло, прокси всё равно запускается, а в конце появляется карточка
«ВИРТУАЛЬНОЕ ЛОББИ НЕ ЗАПУЩЕНО» с тремя путями: качать через `network.proxy.address`, положить файл вручную
(в карточке есть ссылка и путь, затем `limbo.auto-download: false`) или отключить лобби (`limbo.enabled: false` и свой
сервер в `servers.auth`). Повторить без перезапуска прокси: `/pnauth reload`. Что не скачано: `/pnauth downloads`.
Пока лобби нет, игроки получают сообщение «Вход временно недоступен».

## Размер jar и скачиваемые библиотеки

Сам jar маленький (около 3,7 МБ): тяжёлые библиотеки в него не вшиты, их скачивает pnLibrary из Maven Central при первом
обращении и запоминает. Драйвер базы качается, только когда вы выбрали эту базу (SQLite, MySQL, MariaDB, H2, PostgreSQL),
MongoDB — при переносе из Mongo, Jackson — на старте. JNA и Argon2 качаются тоже на старте, если выбран алгоритм
ARGON2 или в базе есть такие пароли (JNA — ещё и для PicoLimbo), BouncyCastle — если в базе есть старые хеши
(MD2, MD4, Tiger, Whirlpool, BLAKE2b), которых нет в обычной Java. Поэтому во время входа игрока ничего не скачивается;
после переноса паролей на работающем сервере библиотека скачается при первой проверке или на следующем старте.
Запуск идёт дальше только после загрузки, в консоли виден счётчик «k из N» (Jackson качается чуть раньше и в него не входит). Нужен доступ сервера в интернет при первом запуске;
без сети положите нужный jar в папку pnLibrary. Список и версии: `shared/.../libs/Libraries.java`. Hub, как отдельный
сервис, остаётся полным jar со всеми драйверами. Бинарники PicoLimbo, NanoLimbo и Paper и раньше скачивались с GitHub. Картинки бота (9 штук) тоже докачиваются
с GitHub в `.data/banners/` с проверкой SHA-256; нет сети или файла — сообщения идут без картинки.

## Сайт-документация

Папка `site/` — статический сайт без сервера и сборки: откройте `site/index.html` в браузере или запустите
`python -m http.server --directory site`. Страницы по функциям с макетами сообщений Minecraft и Telegram, раздел
«Все настройки» (по странице на каждый файл: путь, тип, значение по умолчанию и объяснение каждой настройки, весь файл с
подсказками при наведении) и поиск по документации и настройкам (Ctrl K). Сайт ничего не хранит от себя:
`site/defaults.js` создаёт тест `SiteDefaultsTest` из настоящих файлов, которые pnAuth пишет при первом запуске, поэтому
описания, значения и тексты сообщений совпадают с плагином. Обновить после правки настроек:
`PNAUTH_SITE=site ./gradlew :shared:test --tests '*SiteDefaultsTest'`. Размещение на GitHub Pages — позже.

## Установка

1. Соберите pnAuth и соответствующую pnLibrary (для этой сборки — `0.1.0-dev.11`).
2. Поместите оба JAR в каталог `plugins` BungeeCord, Velocity или Paper/Folia.
3. Запустите прокси один раз. В `plugins/pnAuth` появятся файлы настроек и папка `texts/` с текстами.
4. Настройте нужные файлы (база — `database.yml`, серверы — `servers.yml`), затем перезапустите прокси.

Требуется Java 17 или новее. На сети из нескольких прокси используйте общую MySQL/MariaDB/PostgreSQL базу и одинаковый файл `totp.key` на всех узлах. Не публикуйте этот ключ: без него нельзя расшифровать 2FA-секреты.

## Основные команды

| Команда | Назначение |
| --- | --- |
| `/register <пароль> <повтор>` | Регистрация аккаунта |
| `/login <пароль>` | Вход |
| `/logout` | Выход из текущей сессии |
| `/changepassword <старый> <новый>` | Смена пароля |
| `/unregister <пароль>` | Удаление своего аккаунта. По умолчанию выключено (`unregister.enabled` в `commands.yml`) |
| `/totp enable <пароль>` | Начать настройку 2FA (пароль обязателен) |
| `/totp verify <код>` | Подтвердить настройку или войти с 2FA |
| `/totp disable <пароль> <код>` | Отключить 2FA |
| `/status` | Показать статус авторизации |
| `/link [telegram | vk | discord | accept | remove <мессенджер>]` | Привязки к ботам Telegram, VK и Discord |
| `/auth ui <auto\|on\|off>` | Выбрать dialog UI или команды |

### Администрирование

Игроку команды администратора (и `reload`) доступны только после входа, даже при выданных правах. Консоль может
всегда. На Paper без `online-mode` лицензионные аккаунты тоже входят по паролю.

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
| `/pnauth info <игрок>` | `pnauth.admin.commands.info` |
| `/pnauth ip <IP или игрок> [страница]` | `pnauth.admin.commands.ip` |
| `/auth session [on|off]`, `/auth notices [on|off]` | любой вошедший игрок: свой вход без пароля по IP и свои сообщения бота о новом месте и входе. Другим игрокам — `/auth session <ник> on|off` с правом `pnauth.admin.commands.prefs`. Настройки: `session.player-choice`, `session.default-on`, `protection.notices-default-on` |
| `/pnauth history <игрок> [страница]` | `pnauth.admin.commands.history` — последние 50 успешных входов: время, способ, IP |
| `/pnauth sessionreset <игрок>` | `pnauth.admin.commands.sessionreset` — сбросить сессию: игрок в сети выходит из аккаунта, без сети следующий вход по паролю |
| `/pnauth forcelink <игрок> <telegram|vk|discord> <id чата> [имя]` | `pnauth.admin.commands.forcelink` — привязать мессенджер без кода (бот должен работать на этом прокси) |
| `/pnauth backup [list \| restore <файл>]` | `pnauth.admin.commands.backup` |
| `/pnauth alerts` | `pnauth.admin.commands.alerts` |
| `/pnauth limbo [restart]` | `pnauth.admin.commands.limbo` |
| `/pnauth unlock <игрок или IP>` | `pnauth.admin.commands.unlock` |
| `/pnauth config` | `pnauth.admin.commands.config` |

`/pnauth` без аргументов в консоли показывает список админ-команд с кнопками.

- `info` — карточка игрока: в сети ли и вошёл ли, UUID (копируется кликом), дата и IP регистрации, последний вход,
  2FA и premium, привязки ботов, сколько аккаунтов на том же IP. Внизу кнопки: «Новый пароль», «Авторизовать», «Лицензия»,
  «Удалить». IP в карточке кликабельны: открывают `/pnauth ip`.
- `ip` — все аккаунты, которые регистрировались или последний раз входили с этого IP. Вместо IP можно указать ник:
  берётся его последний IP. Удобно искать твинков.
- `backup` — снять копию базы сейчас; `backup list` — последние копии; `backup restore <файл>` — вернуть из копии.
- `alerts` — выключить или снова включить себе уведомления о мультиаккаунтах. Выбор хранится в базе и
  переживает перезапуск.
- `unlock` — снять с ника задержку перезахода, блокировку входа после неверных паролей и бан его последнего IP.
  С IP снимает бан. Если блокировки есть, они видны в `info` с кнопкой «снять».

Команду `pnauth reload` можно выполнить непосредственно в консоли без начального `/`.
Перед применением pnAuth проверяет новый YAML; при ошибке действующая конфигурация продолжает работать.
Успешная перезагрузка пересоздаёт сервисы, зависящие от настроек. Встроенный Limbo, у которого настройки
не менялись, продолжает работать без паузы; если же раздел `limbo` изменили (мир, измерение, tab-список,
boss bar, заголовок, provider, адрес или порт), `/auth reload` перезапускает только этот Limbo — прокси
перезапускать не нужно. Отдельно перезапустить Limbo можно командой `/auth limbo restart [имя]`.

Premium-режим меняет режим аутентификации прокси, поэтому он доступен только администратору через `/auth forcepremium`; обычной команды самообслуживания нет.

## Конфигурация

В папке `plugins/pnAuth` десять файлов настроек, без подпапок. Тексты для игроков лежат отдельно, в `texts/`.
Список файлов с описаниями в игре: `/pnauth config`.

```text
plugins/pnAuth/
├── config.yml          язык, вход, что нельзя до входа, экран входа, форматы, журналы
├── database.yml        база аккаунтов и резервные копии
├── servers.yml         серверы входа и после входа
├── commands.yml        команды игроков и ярлыки
├── security.yml        пароль, попытки входа, ник, аккаунты на IP, хеширование
├── login-methods.yml   вход без пароля, лицензия, 2FA, капча
├── figures.yml         фигуры из блоков рядом с карточками входа
├── messengers.yml      привязка к Telegram, VK, Discord и боты
├── network.yml         исходящий прокси и сеть из нескольких прокси
├── limbo.yml           встроенный Limbo
├── paper.yml           только Paper/Folia: точка ожидания и запреты до входа
└── texts/
    ├── login.yml       экран входа: приветствие, подсказки, напоминания, title, окно входа, кик
    ├── security.yml    пароль, неверные попытки, ник, аккаунты на один IP
    ├── 2fa.yml         2FA
    ├── captcha.yml     капча
    ├── session.yml     вход без пароля
    ├── messengers.yml  привязка к мессенджерам в игре
    ├── commands.yml    ответы команд, подсказки, /status
    ├── admin.yml       админ-команды и уведомления
    └── telegram.yml, vk.yml, discord.yml   тексты ботов: разделы messages и buttons
```

У каждого файла есть шапка, у каждой настройки — комментарий. `paper.yml` создаётся только на Paper и Folia.

### Если pnAuth не запустился

pnAuth включается целиком или никак. Если запуск не удался (стоит другой плагин авторизации, заняты команды,
ошибка настроек или базы), он снимает команды, не запускает боты и Limbo, пишет в консоль карточку «PNAUTH НЕ ЗАПУСТИЛСЯ»
с причиной и тем, что сделать, и **не пускает игроков**, чтобы никто не вошёл без пароля. Подробности: `pnauth/logs/startup-error.log`.
Исправив причину, перезапустите сервер.

### Время

Время везде пишется с единицей: `700ms` (миллисекунды), `30s` (секунды), `5m` (минуты), `2h` (часы), `1d` (дни),
`2w` (недели), `6mo` (месяцы по 30 дней), `1y` (годы по 365 дней). Можно складывать: `1h30m`. `m` — минуты,
месяцы только `mo`. Число без единицы читается как секунды,
ISO-запись (`PT1M`) тоже понимается. `0s` значит «выключено» или «без ожидания», это сказано в комментарии к настройке.

### Как читаются файлы

- Файлы описаны классами с аннотациями pnLibrary и регистрируются в модуле pnAuth. pnLibrary создаёт их с
  комментариями, дописывает новые настройки при обновлении и сохраняет ваши значения, порядок и комментарии.
- Каждый файл проверяется вместе с остальными. Если правка ломает настройки, остаётся прошлое рабочее значение этого
  файла, а в консоли написано, в каком файле ошибка.
- `/pnauth reload` сначала проверяет новые файлы, включая маршруты на прокси, и только потом применяет их.
- Пароли, токены, адреса Redis и Hub, адрес прокси скрываются в диагностике pnLibrary.

### Перенос старых настроек

При запуске или `/pnauth reload` pnAuth сам переносит прежние раскладки в нынешнюю:

- единый `config.yml` версий до 1.3.3;
- папки `security/`, `methods/`, `messengers/`, `network/`, `system/` с текстами в секциях `texts:`;
- старые `messages/messages_ru.yml` и `messages/messages_en.yml`.

Переносятся только значения, которые вы меняли. Время из чисел (`lockout-seconds: 60`) становится записью с единицей
(`lockout: 1m`). Старые файлы уезжают в папку `old-config/`, с той же дорожкой. Повторный запуск ничего не трогает.

### Основные настройки

```yaml
# config.yml
text-format: MINI_MESSAGE  # как написаны тексты: MINI_MESSAGE, LEGACY (&c), JSON или PLAIN
login:
  timeout: 1m              # сколько времени на вход
  register-timeout: 0s     # новичку на регистрацию; 0s — как timeout
  remind-every: 10s
  password-in-chat: true   # пароль и код 2FA можно просто написать в чат
before-login:
  block-chat: true
  block-movement: true
  allowed-commands: [auth, pnauth, register, login, ...]
interface:
  dialogs: {enabled: true, fallback-to-commands: true, min-client-protocol: 771}
  title: false
  actionbar: false
  bossbar: {enabled: false, color: GREEN}
  ghast: {enabled: true}   # рисунок гаста, см. «Гаст»
formats:
  date: {pattern: 'dd.MM.yyyy HH:mm', locale: '', zone: ''}
  duration: MEDIUM         # SHORT 5м 9с, MEDIUM 5 мин 9 сек, FULL 5 минут 9 секунд, CLOCK 05:09
  list: {separator: '', last-separator: ''}
logs:
  folder: logs
  rotate-size-mb: 50       # больший файл сжимается в .gz
  registrations: {file: true, console: false}
  logins: {file: true, console: false}
  password-changes: {file: true, console: false}
```

Даты из `formats` видны в `/pnauth info`, в списке копий базы, у ботов и в журналах. В любом тексте рядом с числом
секунд есть длительность: `{seconds}` → `{duration}`, `{timeout}` → `{timeout_duration}`, `{ban_seconds}` → `{ban_duration}`.

```yaml
# database.yml
type: SQLITE               # SQLITE, H2, MYSQL, MARIADB, POSTGRESQL или JDBC
file: auth.db
connection:
  host: 127.0.0.1
  port: 0                  # 0 — стандартный: 3306 для MySQL и MariaDB, 5432 для PostgreSQL
  database: minecraft_auth
  username: ''
  password: ''
  ssl: true
  timezone: UTC
url: ''                    # только для type: JDBC
backup: {enabled: true, every: 1d, keep: 7, folder: backups}
```

```yaml
# servers.yml
auth:
  - server: auth
    online: 100
backend:
  - server: hub
    online: 200
balancer: LEAST_PLAYERS
require-auth-before-server: true   # не выпускать с серверов входа до входа
forced-hosts: {}                   # play.example.com: survival
```

```yaml
# security.yml
password:
  min-length: 8
  max-length: 64
  repeat-on-register: true
  forbid-only-digits: false
  min-digits: 0
  min-letters: 0
  leaks: {check-on-register: true, warn-on-login: true, min-count: 1, timeout: 3s}
attempts: {max: 5, lockout: 1m, ip-ban: true, ip-ban-time: 1m}
rejoin-delay:
  after-failed-login: 5s   # вышел, так и не войдя: мешает ботам перебирать пароли
  after-play: 0s           # после обычной игры: защита от дюпов через перезаход
nickname:
  pattern: '^[A-Za-z0-9_]{3,16}$'
  check-on-join: true            # отказ сразу при входе, с объяснением
  require-original-case: true    # Steve не войдёт как steve
accounts-per-ip: {max-online: 10, max-registered: 10, recent-days: 0, ignore-ips: [127.0.0.1]}
hashing: {algorithm: PBKDF2}
```

Задержка перезахода хранится в памяти прокси и сбрасывается при перезапуске. Игрок видит, сколько осталось ждать.
Снять задержку: `/pnauth unlock <игрок>`.

```yaml
# login-methods.yml
session:
  enabled: false           # один IP — ненадёжный второй фактор за NAT и VPN
  lifetime: 1h
  ignore-ips: [127.0.0.0/8]
  client: {enabled: true, allowed-differences: 0, wait: 5s}
premium: {enabled: true}
totp: {enabled: true, max-attempts: 3, lockout: 1m, setup-time: 5m}
captcha:
  enabled: false
  modes: [map, chat]
  answer-time: 1m
  protection: {max-failures: 6, window: 10m, block-times: [1m, 5m, 30m, 2h], forget-after: 1d}
```

```yaml
# commands.yml
login:
  enabled: true
  aliases: [l]
  cooldown: 700ms          # 0s — без ожидания
  permission: ''           # пусто — всем
unregister:
  enabled: false           # игрок не удаляет свой аккаунт сам
shortcuts:                 # своя команда → команда pnAuth с аргументами
  vk: link vk
  tg: link telegram
```

Свои алиасы и ярлыки команд входа сами попадают в список команд, разрешённых до входа. Ярлык с именем
уже существующей команды пропускается. Ярлыки ведут только на команды pnAuth.

```yaml
# messengers.yml
link:
  remind: true                   # после входа напомнить, что аккаунт не привязан
  remind-after: 3s
  required-on-servers: [secure]  # сюда пускают только с привязкой
  bypass-permission: pnauth.bypass.require-link
telegram: {enabled: false, token: '', code-lifetime: 5m, login-timeout: 2m}
vk: {enabled: false, token: '', group-id: 0}
discord: {enabled: false, token: ''}
```

### Прокси для ботов и сервисов (`network.yml`)

Нужен, если Telegram или Discord с сервера недоступны.

```yaml
# network.yml
proxy:
  address: socks5://логин:пароль@1.2.3.4:1080
  services:          # true — через address, false — напрямую, или свой адрес только для этого сервиса
    telegram: true
    discord: true
    vk: false
    leak-check: true
    hub: false
    downloads: true  # скачивание PicoLimbo и PacketEvents
  timeout: 10s
  headers: {}        # свои заголовки для HTTP-прокси, например Proxy-Authorization: 'Bearer токен'
cluster:
  mode: STANDALONE   # SHARED_DATABASE, REDIS или HUB
  node-id: server-1
  redis: {uri: '${ENV:PNAUTH_REDIS_URI}', stream: pnauth:events}
  hub: {url: https://auth.example.com, client-id: '', client-secret: '${ENV:PNAUTH_HUB_CLIENT_SECRET}', timeout: 5s}
```

Как записать адрес прокси:

| Запись | Что это |
| --- | --- |
| `http://логин:пароль@1.2.3.4:3128` | HTTP-прокси, `http://` можно не писать |
| `https://логин:пароль@proxy.site:443` | HTTPS-прокси |
| `socks5://логин:пароль@1.2.3.4:1080` | SOCKS5; `socks5h://` — DNS тоже через прокси |
| `socks4://userid@1.2.3.4:1080` | SOCKS4 |
| `1.2.3.4:1080:логин:пароль` | как в кабинете продавца прокси |
| `${ENV:PNAUTH_PROXY}` | из переменной окружения |
| `socks5://127.0.0.1:1080` | свой клиент: Xray, Clash, `ssh -D` |

SOCKS и HTTPS-прокси работают через локальный мост на `127.0.0.1`: HTTP-клиент Java сам их не умеет.
Если бот не подключился, в консоли будет подсказка про `network.yml`. Адрес прокси скрывается в диагностике.
Старый `network/proxy.yml` переносится сам.

### Тексты

Тексты лежат в `texts/` и создаются на русском. Ключи вложенные, без точек:

```yaml
# texts/security.yml
access:
  ip-online-limit:
    - '[message] <red>С вашего IP уже играет слишком много аккаунтов.'
```

- Удалите ключ, и при следующем запуске вернётся встроенный текст. Новые тексты при обновлении pnAuth дописываются сами.
- Текст без оформления сам получает значок и цвет, как встроенные.
- Тексты игроку — списки действий, см. «Действия в текстах».

Тексты ботов лежат в `texts/telegram.yml`, `texts/vk.yml` и `texts/discord.yml`, в разделах `messages:` и `buttons:`.

### MiniMessage и действия pnAuth

Рекомендуемый формат текстов — `MINI_MESSAGE`. Он поддерживает стандартные теги Adventure MiniMessage: цвета, HEX, градиенты, decorations, hover, click и вложенные компоненты. pnAuth добавляет к ним безопасное пространство действий `auth`. Строка, содержащая `<auth:...>`, всегда разбирается как MiniMessage даже при другом `text-format`, поэтому интерактивное действие одинаково работает на всех поддерживаемых платформах.

Синтаксис действия:

```text
<auth:название_действия>видимый текст или другие MiniMessage-теги</auth>
```

| Действие | Назначение |
|---|---|
| `open_dialog` | Повторно открыть нативное окно регистрации или входа для текущего игрока |

pnAuth самостоятельно преобразует действие в совместимый click event для BungeeCord, Velocity и Paper; внутренняя служебная команда в конфигурации не раскрывается. При неизвестном действии pnAuth выводит в консоль ошибочное имя и список доступных действий, а действие не выполняется.

Плейсхолдер `{error}` заменяется безопасно: содержимое ошибки не интерпретируется как новый MiniMessage-тег. Чтобы после неверного пароля сразу снова открывать окно без сообщения:

```yaml
# config.yml
interface:
  dialogs:
    reopen-on-failure: true
```

### Экраны

Экраны (`title` и `subtitle`) лежат в разделе `screen`:

```yaml
# texts/login.yml
screen:
  processing:             # пока проверяется пароль
    speed: 2              # тиков на кадр заголовка, 20 = 1 секунда
    subtitle-speed: 8     # своя скорость подзаголовка; без неё берётся speed
    title:
      - '<gold>Проверяем пароль'
      - '<yellow>Проверяем пароль'
    subtitle:
      - '<gray>Секунду.'
      - '<gray>Секунду..'
      - '<gray>Секунду...'
  login-success:
    title: '<green>С возвращением'
    subtitle: '<gray>Приятной игры!'
```

`title` и `subtitle` — одна строка или список кадров; кадры крутятся независимо. Экраны `processing`, `login-success`,
`register-success`, `error`, `waiting` лежат в `texts/login.yml`, `captcha` — в `texts/captcha.yml`,
`verification` — в `texts/messengers.yml`. Пустые `title` и `subtitle` отключают экран. Применяется по `/pnauth reload`.

### Вход этапами

Столбик этапов в чате, дорожка с оставшимся временем в боссбаре и крупное действие по центру экрана.
Включено по умолчанию: `config.yml → interface.steps`. С `false` вернётся прежняя карточка с гастом.
Тексты — раздел `steps` в `texts/login.yml`. Этапы работают только с `text-format: MINI_MESSAGE`.

Цвета этапов значат одно и то же везде: зелёный — пройдено, оранжевый — сейчас, серый — впереди,
красный — ошибка, голубой — вы в игре. Ошибка пишется прямо под этапом (`steps.error.*` в texts/login.yml),
перед отключением время и глаза гаста становятся оранжевыми. Пока игрок не вошёл, карточка в 10 строк
присылается заново, чтобы не гаснуть в чате.

Перед каждой карточкой идут пустые строки (`interface.steps.chat-gap`, по умолчанию 10), чтобы прежняя уезжала вверх.
На вход и регистрацию по умолчанию даётся 3 минуты (`timeout`).

### Настройки этапов

Всё в одном разделе `config.yml → interface.steps`:

```yaml
steps:
  enabled: true
  figure: random
  chat-gap: 10
  repeat-every: 8s   # как часто присылать карточку заново
  after-error: 3s    # сколько держится ошибка
  hurry-at: 15s
  bossbar:
    enabled: true
    color: BLUE
    overlay: PROGRESS
    dynamic-color: true
    fill: true       # растёт; false — убывает
    error-color: RED
  screen-title: true
```

Весь вид задаётся в `texts/login.yml → steps`: `card` — строки в чате (`done`, `current`, `failed`, `later`,
`hint`, `error`, `advice`, `result`, `result-hint`, `time`, `time-hurry`), `screen` — надпись по центру (`title`,
`subtitle`, `error-title`, `error-subtitle`), `bar` — боссбар (ещё `error`):

```yaml
bar:
  text: '{steps}   |   {time}'      # любой свой текст
  error: '<red>✖ {error}</red>   |   {time}'
  parts:                            # нужны только для {steps} и {time}
    done: '<green>✔ {step}</green>'
    current: '<bold><gold>{step}</gold></bold>'
    later: '<gray>{step}</gray>'
    separator: '  ›  '
    time: '<aqua>{time}</aqua>'
    time-hurry: '<gold>{time}</gold>'
```

Свой вариант — достаточно поменять `text`, остальное не трогать:
`text: '<gold>{player}</gold>, {step} <gray>({clock})</gray>'`. Подстановки: `{player}`, `{step}`, `{hint}`,
`{number}`, `{total}`, `{clock}` (время без оформления), `{time}`, `{steps}`.

### Фигуры

Рядом с этапами стоит одна из 36 фигур: гаст, крипер, кот, замок, меч, ракета и другие. Все они лежат в
`figures.yml`: можно править рисунок и цвета, выключать лишние и добавлять свои.

```yaml
figures:
  mine:                 # любой id латиницей
    enabled: true       # false — не выпадает случайно, но по id работает
    name: Моя
    name-en: Mine
    top-color: '#FFFFFF'
    bottom-color: '#3F6FE0'
    shape:              # до 10 строк по 16 клеток: X — тело, e — детали, точка — пусто
      - XXXXXXXXX
      - XeeXXXeeX
      - .XXXXXXX.
seasons:                # что выпадает при figure: season
  winter: [snowflake, tree, gift, penguin]
```

Какую показывать — настройка `config.yml → interface.steps.figure`:

| Значение | Что будет |
|---|---|
| `random` (по умолчанию) | новая на каждый вход |
| `player` | своя у каждого ника, всегда одна |
| `daily` | одна на всех, меняется каждый день |
| `season` | по времени года |
| `cat` | всегда эта |
| `ghast, cat, fox` | случайная из списка |

Боссбар входа по умолчанию компактный: «**Придумайте пароль.** *[90 сек.]*», и каждые три секунды подсказка
сменяется («Напишите в чат», «Или /register»). Настройки — `login/screen.yml → interface.steps.bossbar`:
`style: compact | classic` (classic — прежняя дорожка этапов) и `rotate-every`. Тексты — `steps.bar.compact*`
в `messages`. Все строки по очереди: `/pnauth bar` (право `pnauth.admin.commands.bar`).

**Перенос аккаунтов.** `/auth migrate <плагин> <адрес-базы> [логин] [пароль] [--check]`: BaronessAuth, AuthMe,
LimboAuth, nLogin, JPremium, LibreLogin, TiAuth, McAuth. Без аргументов команда показывает список (плагин можно
нажать), по Tab подставляются плагины, начало адреса и `--check` — пробный прогон без записи.

`/pnauth figures` — список, `/pnauth figures cat` — посмотреть (право `pnauth.admin.commands.figures`).

## Лобби на встроенном Paper

Если встроенный сервер входа — настоящий Paper (`limbo.provider: paper`, нужно `accept-eula: true`), pnAuth кладёт в его
`plugins/` свой маленький плагин **pnAuthLobbyAgent** (модуль `paper-agent`, собирается вместе с pnAuth и лежит внутри jar).
Он делает из Paper витрину для входа:

- пустой плоский мир, заданные время и погода (`limbo.world.time`, `limbo.weather`), спавн на (0.5, 65, 0.5);
- игроки не видят друг друга, ничего не ломают, не строят, не командуют, не пишут в чат и не умирают;
- по желанию — готовая схематика (`limbo.world.schematic`, Paper 1.13 и новее) и книга-инструкция в руках
  (`limbo.world.book`, одна строка — одна страница);
- сервер выключается сам, если умер процесс прокси, который его запустил.

Настройки лобби агент берёт из своего `plugins/pnAuthLobbyAgent/config.yml`: pnAuth пишет его сам при каждом запуске
по `config.yml → limbo` (спавн `limbo.world.spawn`, время, погода, схематика, книга), править его руками не нужно.

Пересылка игрока: `limbo.forwarding.mode` поддерживает NONE, LEGACY, MODERN (Paper 1.16.5 и новее) и BUNGEE_GUARD — для него
pnAuth сам кладёт плагин BungeeGuard (закреплённая версия, проверка SHA-256) и пишет его настройки с токенами из
`limbo.forwarding.tokens`.

Работает на всех версиях, которые умеет запускать pnAuth (`limbo.version`): 1.8.8, 1.12.2, 1.16.5 и latest, одним и тем же jar.
Схематики на 1.8.8 и 1.12.2 нет: WorldEdit 7 и формат Sponge появились в 1.13, агент пишет об этом в лог и всё равно поднимает лобби.
На 1.13+ WorldEdit докачивается сам (`limbo.auto-worldedit`, проверка SHA-512), если схематика задана.

Что разрешено игрокам в лобби, задаёт `limbo.rules` (по умолчанию — полная изоляция): `chat`, `commands` (список разрешённых
команд без `/`), `build`, `interact`, `drop`, `damage`, `mobs`, `hunger`, `see-each-other`, `join-messages`, `game-mode`.
Свои плагины, их настройки и карту кладите в папку из `limbo.overlay` (например `lobby-files/`, путь от папки pnAuth):
её содержимое при каждом запуске копируется поверх папки сервера (`plugins/Свой.jar`, `plugins/Свой/config.yml`, мир).
Файлы самого агента при этом не перезаписываются.

**Связь агента с прокси: её нет, и это намеренно.** pnAuth пишет агенту `plugins/pnAuthLobbyAgent/config.yml` (всё из
`limbo`, включая `rules`), агент читает файл при старте. После `/auth reload` pnAuth переписывает файл заново, а агент раз в две
секунды смотрит на него и применяет новые правила на лету. Если изменились только `rules`, Paper не перезапускается и
игроков не трогает. Любую другую настройку Limbo pnAuth применяет перезапуском этого Limbo.

Как это устроено и чем отличается от агента BaronessAuth — в [docs/paper-agent-breakdown.md](docs/paper-agent-breakdown.md).
Команда `/pnauth limbo` показывает состояние встроенного сервера.

### Несколько встроенных серверов

В `config.yml → limbo.extra` можно завести ещё серверы входа рядом с основным: ключ — имя на прокси, значения — те же
настройки, что у основного (`enabled`, `provider`, `port`, `world`, …). Подходят `nanolimbo` и `paper`; `pico` работает
внутри прокси и может быть только основным. Имена и порты проверяются при загрузке, имя нужно добавить в `servers.auth`.
У каждого своя папка: `.data/limbo/extra/<имя>/`. `/pnauth limbo` показывает состояние каждого, `/pnauth limbo restart [имя]`
перезапускает один или все. Служебные файлы вообще лежат в `.data/`, в папке плагина остаются только настройки.


## Если сервер не пустил после входа

`servers.yml → refusal-message`:

| Значение | Что видит игрок |
|---|---|
| `SERVER` (по умолчанию) | сообщение самого сервера: бан, белый список, версия. Нет сообщения — своя карточка по причине |
| `PNAUTH` | всегда свои карточки |

Свои карточки в `texts/login.yml → access`: `backend-old-client`, `backend-new-client` (`{server}`, `{client}`),
`backend-full` (`{online}`, `{max}`), `backend-refused` (`{reason}`), `backend-missing` — сервер не отвечает.
BungeeCord причину отказа плагину не отдаёт, там карточка выбирается по пингу сервера.

## Где отвязывать мессенджер

`messengers.yml → link`, для каждого мессенджера отдельно:

```yaml
link:
  unlink:
    telegram: [game, bot]   # и командой в игре, и кнопкой в боте
    vk: [game]              # только в игре
    discord: []             # только администратор
  unlink-permission: ''     # например pnauth.unlink.{service} — тогда в игре нужно право
```

Администратор: `/pnauth unlink <ник>` — что привязано, `/pnauth unlink <ник> <мессенджер|all>` — отвязать
(право `pnauth.admin.commands.unlink`). Пока мессенджер привязан, `/link telegram` показывает привязку, а не новый
код; пока код действует, повторная команда показывает тот же.

## Администраторы бота

`messengers.yml → telegram.admins` (так же у `vk` и `discord`): `owners`, `super-admins`, `admins` — списки ID,
ID узнаётся командой `/id`. Панель — `/admin`.

| Роль | Что может |
|---|---|
| admin | найти игрока, посмотреть, кикнуть |
| super-admin | ещё случайный пароль и отвязка, выдать и снять admin |
| owner | ещё выдать и снять super-admin |

Выданные из бота хранятся в базе pnAuth; ID из настроек из бота не снимаются.

## Отказ от привязки

Пока привязка ждёт подтверждения, её можно отклонить в игре (`/link deny` или кнопка «Отклонить») и отменить
в мессенджере кнопкой «Отменить привязку». Вторая сторона получает сообщение. Старые кнопки отвечают
«Подтверждать нечего».

## Карточки с таблицей

**Картинки.** Telegram-бот показывает картинку над сообщением. При первом запуске они копируются в папку `banners/` плагина. Чтобы заменить, положите туда свой png или jpg (1280×640) с тем же именем; перезапуск не нужен.

| Файл | Где |
|---|---|
| `welcome` | `/start` без привязанных аккаунтов |
| `link`, `linked` | подтверждение привязки и её успех |
| `login`, `denied` | запрос на вход и отклонённый вход |
| `password` | новый пароль |
| `warning` | предупреждение о подборе пароля |
| `account` | меню аккаунта текстом (когда вместо него приходит таблица или виджет, картинки нет) |
| `admin` | админ-панель |

`messengers.yml → banners.enabled: false` убирает все, `banners.off: [admin]` — отдельные. В VK и Discord картинок пока нет.

`messengers.yml → telegram-rich: true`: меню аккаунта и карточка игрока в админ-панели приходят как Rich Message
с заголовком и таблицей. Разметка — `menu-card` и `admin-player-card` в `texts/telegram.yml`. Если Telegram откажет,
придёт обычный текст.

## Карточка прямо в сообщении Telegram

`messengers.yml → telegram-widget: true`: «Мой аккаунт» и `/menu` присылают HTML-виджет с кнопками (обновить,
подтверждение, кик, новый пароль, отвязка). Домен и HTTPS не нужны. Рискованные кнопки требуют второго нажатия.
Если отправить виджет не вышло, приходит обычное меню.

## Мини-приложение Telegram

```yaml
telegram-mini-app:
  enabled: true
  public-url: https://auth.example.com/   # обязательно HTTPS
  host: 127.0.0.1
  port: 8790
```

pnAuth слушает обычный HTTP на `host:port`; HTTPS даёт ваш обратный прокси (nginx, Caddy) или туннель перед ним.
Кто открыл страницу, проверяется по подписи Telegram.

## Меню бота

В Telegram под полем ввода стоят кнопки «Мой аккаунт», «Все аккаунты», «Помощь», а в меню аккаунта: обновить,
подтверждение входа, сменить пароль (напишите новый сообщением, бот сразу его удалит), случайный пароль, кик,
отвязка. Кик и случайный пароль переспрашивают. Пароль из бота проходит те же правила, что и в игре.
В VK и Discord бот не может удалить ваше сообщение, поэтому там только случайный пароль.

## Ожидание подтверждения входа

Пароль принят, нужен ответ в мессенджере: таймер входа и подсказки «введите пароль» убираются, вместо них одна полоса, надпись и карточка с названием мессенджера. Повторный пароль не создаёт новый запрос. Отклонили кнопкой «Не я» или не успели — кик (`config.yml → login.kick`). Настройки: `config.yml → interface.waiting` тексты — `verification.*` и `screen.verification`.

| `config.yml → interface.waiting` | По умолчанию | Что делает |
|---|---|---|
| `enabled` | `true` | Отдельный экран ожидания. |
| `chat` | `true` | Карточка в чате. |
| `repeat-every` | `8s` | Как часто присылать карточку заново, пока ждём ответ. `0s` — один раз. |
| `show-hint` | `true` | Строка-подсказка под этапом. |
| `show-time` | `true` | Строка с временем на ответ. |
| `bossbar`, `color`, `overlay` | `true`, `PURPLE`, `PROGRESS` | Полоса сверху. |
| `title` | `true` | Крупная надпись по центру. |

## Защита из бота

| Что | Как работает |
|---|---|
| **Заморозить** (меню аккаунта) | Игрока выкидывает, в аккаунт не войти даже с паролем, запомненные места забываются. Разморозить: кнопка в боте или `/pnauth unfreeze <ник>`. Отвязка мессенджера тоже размораживает. |
| **Вход с нового места** | Сообщение после входа по паролю с незнакомого IP, кнопки «Это был я» и «Это не я» (заморозка). Приходит, только если подтверждение входа выключено: иначе вход и так спрашивают. |
| **Запомнить место** | Кнопка под подтверждённым входом (работает час). С этого IP вход не подтверждается 30 дней. «Забыть места» в меню отменяет. |

Администратор: `/pnauth freeze <ник>`, `/pnauth unfreeze <ник>` (права `pnauth.admin.commands.freeze` и `.unfreeze`). Настройки: `messengers.yml → protection` (`freeze`, `new-place-notice`, `remember-place`). В режиме `HUB` заморозка общая для всех прокси.

## Подбор пароля

Неверные пароли, неверные коды 2FA и отказы «Не я» складываются в историю (IP, время, сколько раз). Пока идёт подбор, в привязанный мессенджер приходит предупреждение с кнопками «Это был я» и сменить пароль. После входа предупреждение показывается в игре, пока игрок не ответит или не сменит пароль. Свои редкие опечатки с того же IP не показываются.

- `/pnauth security` — своя история, `/pnauth security ok` — это был я;
- `/pnauth security show` и `/pnauth security hide` — показывать дату и IP всегда или прятать;
- `/pnauth security <ник>` — чужая, нужно право `pnauth.admin.alerts`.

Дата и IP по умолчанию скрыты точками и видны только при наведении, чтобы не попасть на стрим или скриншот. Кнопка «👁 Показывать» в предупреждении и в истории открывает их насовсем, «🔒 Скрывать» прячет обратно. Выбор у каждого игрока свой и хранится в базе. Тексты: `security.alert`, `alert_hidden`, `line*`, `reveal`, `conceal`.

Настройки: `config.yml → login.password-alerts`.

## Когда выгоняет до входа

Кроме конца времени на вход, `config.yml → login.kick`:

| Настройка | По умолчанию | Что делает |
| --- | --- | --- |
| `on-lockout` | `true` | Пароль или код 2FA ввели неверно больше `security.yml → attempts.max` раз. Пока идёт блокировка, ник не пускает на сервер с того же IP. С другого IP владелец зайти может. |
| `on-denied` | `true` | Вход отклонили кнопкой «Не я» в мессенджере. |
| `on-expired` | `true` | Вход не подтвердили в мессенджере вовремя. `false` — вернуть к вводу пароля. |

Тексты: `kick.locked`, `kick.denied`, `kick.expired`, `access.locked`.

## Один аккаунт — один прокси

Аккаунт, который уже играет через один прокси, не пустят через другой. Работает в любом режиме, если у прокси одна база.

- Второе подключение отклоняется сразу, ещё до ввода пароля.
- Если пароль ввели на двух прокси одновременно, ник занимает один атомарный запрос к базе: остаётся тот, кто успел первым, второго выгоняет.
- Каждый запуск прокси получает свой номер, поэтому одинаковый `node-id` у всех прокси защиту не ломает.
- База недоступна — на подключении не пускают: лучше отказ, чем второй вход.
- Упал прокси — его отметки гаснут за 30 секунд, после этого игроки заходят через другой.
- После перезагрузки плагина уже вошедшие игроки снова занимают свои ники.

Выключается в `network.yml → cluster.single-session`. В `HUB` проверяется через Hub.

## Мультиаккаунты

Настройки в `security.yml`, раздел `accounts-per-ip`.

| Настройка | По умолчанию | Что делает |
| --- | --- | --- |
| `max-online` | `10` | сколько аккаунтов с одного IP могут играть одновременно |
| `max-registered` | `10` | сколько аккаунтов можно зарегистрировать с одного IP |
| `ignore-ips` | `[127.0.0.1]` | IP и подсети без лимитов, например `10.0.0.0/8` или `2001:db8::/32` |
| `show-names` | `true` | при отказе по лимиту показать игроку ники, уже зарегистрированные с его IP |
| `alerts.enabled` | `true` | сообщать админам о мультиаккаунтах |
| `alerts.from` | `2` | с какого числа аккаунтов на одном IP сообщать о новом |
| `alerts.on-register` | `true` | сообщать о новом аккаунте с общего IP |
| `alerts.on-refused` | `true` | сообщать об отказе по лимиту |
| `recent-days` | `0` | считать в лимите только аккаунты, заходившие за N дней; 0 — все |

Уведомления получают игроки с правом `pnauth.admin.alerts` и консоль:

- новый аккаунт зарегистрировался с IP, где уже есть другие (регистрация или последний вход), с их никами;
- игрок не пущен по лимиту регистраций. Если бот переподключается раз за разом, сообщение об одном IP приходит
  не чаще раза в 10 минут.

IP в уведомлении кликабельный: открывает `/pnauth ip`. Выключить уведомления себе: `/pnauth alerts`.
Регистрации, сделанные администратором, и IP из `ignore-ips` не сообщаются. В режиме Hub ники в отказе
и уведомления видят только аккаунты из локальной базы прокси.

## Защита паролей

Настройки в `security.yml`, раздел `password`. Проверки касаются паролей, которые выбирает игрок
(`/register`, `/changepassword`); администратор и бот могут выдать любой пароль нужной длины.

| Настройка | По умолчанию | Что делает |
| --- | --- | --- |
| `forbid-username` | `true` | в пароле нет ника, в том числе задом наперёд |
| `forbid-common` | `true` | нет частых паролей (qwerty123, password, minecraft) и вида aaaaaaaa, 12345678, abcabcabc |
| `forbidden-words` | `[]` | свои запрещённые слова, например название сервера |
| `leaks.check-on-register` | `true` | проверка по базе утечек Have I Been Pwned |
| `leaks.warn-on-login` | `true` | после входа предупредить игрока, что его пароль есть в утечках |
| `leaks.fallback-url` | `https://pwcheck.gwdg.de/range/` | Запасной адрес того же формата (сервис GWDG), если основной не ответил. Пустая строка выключает. |
| `leaks.min-count` | `1` | с какого числа появлений в утечках не пускать: 100000 — только самые популярные |
| `leaks.cache-size` | `10000` | сколько ответов о утечках помнить, чтобы не спрашивать сайт снова |
| `forbid-only-digits` | `false` | нельзя пароль только из цифр |
| `min-digits` | `0` | сколько цифр нужно минимум |
| `min-letters` | `0` | сколько букв нужно минимум |

При проверке утечек на сайт уходят только первые 5 символов SHA-1 хеша пароля, сам пароль и полный
хеш сервер не покидают. Если сайт не ответил за `leaks.timeout`, пароль пропускается,
чтобы регистрация не зависела от чужого сервиса. Для каждой причины отказа в игре есть своя карточка,
а в API — свой `AuthResult`: `PASSWORD_CONTAINS_USERNAME`, `PASSWORD_TOO_COMMON`, `PASSWORD_LEAKED`, `PASSWORD_ONLY_DIGITS`,
`PASSWORD_NEEDS_DIGITS`, `PASSWORD_NEEDS_LETTERS`.

## Нагрузка при проверке паролей

Тяжёлые хеши (PBKDF2, BCrypt, Argon2), в том числе перенесённые из других плагинов, считаются не больше `security.yml → hashing.max-parallel` штук сразу (0 — половина ядер), остальные ждут в очереди по порядку прихода и не занимают потоков, так что другая работа не тормозит. Искусственных задержек нет: проверка длится ровно столько, сколько считается хеш. У игрока идёт одна проверка за раз: повторный ввод не запускает новую. Пока она идёт, на экране «Проверяем пароль», после входа — подтверждение. Вход без пароля (сессия, лицензия) хеши не считает.

**Темп надписей.** `config.yml → interface.checking-time` (1s) — сколько самое меньшее держать «Проверяем пароль» или «Проверяем код 2FA»; `welcome-time` (2500ms) — сколько показывать приветствие до перехода на сервер. `error-time` (1s) — сколько стоит надпись об ошибке после окна входа. `0s` — без задержки или без надписи; эти же времена действуют и в окне входа. Больше 15 секунд не ставится. Сам вход не замедляется, задерживается только переход.

**Все времена настраиваются:**

| Где | Что | По умолчанию |
|---|---|---|
| `config.yml → interface` | `checking-time`, `welcome-time`, `error-time` | 1s, 2500ms, 1s |
| `config.yml → interface` | `fade-time` (угасание), `animation-time` (переливы приветствия) | 500ms, 5s |
| `config.yml → login.password-alerts` | `merge-within` | 30m |
| `messengers.yml → protection` | `remember-place`, `remember-button`, `known-place` | 30d, 1h, 180d |
| `network.yml → cluster` | `session-timeout` | 30s |

## Несколько прокси

Нужна одна общая база (MySQL или PostgreSQL), у каждого прокси свой `network.yml → cluster.node-id` и режим
`SHARED_DATABASE` или `REDIS`. Один прокси настраивать не нужно.

- Попытки входа, блокировки, баны по IP и задержки перезахода общие для всех.
- Боты настраиваются на каждом прокси одинаково, но сообщения принимает только один. Пропал — через
  `cluster.bot-lease` (15s) примет другой. `cluster.bot-node` закрепляет приём за одним прокси.
- Подтверждение входа, привязка, «выкинуть» и сообщения в игру доходят до прокси, где игрок.

Пока не общие: настройки и тексты (файлы на каждом прокси), резервные копии.
В режиме `HUB` боты работают в Hub (см. ниже).

## Боты в Hub

Hub при запуске создаёт рядом с `hub.yml` папку `pnauth/` с теми же файлами, что у плагина. Токены ботов —
в `pnauth/messengers.yml`, тексты — в `pnauth/texts/`. После изменения перезапустите Hub.
На прокси: `network.yml → cluster.mode: HUB`, `node-id` равен `client-id` в Hub, боты в `messengers.yml` выключены.
Если Hub на той же машине, адрес может быть `http://127.0.0.1:8780`, иначе только `https://`.

Привязка из игры (/link) работает через Hub: его боты появляются на прокси сами, в течение 10 секунд.

Пока не готово:
список прокси и их статус.

**Один аккаунт — один прокси** в режиме `HUB` проверяется через Hub: пока ник в игре, другой прокси не пускает
уже на подключении. Заморозка аккаунта действует на всех прокси. Сессия (вход без пароля по тому же IP) работает через
Hub и действует на всех прокси; `/logout`, смена пароля и заморозка её отменяют. Hub не отвечает — игроков не пускают.

**Настройки из Hub.** Прокси в режиме `HUB` получает из `pnauth/` Hub все настройки и тексты, кроме
`network.yml` и `database.yml`. Отличия для одного прокси — в `pnauth/proxies/<client-id>/<файл>`: только
изменённые ключи. Изменения доходят сами за `cluster.hub.check-every` (30s), как после `/pnauth reload`.
Свои файлы прокси перед первой заменой сохраняются в `before-hub/`. Hub недоступен или в его файле ошибка —
прокси работает на прежней копии. Токены ботов прокси не передаются.

Блокировки входа, баны по IP, задержки перезахода и блокировки капчи в режиме HUB хранятся в Hub и действуют
на всех прокси. Hub не ответил за 3 секунды — действуют только блокировки из памяти этого прокси.

Запросы с паролем или кодом ограничены: 30 в минуту на игрока и `hub.yml → server.requests-per-minute`
(3000) на прокси. В старом `hub.yml` стоит 300 — поднимите сами.

**Пароли в Hub.** Правила паролей, число попыток и сроки блокировок Hub берёт из `pnauth/security.yml`; блокировки
переживают его перезапуск и снимаются `/pnauth unlock`. Подбор кода 2FA ограничен так же. Предупреждения о
подборе пароля и входе с нового места присылают боты Hub, а `/pnauth security` общий для всех прокси.

`/pnauth info`, `ip`, `security`, `unlink`, `freeze`, предупреждения о мультиаккаунтах, выбор вида сообщений
и признаки клиента в режиме `HUB` тоже берутся из Hub.

**Копии базы** в режиме `HUB` делает Hub (настройки — `pnauth/database.yml`, файлы — в `pnauth/`).
`/pnauth backup`, `list` и `restore` с любого прокси работают с ними.

## База данных

Для одиночного прокси достаточно SQLite. Для сети используйте одну общую базу (`database.yml`):

```yaml
type: MYSQL
connection:
  host: 127.0.0.1
  port: 0            # 0 — стандартный порт
  database: minecraft_auth
  username: minecraft
  password: change-me
  ssl: true
  timezone: UTC
```

Не храните файлы настроек (в `database.yml`, `network.yml` и `messengers.yml` лежат пароли и токены), базы данных и `totp.key` в публичном репозитории. Они уже исключены через `.gitignore`.

### Резервные копии

pnAuth сам делает копию базы раз в сутки и хранит 7 последних в папке `backups/`. Настройки в `database.yml`:

```yaml
backup:
  enabled: true
  every: 1d
  keep: 7
  folder: backups
```

В копии (`pnauth-<дата>.json.gz`) лежат аккаунты с хешами паролей, секреты 2FA, резервные коды и привязки ботов.
Формат не зависит от базы: копию с SQLite можно вернуть в MySQL. `/pnauth backup restore <файл>` только добавляет
недостающее и ничего не перезаписывает: случайно удалённый аккаунт вернётся, а свежие пароли остальных останутся.
Для 2FA нужен тот же `totp.key`, что был при снятии копии. Копии содержат хеши паролей — не выкладывайте их.

Для MySQL, MariaDB и PostgreSQL TLS включён по умолчанию и проверяет сертификат сервера. Отключайте `connection.ssl` только для локальной доверенной базы; для PostgreSQL установите корректный корневой сертификат в настройках драйвера/системы.

## Боты Telegram, VK и Discord

Боты встроены в pnAuth, отдельные плагины и библиотеки не нужны. У каждого свой раздел в `messengers.yml`, после правки
выполните `/pnauth reload`:

| Раздел | Что вписать |
| --- | --- |
| `telegram` | `enabled: true` и `token` от @BotFather |
| `vk` | `enabled: true` и `token` — ключ сообщества с правами «сообщения» и «управление». В сообществе включите сообщения и «Возможности ботов»; Long Poll и события бот включит сам |
| `discord` | `enabled: true` и `token` бота с discord.com/developers. Пригласите бота на свой Discord-сервер: писать боту в личку могут только те, кто с ним на одном сервере |

Привязка одинакова во всех мессенджерах:

1. Игрок вводит `/link telegram` (`/link vk`, `/link discord`) и получает код и кнопку «Открыть».
   В Telegram код отправится сам, в VK и Discord его нужно отправить боту.
2. Бот присылает игроку в игру карточку «Привязать …?».
3. Игрок нажимает «Привязать» (`/link accept`). Подтверждение в игре защищает от чужих кодов.

После привязки вход в аккаунт подтверждается кнопками «Это я» и «Не я» в боте. В меню бота
видны статус и последний вход, а также кнопки: выключить подтверждение входа, кикнуть себя,
получить новый пароль и отвязать аккаунт. К одному чату можно привязать несколько игровых
аккаунтов (`max-accounts`), бот предложит выбрать нужный.

Мессенджеры можно привязать все сразу; вход подтверждается любым из них.
`/link` показывает все привязки с кнопками «Привязать» и «Отвязать», `/link remove vk` отвязывает VK.

Тексты бота лежат в `texts/telegram.yml`, `texts/vk.yml` или `texts/discord.yml`: в Telegram — HTML, в Discord — Markdown, в VK — обычный текст.
`{service}` подставляет название мессенджера, `{command}` — команду привязки.

На сети из нескольких прокси включайте каждого бота только на одном из них: мессенджеры не дают
двум копиям читать одного бота. Прежняя секция `external-verification` (общий чат админов) удалена;
её можно стереть из `config.yml`.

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

После завершения асинхронной загрузки профиля Paper автоматически запускает общий auth UI. Native dialog передаётся через единый PacketEvents-транспорт, одинаковый для Paper/Folia, BungeeCord и Velocity; отдельные ванильные команды `dialog show/clear` не используются. На неподдерживаемом клиенте игрок получает оформленную командную подсказку из `texts/login.yml`. Служебная команда `pnauthmenu` используется только кликами в чате; на Velocity и Paper она скрыта из Tab.

```yaml
# paper.yml — создаётся только на Paper/Folia
waiting-point:        # где ждать входа
  enabled: false
  world: world
  x: 0.5
  y: 100.0
  z: 0.5
  yaw: 0.0
  pitch: 0.0
after-login:
  destination: ORIGINAL   # ORIGINAL, SPAWN, CUSTOM или NONE
  delay: 500ms
  world: world
  x: 0.5
  y: 100.0
  z: 0.5
block:                # что нельзя до входа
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

Встроенный PicoLimbo включён по умолчанию (`limbo.enabled: true`, `server-name: auth`) — ставить `velocity.toml`/`config.yml` BungeeCord руками для входа не нужно, сервер уже есть в `servers.auth` из коробки. Остаётся указать свой настоящий `servers.backend` — куда игрок попадает после входа, его pnAuth угадать не может. Выключить можно `limbo.enabled: false`, тогда `server-name` нужно завести на прокси самим. Поле `type` у маршрутов не требуется. Имена в `servers.backend` должны отличаться от `limbo.server-name`. Бинарный файл загружается только из заданного URL и проверяется SHA-256.

### Мир и forwarding

```yaml
# limbo.yml
port: 0            # 0 — свободный порт
world:
  dimension: overworld      # overworld, nether, end
  schematic: schematics/auth.schem   # Sponge .schem v2/v3; пусто — пустой мир с полётом
  spawn: {x: 0.5, y: 64.0, z: 0.5, yaw: 0.0, pitch: 0.0}
  game-mode: adventure
  allow-flight: false
  reduced-debug-info: true
  view-distance: 2
  time: day                 # day, noon, night, midnight или 0–24000
  lock-time: true
forwarding:
  mode: AUTO                # AUTO, NONE, LEGACY, BUNGEE_GUARD, MODERN
  secret: ''
  tokens: []
custom-toml: false          # true — pico_limbo.toml ведёте сами
```

`AUTO` читает `velocity.toml` (и секрет Velocity) или `ip_forward` в `config.yml` BungeeCord.
Значения мира записываются в `limbo/pico_limbo.toml`; прежний файл один раз копируется в `pico_limbo.toml.bak`,
комментарии в нём не сохраняются. Все изменения требуют перезапуска прокси.

### Тип сервера

| `provider` | Память | Мир | Java |
| --- | --- | --- | --- |
| `pico` | от 5 МБ | схематики `.schem` | не нужна |
| `nanolimbo` | около 100 МБ | пустой | скачивается сама |
| `paper` | от 1 ГБ | плоский | скачивается сама |

Для `paper`: `version` (1.8.8, 1.12.2, 1.16.5, latest), `accept-eula: true`, `weather`.
Для `nanolimbo` и `paper`: `java` (automatic, current или путь), `memory-mb`, `jvm-flags`.
Они запускаются в фоне (первый запуск скачивает файлы), перезапускаются при падении, вывод — в `limbo/<тип>/console.log`.
`/pnauth limbo` показывает тип, адрес и состояние, `/pnauth limbo restart` перезапускает.

### Вход без пароля

`login-methods.yml`, раздел `session`: `enabled: true` и `lifetime`. Тот же ник с того же IP в пределах срока входит без пароля; `/logout` это отменяет.

Раздел `client` дополнительно сверяет клиент: версию, название, язык, дальность прорисовки, главную руку, части скина и адрес подключения. Каждый признак выключается отдельно, `allowed-differences` разрешает несколько несовпадений. Проверка идёт через секунду после входа. Первый вход после включения — по паролю.
Это отсекает случайный вход соседа по сети, но не защищает от того, кто нарочно повторит настройки. Надёжный вход без пароля — `/premium`.

### Капча

Включается в `login-methods.yml`, раздел `captcha`: `enabled: true`.

- `modes: [map, chat]` — вид капчи, берётся случайный. `map` — картинка на карте в руке, `chat` — рисунок в чате.
- Ответ печатается прямо в чат (или `/captcha ОТВЕТ`); во время капчи сообщение никому не уходит. Кнопок с вариантами нет: по ним ответ угадывался без чтения.
- `map` — задания (`tasks`: `code`, `math`), длина кода, `alphabet`, `effects`, `random-effects`.
- `chat.tasks`, `chat.styles` — задания и шрифты капчи в чате (`lines`, `dots`, `blocks`).

`/captcha` без ответа даёт другое задание. После ошибки задание меняется. Все ограничения собраны в `protection`: `max-failures` — число ошибок за `window`, `block-times` — сроки блокировок. Время на задание — `answer-time`.
Защита от перебора (`protection`): после 6 ошибок за 10 минут IP блокируется на 1 минуту, дальше на 5, 30 минут и 2 часа. Смена задания и выход без ответа бесплатны 3 раза, потом считаются ошибкой. `/auth unlock <ник или IP>` снимает блокировку, `/auth unlock` без аргумента показывает заблокированных. Блокировки живут до перезапуска или `/auth reload`.

Карте нужен клиент 1.9+ и режим игры лимбо не `spectator` (в нём предмет в руке не виден).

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

## Действия в текстах

Любое сообщение в секции `texts:` можно дополнить действиями: строки с меткой выполняются, остальные — это текст.

```yaml
texts:
  auth:
    success:
      - '<green>Вы вошли'
      - '[sound] minecraft:entity.player.levelup'
```

Метки: `[sound] ключ [громкость] [тон]`, `[title] заголовок | подзаголовок`, `[actionbar]`, `[command]`.
Действия выполняются на: итог команд и окна входа (`result.*`, `auth.*`), приветствие (`welcome.*`, `prompt.*`),
капчу, напоминания, предупреждение об утёкшем пароле и привязку мессенджера.
На Velocity звук слышат клиенты 1.19.3+, на BungeeCord звука нет.

### Гаст

`[ghast] idle|success|error|urgent` в тексте рисует гаста рядом с карточкой, без строки его нет.
Рисунок, цвета и общее выключение (`enabled: false`) — в `config.yml`, раздел `interface.ghast`.

## Пароль прямо в чат

`login.password-in-chat: true` в `config.yml`: пароль (и код 2FA) можно написать в чат без команды. При регистрации плагин просит повторить.
Сообщение перехватывается и не доходит ни до сервера, ни до игроков. `{how}` в приветствии подставляет подходящую подсказку.
