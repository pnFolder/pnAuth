# BaronessAuth: что такое `agent.jar_` на самом деле (2026-12-08)

Разобрано через JADX (у этого jar — **не обфусцированные** реальные имена пакетов/классов, в отличие от
`core.jar_`; декомпилируется почти полностью без `--extraclasspath`, кроме WorldEdit-специфичных мест).
Файл лежит в `core.jar_/embedded-server/paper-{1.8.8,1.12.2,1.16.5,latest}/agent.jar_` — отдельный jar под
каждую версию Paper.

## Главный вывод: это НЕ Java Instrumentation agent, никакого байткод-патчинга нет
Несмотря на название `agent.jar_` и то, что пользователю это представили как "базовый спигот агент,
который на сервер устанавливается как плагин" — это буквально **обычный Bukkit/Paper-плагин**:
- `AgentPlugin` (`io.github.blackbaroness.baronessauth.paper.agent.v188.AgentPlugin`, аналоги для других
  версий) — `extends org.bukkit.plugin.java.JavaPlugin`, обычный `onEnable()`. Значит у jar'а есть свой
  `plugin.yml`, и запускающий код (`i0`/`iD`-лаунчеры из `core.jar_`) просто кладёт `agent.jar_` в папку
  `plugins/` поднятого Paper-сервера перед стартом — такой же механизм, как если бы админ руками скопировал
  плагин. **Никакого `-javaagent`, `Instrumentation`, `ClassFileTransformer`, патчинга байткода Paper —
  нет вообще.** Название "agent" — это просто маркетинговый/внутренний термин автора, не Java Agent API.
- `getDefaultWorldGenerator(...)` возвращает кастомный `ChunkGenerator`, который генерирует **полностью
  пустой чанк** (`generate(...)` возвращает `new byte[0]`) — вот как получается "пустой мир" под лобби,
  без обычной генерации ландшафта. Это штатный Bukkit API (`JavaPlugin.getDefaultWorldGenerator`), не
  какой-то хак.

## `BaseSpigotAgent` — общая логика для всех версий Paper
Абстрактный класс, общий для v1.8.8/v1.12.2/v1.16.5/latest (версионные классы `AgentMain` переопределяют
только версионно-специфичные вызовы API):
- `onEnable()`: грузит `AgentConfiguration` из `config.properties` в папке плагина (простой java
  `Properties`-файл: `owner-process-pid`, `time`, `weather`, `default-lobby-server` — то, что сам внешний
  процесс BaronessAuth-лаунчер сгенерировал и положил туда перед запуском Paper, это и есть "общение" между
  основным плагином и этим добавочным Bukkit-плагином — **через файл конфига на диске**, не через сеть/
  plugin-messaging/RPC);
- подписывается на смерть родительского процесса через `ProcessHandle.of(ownerProcessPid).onExit()` — если
  процесс BungeeCord/лаунчер умер, сервер сам вызывает `server.shutdown()` (защита от осиротевшего Paper,
  аналог PID-файлов у `DV`/`Na`, но на уровне самого Paper, а не только лаунчера);
- на `WorldLoadEvent` (ровно один раз — с проверкой "second world loaded" на случай ошибки): ставит точку
  спавна `(0.5, 100.5, 0.5)`, выключает автосейв, настраивает `doDaylightCycle`/`doWeatherCycle`, **вставляет
  готовую схематику** через `pasteSchematic(...)` (версия-специфична, см. ниже);
  `plugin.getLogger().info("BaronessAuth-agent confirms that the server is ready to work")` — отдельная
  строка готовности именно от Bukkit-стороны (не просто "сервер поднялся", а "агент тоже настроил мир"),
  что лаунчер, видимо, тоже матчит по stdout как дополнительный сигнал.
- на `PlayerJoinEvent`: скрывает игрока от всех остальных и наоборот (`hidePlayer`/`showPlayer`,
  версия-специфичный метод — на 1.16.5+ другой API), телепортирует на спавн, если это "дефолтный лобби-
  сервер" — даёт в руки книгу-инструкцию (`createDefaultLobbyBook`, версия-специфична);
- жёстко отменяет весь "игровой" функционал: `PlayerDeathEvent` (отмена смерти + реген хп + телепорт на
  спавн), `EntityDamageEvent` (отмена для игроков, снос для немобов), `EntitySpawnEvent` (снос всего кроме
  игроков), `BlockBreakEvent`/`BlockPlaceEvent`/`PlayerDropItemEvent`/`AsyncTabCompleteEvent`/
  `PlayerCommandPreprocessEvent` — всё отменяется, чтобы лобби-мир был "витриной", а не игровым сервером
  (игрок не может ничего сломать/построить/покомандовать/подобрать/выронить/автодополнить команду);
  `PlayerInteractEvent` отменяется, но явно разрешается для книги (`Event.Result.ALLOW`), если это
  дефолтный лобби. Join/quit/death-сообщения из чата убираются (`setJoinMessage(null)` и т.п.).

## Вставка схематики (`pasteSchematic`) — версия-специфична, через WorldEdit/FAWE
На примере v1.8.8 (`AgentMain.pasteSchematic`): использует **WorldEdit API** (`com.sk89q.worldedit.*`,
бандлится как зависимость агента, видно по импортам) — читает файл через `ClipboardFormat.findByFile(...)
.getReader(...).read(...)`, и вставляет через `WorldEdit.getInstance().getEditSessionFactory()...` +
`ClipboardHolder(...).createPaste(...)`. Не свой формат и не свой парсер `.schem`/`.schematic` — это
обычное программное использование готовой библиотеки (та самая FAWE/WorldEdit, которую видно
забандленной в `embedded-server/paper-*/plugins/FastAsyncWorldEdit/`), просто вызывается из кода, а не
через команду `//paste`. Путь к файлу схематики ищется через `AgentHelper.findSchematicFile(dataFolder)`
(общий хелпер в `io.github.blackbaroness.baronessauth.paper.shared`, не прочитан построчно — вероятно,
просто берёт первый файл с подходящим расширением в папке данных).

## Итог для переноса в pnAuth
Сама идея (отдельный маленький Bukkit-плагин, который настраивает пустой мир, вставляет схематику через
WorldEdit API, и жёстко блокирует игровой функционал на лобби-сервере) полезна и стоит повторить — но
**не Java Instrumentation agent**, поэтому и реализация в pnAuth должна быть ровно тем же: обычным
маленьким Bukkit/Paper JavaPlugin-модулем (свой код, свои тексты, свой `plugin.yml`), который:
- кладётся лаунчером embedded Paper-сервера в `plugins/` перед первым запуском (как и у BaronessAuth);
- получает конфигурацию не через отдельный `config.properties`-файл (у нас "всё конфигурируемое — в
  коде", см. правило пользователя), а можно через тот же механизм, что уже используется для передачи
  настроек в embedded-процесс (например, системные свойства JVM при запуске процесса, либо один общий
  сериализованный конфиг-файл, который генерируется кодом, а не редактируется руками);
- использует WorldEdit/FAWE API для вставки схематики (та же библиотека, тот же API — ничего
  переизобретать не нужно, это стандартный путь для программной вставки `.schem` в Spigot-экосистеме);
- не копирует ни строки кода, ни тексты, ни `config.properties`-формат BaronessAuth — только идею.

**agent.jar_ сам по себе (скомпилированный) не копируется и не переиспользуется** — выше описан только
принцип, реализация в pnAuth будет с нуля.

## Что у нас вместо `BaseSpigotAgent` (обновление 18)
| У BaronessAuth | У pnAuth |
|---|---|
| `BaseSpigotAgent` + `AgentMain` под каждую версию (1.8.8, 1.12.2, 1.16.5, latest), четыре `agent.jar_` | один модуль `paper-agent`, один jar `pnAuthLobbyAgent` на все версии: собран под Java 8 и API 1.8.8, различия решаются по версии сервера (`ServerVersion`) и reflection (`Visibility`) |
| `config.properties`, который кладёт лаунчер | `plugins/pnAuthLobbyAgent/config.yml`: его при каждом запуске пишет `PaperLimboProvider` из `config.yml → limbo` (время, погода, спавн, схематика, книга, номер процесса pnAuth); агент читает его через `LobbyAgentConfig` |
| `ProcessHandle.of(pid).onExit()` | `OwnerWatch`: раз в 5 с спрашивает систему (`tasklist` / `kill -0`), потому что на Paper 1.8.8 и 1.12.2 работает Java 8 без `ProcessHandle` |
| FAWE внутри лаунчера | WorldEdit докачивает `WorldEditInstaller` с Modrinth (SHA-512), только на 1.13+ и только если задана схематика; вставка — `SchematicPasteImpl`, отдельный набор исходников под WorldEdit 7 |
| книга-инструкция в лобби | `limbo.world.book`: одна строка — одна страница |
| скрытие игроков, отмена урона, смерти, блоков, команд, чата, дропа | `LobbyListener`, то же поведение |

Отличия и исправления относительно первой версии нашего агента: агент на Java 17 и API 1.20 не работал на старых
версиях Paper вообще; `depend: [WorldEdit]` в `plugin.yml` отключал плагин без WorldEdit (теперь `softdepend`);
урон от падения возвращал игрока на спавн каждый раз (теперь возвращает только упавшего в бездну); смерть не
отменялась (в Bukkit её отменить нельзя, теперь игрок сразу воскресает на спавне без сообщения и без дропа).
Схематика на 1.8.8 и 1.12.2 не поддерживается: там нет WorldEdit 7 и формата Sponge.
