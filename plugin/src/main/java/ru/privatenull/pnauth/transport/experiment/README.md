# Эксперимент: блокировка движения на голом Velocity + Netty (без PacketEvents)

Этот пакет (`ru.privatenull.pnauth.transport.experiment`) создан как наглядный пример того,
как выглядит **физическая отмена движения по `X`/`Z` со стороны Velocity напрямую через Netty `ChannelDuplexHandler`**.

## Файлы
- `VelocityNettyMovementExperiment.java` — минимальный Netty-перехватчик.

## Как это работает под капотом Velocity
1. Публичный API Velocity (`com.velocitypowered.api.*`) не даёт доступа к координатам или `PlayerMoveEvent`, потому что прокси не симулирует мир.
2. Зато внутри каждого `ConnectedPlayer` есть внутренний `MinecraftConnection#getChannel()` с Netty-конвейером (`ChannelPipeline`).
3. Когда мы вставляем свой `ChannelDuplexHandler` перед стандартным обработчиком `"handler"` (`Connections.HANDLER`):
   - **Исходящие пакеты (`Server -> Client`)** проходят через `write(...)`: прокси считывает пакет спавна/телепорта (`PLAYER_POSITION_AND_LOOK`) и запоминает якорь `(anchorX, anchorZ)`.
   - **Входящие пакеты (`Client -> Server`)** проходят через `channelRead(...)` уже после декомпрессии и расшифровки в виде обычного `ByteBuf`: `[VarInt packetId][double x][double y][double z]...`.
   - Если изменился только `Y` (прыжок/падение) или угол взгляда — прокси пропускает пакет без изменений.
   - Если игрок сдвинулся по `X`/`Z`, прокси перезаписывает `double x` и `double z` прямо в `ByteBuf` перед отправкой на бэкенд и отправляет клиенту пакет отката `PLAYER_POSITION_AND_LOOK` с относительными `Y`, `yaw`, `pitch` (а `TELEPORT_CONFIRM` с нашим синтетическим `teleportId` поглощает).

## Почему в продакшене оставлен `PacketEventsMovementBlocker`
Как видно в `ProtocolPacketIds.forProtocol(...)` внутри эксперимента:
- В чистом Netty ID и бинарная структура одних и тех же пакетов меняются почти в каждом минорном патче Minecraft (`1.20.4`, `1.20.5–1.21.1`, `1.21.2–1.21.4+`).
- Приходится вручную использовать рефлексию на внутренние классы Velocity (`ConnectedPlayer#getConnection()`), которые не гарантированы публичным API.
- `PacketEventsMovementBlocker` (в соседней папке `transport/packetevents/`) делает то же самое физически на уровне Netty, но версии протокола, смещения и обёртки пакетов для `1.8–1.21+` за него уже поддерживает `PacketEvents`.
