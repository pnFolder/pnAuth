package ru.privatenull.pnauth.service

import org.pnfolder.pnlibrary.api.events.bus.EventScope
import org.pnfolder.pnlibrary.api.services.ServiceManager
import ru.privatenull.pnauth.api.AdmissionDecision
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.api.AuthResult
import ru.privatenull.pnauth.api.AuthStatus
import ru.privatenull.pnauth.api.AuthUser
import ru.privatenull.pnauth.api.DialogPreference
import ru.privatenull.pnauth.api.TotpSetup
import ru.privatenull.pnauth.config.settings.AuthSettings
import ru.privatenull.pnauth.config.settings.FeatureSettings
import ru.privatenull.pnauth.display.PlayerDisplay
import ru.privatenull.pnauth.extension.AuthExtensionRegistry
import ru.privatenull.pnauth.extension.DefaultAuthExtensionRegistry
import ru.privatenull.pnauth.platform.AuthEnvironment
import ru.privatenull.pnauth.security.authority.CentralAccountAuthority
import ru.privatenull.pnauth.security.authority.CredentialAuthority
import ru.privatenull.pnauth.security.authority.SecondFactorAuthority
import ru.privatenull.pnauth.security.totp.TotpService
import ru.privatenull.pnauth.service.account.AccountService
import ru.privatenull.pnauth.service.admission.AdmissionService
import ru.privatenull.pnauth.service.core.AuthState
import ru.privatenull.pnauth.service.core.Authenticator
import ru.privatenull.pnauth.service.core.OperationGuard
import ru.privatenull.pnauth.service.core.randomKey
import ru.privatenull.pnauth.service.preference.DialogPreferenceService
import ru.privatenull.pnauth.service.secondfactor.SecondFactorService
import ru.privatenull.pnauth.service.session.SessionService
import ru.privatenull.pnauth.service.verification.VerificationTickets
import ru.privatenull.pnauth.storage.AuthRepository
import java.time.Clock
import java.util.Optional
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executor
import java.util.function.Supplier

/**
 * Реализация [AuthApi]: собирает части сервиса и передаёт им вызовы.
 *
 * Части: [SessionService] (подключение и вход), [AccountService] (аккаунты и команды администратора),
 * [SecondFactorService] (TOTP), [AdmissionService] (допуск на сервер), [DialogPreferenceService] (диалоги).
 */
class AuthService internal constructor(
    repository: AuthRepository,
    settings: AuthSettings,
    totp: TotpService,
    features: FeatureSettings,
    clock: Clock,
    events: EventScope,
    extensions: AuthExtensionRegistry,
    background: Executor? = null,
) : AuthApi {
    private val state = AuthState(repository, settings, totp, features, clock, events, extensions, background)
    private val authenticator = Authenticator(state)
    private val guard = OperationGuard(state, authenticator)
    private val sessions = SessionService(state, guard, authenticator)
    private val accounts = AccountService(state, guard, authenticator)
    private val secondFactor = SecondFactorService(state, guard, authenticator)
    private val admission = AdmissionService(state)
    private val preferences = DialogPreferenceService(state)

    init {
        VerificationTickets(state)
    }

    @JvmOverloads
    constructor(
        repository: AuthRepository,
        settings: AuthSettings,
        totp: TotpService = TotpService(repository, randomKey()),
        features: FeatureSettings = FeatureSettings.defaults(),
        events: EventScope,
        extensions: AuthExtensionRegistry = DefaultAuthExtensionRegistry(),
        background: Executor? = null,
    ) : this(repository, settings, totp, features, Clock.systemUTC(), events, extensions, background)

    constructor(
        repository: AuthRepository,
        settings: AuthSettings,
        clock: Clock,
        events: EventScope,
    ) : this(repository, settings, TotpService(repository, randomKey()), FeatureSettings.defaults(), clock, events)

    internal constructor(
        repository: AuthRepository,
        settings: AuthSettings,
        totp: TotpService,
        features: FeatureSettings,
        clock: Clock,
        events: EventScope,
    ) : this(repository, settings, totp, features, clock, events, DefaultAuthExtensionRegistry())

    // Подключение и вход

    override fun onJoin(uniqueId: UUID, username: String): CompletableFuture<AuthStatus> = sessions.onJoin(uniqueId, username, null)

    override fun onJoin(uniqueId: UUID, username: String, ip: String?): CompletableFuture<AuthStatus> = sessions.onJoin(uniqueId, username, ip)

    override fun onQuit(uniqueId: UUID) = sessions.onQuit(uniqueId)

    override fun login(uniqueId: UUID, password: String): CompletableFuture<AuthResult> = sessions.login(uniqueId, password)

    override fun logout(uniqueId: UUID): CompletableFuture<AuthResult> = sessions.logout(uniqueId)

    override fun status(uniqueId: UUID): AuthStatus = sessions.status(uniqueId)

    override fun user(uniqueId: UUID): Optional<AuthUser> = sessions.user(uniqueId)

    override fun isAuthenticated(uniqueId: UUID): Boolean = sessions.isAuthenticated(uniqueId)

    // Аккаунты

    override fun register(uniqueId: UUID, username: String, password: String, confirmation: String): CompletableFuture<AuthResult> =
        accounts.register(uniqueId, username, password, confirmation)

    override fun changePassword(uniqueId: UUID, oldPassword: String, newPassword: String): CompletableFuture<AuthResult> =
        accounts.changePassword(uniqueId, oldPassword, newPassword)

    override fun unregister(uniqueId: UUID, password: String): CompletableFuture<AuthResult> = accounts.unregister(uniqueId, password)

    override fun isPremium(username: String): CompletableFuture<Boolean> = accounts.isPremium(username)

    override fun togglePremium(uniqueId: UUID): CompletableFuture<AuthResult> = accounts.togglePremium(uniqueId)

    // Команды администратора

    override fun unregister(username: String): CompletableFuture<AuthResult> = accounts.unregister(username)

    override fun adminChangePassword(username: String, newPassword: String): CompletableFuture<AuthResult> = accounts.adminChangePassword(username, newPassword)

    override fun forceRegister(username: String, password: String): CompletableFuture<AuthResult> = accounts.forceRegister(username, password)

    override fun forceLogin(username: String): CompletableFuture<AuthResult> = accounts.forceLogin(username)

    override fun togglePremium(username: String): CompletableFuture<AuthResult> = accounts.togglePremium(username)

    // TOTP

    override fun beginTotpSetup(uniqueId: UUID, password: String, issuer: String): CompletableFuture<TotpSetup> =
        secondFactor.beginTotpSetup(uniqueId, password, issuer)

    override fun confirmTotpSetup(uniqueId: UUID, code: String): CompletableFuture<AuthResult> = secondFactor.confirmTotpSetup(uniqueId, code)

    override fun verifyTotp(uniqueId: UUID, code: String): CompletableFuture<AuthResult> = secondFactor.verifyTotp(uniqueId, code)

    override fun disableTotp(uniqueId: UUID, password: String, code: String): CompletableFuture<AuthResult> = secondFactor.disableTotp(uniqueId, password, code)

    // Допуск и диалоги

    override fun checkAdmission(username: String, ip: String, onlineAccountsFromIp: Int): CompletableFuture<AdmissionDecision> =
        admission.checkAdmission(username, ip, onlineAccountsFromIp)

    override fun dialogPreference(uniqueId: UUID): DialogPreference = preferences.dialogPreference(uniqueId)

    override fun setDialogPreference(uniqueId: UUID, preference: DialogPreference): CompletableFuture<AuthResult> =
        preferences.setDialogPreference(uniqueId, preference)

    override fun shouldUseDialog(uniqueId: UUID, clientProtocol: Int, platformSupportsDialogs: Boolean): Boolean =
        preferences.shouldUseDialog(uniqueId, clientProtocol, platformSupportsDialogs)

    override fun shouldUseCommandFallback(uniqueId: UUID, clientProtocol: Int, platformSupportsDialogs: Boolean): Boolean =
        preferences.shouldUseCommandFallback(uniqueId, clientProtocol, platformSupportsDialogs)

    // Окружение

    override fun events(): EventScope = state.events

    override fun extensions(): AuthExtensionRegistry = state.extensions

    override fun display(): PlayerDisplay = state.display

    override fun platform(): AuthEnvironment? = state.platform

    override fun services(): ServiceManager = state.services

    /** Ставит вывод для игроков от адаптера сервера. */
    fun installDisplay(display: PlayerDisplay) {
        state.display = display
    }

    /** Ставит окружение активного адаптера сервера. */
    fun installPlatform(platform: AuthEnvironment) {
        state.platform = platform
    }

    /** Пароли проверяет внешний источник (Hub), а не своя база. */
    fun installCredentialAuthority(authority: CredentialAuthority) {
        state.credentialAuthority = authority
    }

    /** TOTP проверяет внешний источник. */
    fun installSecondFactorAuthority(authority: SecondFactorAuthority) {
        state.secondFactorAuthority = authority
    }

    /** Аккаунтами и допуском управляет внешний источник. */
    fun installCentralAccountAuthority(authority: CentralAccountAuthority) {
        state.centralAccountAuthority = authority
    }

    // Кластер и обслуживание

    /** Сбрасывает локальную сессию по событию другого узла. */
    fun invalidateClusterSession(uniqueId: UUID) = state.invalidateClusterSession(uniqueId)

    /** Отзывает вход по событию другого узла; игрок остаётся на сервере. */
    fun revokeClusterSession(uniqueId: UUID) = state.revokeClusterSession(uniqueId)

    /** Чистит просроченные блокировки, баны и незавершённые настройки TOTP. */
    fun maintenance() = state.maintenance()

    internal fun migrationWork(work: Supplier<Int>): CompletableFuture<Int> = state.workers.submit(work)

    /** Счётчики для диагностики библиотеки; данных аккаунтов и паролей здесь нет. */
    fun diagnosticSnapshot(): Map<String, Any> = linkedMapOf(
        "closed" to state.closed.get(),
        "sessions" to state.sessions.size,
        "joining" to state.joining.size,
        "sessionsByStatus" to state.sessions.values.groupingBy { it.status.name }.eachCount(),
        "pendingVerifications" to state.verificationContinuations.size,
        "pendingTotpSetups" to state.pendingTotpSetups.size,
    )

    override fun close() = state.close()
}
