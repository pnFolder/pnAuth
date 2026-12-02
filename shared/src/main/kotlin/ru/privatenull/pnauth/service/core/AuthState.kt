package ru.privatenull.pnauth.service.core

import org.pnfolder.pnlibrary.api.events.bus.EventScope
import org.pnfolder.pnlibrary.api.services.ServiceManager
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.config.settings.AuthSettings
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.display.DisplayHandle
import ru.privatenull.pnauth.display.NoopPlayerDisplay
import ru.privatenull.pnauth.display.PlayerDisplay
import ru.privatenull.pnauth.extension.AuthExtensionRegistry
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.security.IpBanStore
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority
import ru.privatenull.pnauth.security.authority.CredentialAuthority
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority
import ru.privatenull.pnauth.security.totp.TotpService
import ru.privatenull.pnauth.storage.AuthRepository
import java.time.Clock
import java.util.Objects
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentMap
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.function.Supplier

/**
 * Общее состояние сервиса авторизации: сессии, счётчики попыток, подключённые внешние источники.
 *
 * Здесь нет бизнес-логики операций: её держат классы из соседних пакетов
 * (`session`, `account`, `secondfactor`, `admission`, `preference`), которые получают это состояние.
 */
internal class AuthState(
    val repository: AuthRepository,
    val settings: AuthSettings,
    val totp: TotpService,
    val features: FeatureSettings,
    val clock: Clock,
    events: EventScope,
    extensions: AuthExtensionRegistry,
    background: Executor? = null,
) : AutoCloseable {
    val events: EventScope = Objects.requireNonNull(events, "events")
    val extensions: AuthExtensionRegistry = Objects.requireNonNull(extensions, "extensions")
    val workers = AuthWorkers(background = background)
    val closed = AtomicBoolean()

    val generations = AtomicLong()
    val joining: ConcurrentMap<UUID, Long> = ConcurrentHashMap()
    val sessions: ConcurrentMap<UUID, Session> = ConcurrentHashMap()
    val failedAttempts = AuthAttempts(settings.maxLoginAttempts, settings.lockoutDuration, clock)
    val failedTotpAttempts = AuthAttempts(features.totpMaxAttempts, features.totpLockoutDuration, clock)
    val pendingTotpSetups: ConcurrentMap<UUID, PendingTotpSetup> = ConcurrentHashMap()
    val verificationContinuations: ConcurrentMap<String, Runnable> = ConcurrentHashMap()
    val verificationDisplays: ConcurrentMap<String, List<DisplayHandle>> = ConcurrentHashMap()
    val bans = IpBanStore(clock)

    @Volatile
    var display: PlayerDisplay = NoopPlayerDisplay()
        set(value) {
            field = Objects.requireNonNull(value, "display")
        }

    @Volatile
    var platform: AuthEnvironment? = null

    @Volatile
    var credentialAuthority: CredentialAuthority? = null

    @Volatile
    var secondFactorAuthority: SecondFactorAuthority? = null

    @Volatile
    var centralAccountAuthority: CentralAccountAuthority? = null

    private val sessionLocks = Array(LOCK_STRIPES) { Any() }
    private val closeables = mutableListOf<AutoCloseable>()

    val services: ServiceManager
        get() = requireNotNull(platform) { "pnAuth module is not installed" }.module.services

    /** Выполняет [action] под замком сессии игрока; замки разделены на полосы по UUID. */
    fun <T> withSession(uniqueId: UUID, action: () -> T): T = synchronized(sessionLocks[uniqueId.hashCode() and (LOCK_STRIPES - 1)], action)

    /** Заменяет сессию, только если она не изменилась с момента чтения. Иначе операция отменяется. */
    fun replaceSession(uniqueId: UUID, expected: Session, replacement: Session) = withSession(uniqueId) {
        if (closed.get() || !sessions.replace(uniqueId, expected, replacement)) {
            throw CancellationException("Authentication session has changed")
        }
    }

    fun <T> async(supplier: Supplier<T>): CompletableFuture<T> = workers.submit(supplier)

    /** Убирает всё, что связано с игроком, кроме самой записи в базе. */
    fun forget(uniqueId: UUID) {
        joining.remove(uniqueId)
        sessions.remove(uniqueId)
        failedAttempts.remove(uniqueId)
        failedTotpAttempts.remove(uniqueId)
        pendingTotpSetups.remove(uniqueId)
    }

    /** Сбрасывает только локальное состояние после события другого узла, не создавая обратное событие кластера. */
    fun invalidateClusterSession(uniqueId: UUID): Unit = withSession(uniqueId) { forget(uniqueId) }

    /** Отзывает авторизацию, но оставляет игрока подключённым, чтобы он мог войти заново. */
    fun revokeClusterSession(uniqueId: UUID): Unit = withSession(uniqueId) {
        joining.remove(uniqueId)
        sessions.computeIfPresent(uniqueId) { _, session ->
            Session(
                generations.incrementAndGet(),
                session.record,
                if (session.record == null) AuthStatus.UNREGISTERED else AuthStatus.UNAUTHENTICATED,
                session.ip,
            )
        }
        failedAttempts.remove(uniqueId)
        failedTotpAttempts.remove(uniqueId)
        pendingTotpSetups.remove(uniqueId)
    }

    /** Ресурс закроется вместе с состоянием, раньше рабочих потоков и хранилища. */
    fun closeWith(closeable: AutoCloseable) {
        synchronized(closeables) { closeables += closeable }
    }

    fun maintenance() {
        failedAttempts.prune()
        failedTotpAttempts.prune()
        bans.prune()
        pendingTotpSetups.entries.removeIf { it.value.expiresAt <= clock.millis() }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        val failures = FailureCollector()
        synchronized(closeables) { closeables.toList() }.forEach { failures.run { it.close() } }
        failures.run {
            platform?.let { env ->
                env.audiences.players().forEach { player -> failures.run { env.dialogs.closeAll(player.uniqueId) } }
            }
        }
        sessions.clear()
        joining.clear()
        failedAttempts.clear()
        failedTotpAttempts.clear()
        pendingTotpSetups.clear()
        verificationContinuations.clear()
        verificationDisplays.values.forEach { handles -> handles.forEach { handle -> failures.run { handle.close() } } }
        verificationDisplays.clear()
        bans.clear()
        failures.run { workers.close { repository.close() } }
        failures.rethrow()
    }

    /** Собирает ошибки закрытия: первая выбрасывается, остальные прикрепляются к ней. */
    private class FailureCollector {
        private var first: Throwable? = null

        fun run(action: () -> Unit) {
            try {
                action()
            } catch (failure: Throwable) {
                val current = first
                if (current == null) {
                    first = failure
                } else if (current !== failure) {
                    current.addSuppressed(failure)
                }
            }
        }

        fun rethrow() {
            first?.let { throw it }
        }
    }

    private companion object {
        const val LOCK_STRIPES = 256
    }
}
