package app.workshopmanager.steam

import app.workshopmanager.content.SteamDownloadHttp

import app.workshopmanager.i18n.t
import app.workshopmanager.platform.AppPlatform
import app.workshopmanager.platform.StoredSteamAccounts
import app.workshopmanager.update.UpdateTarget
import `in`.dragonbra.javasteam.enums.EResult
import `in`.dragonbra.javasteam.networking.steam3.ProtocolTypes
import `in`.dragonbra.javasteam.rpc.service.Player
import `in`.dragonbra.javasteam.rpc.service.PublishedFile
import `in`.dragonbra.javasteam.steam.authentication.AuthenticationException
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import `in`.dragonbra.javasteam.steam.handlers.steamapps.callback.LicenseListCallback
import `in`.dragonbra.javasteam.steam.handlers.steamunifiedmessages.SteamUnifiedMessages
import `in`.dragonbra.javasteam.steam.handlers.steamuser.LogOnDetails
import `in`.dragonbra.javasteam.steam.handlers.steamuser.SteamUser
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.AccountInfoCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOffCallback
import `in`.dragonbra.javasteam.steam.handlers.steamuser.callback.LoggedOnCallback
import `in`.dragonbra.javasteam.steam.steamclient.SteamClient
import `in`.dragonbra.javasteam.steam.steamclient.callbackmgr.CallbackManager
import `in`.dragonbra.javasteam.steam.steamclient.callbacks.ConnectedCallback
import `in`.dragonbra.javasteam.steam.steamclient.callbacks.DisconnectedCallback
import `in`.dragonbra.javasteam.steam.steamclient.configuration.SteamConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/** Owns the Steam CM connection and login state. */
class SteamSession(platform: AppPlatform) {
    internal val restrictCleartext = platform.updateTarget == UpdateTarget.ANDROID
    private val connections = steamConnections(useOkHttpForDirect = restrictCleartext)
    private val secrets = platform.secrets
    private var saved = secrets.load()
    private val _accounts = MutableStateFlow(saved.tokens.keys.sorted())
    val accounts = _accounts.asStateFlow()
    private val serverPrefs = platform.preferences("cm")

    /** Timers and teardown that must run on the UI thread. */
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val loginId = installLoginId(platform.preferences("device"))
    private val deviceName = platform.deviceName

    private val _state = MutableStateFlow(SessionState())
    val state = _state.asStateFlow()

    val log = SessionLog()
    val library = GameLibrary(platform.dataDir, log)
    private val _guard = MutableStateFlow(GuardAuthenticator {})
    val guard = _guard.asStateFlow()

    @Volatile private var generation = 0
    private val connectAttempt = AtomicInteger()
    @Volatile var client: SteamClient? = null
        private set
    @Volatile var licenses: List<License>? = null
        private set
    @Volatile var publishedFile: PublishedFile? = null
        private set
    @Volatile var httpClient: OkHttpClient = createHttpClient("")
        private set
    /** Where Steam saw the last logon come from, as a two-letter code. */
    @Volatile var country: String? = null
        private set
    @Volatile private var preparedClient: SteamClient? = null
    @Volatile private var onRememberedServer = false
    @Volatile private var steamUser: SteamUser? = null
    @Volatile private var loggedOn = false
    @Volatile private var activeAccount: String? = null
    @Volatile private var activeToken: String? = null
    @Volatile private var logonAttempts = 0
    @Volatile private var licenseAttempts = 0
    @Volatile private var pendingCredentials: Pair<String, String>? = null
    private var requestedAccount: String? = null
    private var loginStarted = false
    private var worker = newWorker()

    fun hasSavedToken(): Boolean = saved.selected != null

    fun setProxy(spec: String) {
        httpClient = createHttpClient(spec)
    }

    /** A syntactically broken proxy must not stop the app; say so once and connect directly. */
    private fun createHttpClient(spec: String) =
        HttpClients.create(spec, httpsOnly = restrictCleartext) { log.add(t("代理格式无效，已直连")) }

    /** Logs in with the cached token if there is one, otherwise with a QR code. */
    fun login(proxySpec: String) = start(proxySpec, saved.selected, null)

    fun loginWithQr(proxySpec: String) = start(proxySpec, null, null)

    fun loginWithCredentials(proxySpec: String, username: String, password: String) =
        start(proxySpec, null, username.trim() to password)

    fun switchAccount(proxySpec: String, account: String) {
        if (account in saved.tokens && !(loggedOn && activeAccount == account)) {
            start(proxySpec, account, null)
        }
    }

    fun logout() {
        val account = activeAccount ?: requestedAccount
        stop()
        if (account != null) forget(account)
        _state.value = SessionState()
    }

    fun removeAccount(account: String) {
        if (account == activeAccount || account == requestedAccount) logout()
        else forget(account)
    }

    private fun forget(account: String) {
        if (account !in saved.tokens) return
        saveAccounts(StoredSteamAccounts(saved.selected?.takeUnless { it == account }, saved.tokens - account))
    }

    private fun saveAccounts(accounts: StoredSteamAccounts) {
        saved = accounts
        _accounts.value = accounts.tokens.keys.sorted()
        val persisted = runCatching { secrets.save(accounts) }
        if (!persisted.getOrDefault(false)) {
            val detail = persisted.exceptionOrNull()?.let { " (${rootMessage(it)})" }.orEmpty()
            log.add(t("登录状态未能保存，下次启动可能需要重新登录") + detail)
        }
    }

    fun cancelLogin() {
        stop()
        _state.value = SessionState()
    }

    fun loadOwnedGames(force: Boolean) {
        val account = activeAccount ?: return
        val apps = client?.getHandler(SteamApps::class.java) ?: return
        library.load(account, apps, licenses ?: return, force)
    }

    private fun start(proxySpec: String, account: String?, credentials: Pair<String, String>?) {
        stop()
        val gen = generation
        requestedAccount = account
        _guard.value = GuardAuthenticator {
            inSession(gen) { setMessage("请在 Steam 手机 App 中确认登录") }
        }
        pendingCredentials = credentials
        val http = createHttpClient(proxySpec)
        httpClient = http
        val sc = SteamClient(
            SteamConfiguration.create { b ->
                b.withHttpClient(if (restrictCleartext) SteamDownloadHttp(http) else http)
                    .withProtocolTypes(ProtocolTypes.WEB_SOCKET)
                    .withConnectionFactory(connections)
            }
        )
        client = sc
        steamUser = sc.getHandler(SteamUser::class.java)
        publishedFile = sc.getHandler(SteamUnifiedMessages::class.java)!!.createService(PublishedFile::class.java)
        val callbacks = CallbackManager(sc)
        callbacks.subscribe<ConnectedCallback> { inSession(gen) { onConnected(gen) } }
        callbacks.subscribe<DisconnectedCallback> { cb -> inSession(gen) { onDisconnected(gen, cb) } }
        callbacks.subscribe<LoggedOnCallback> { cb -> inSession(gen) { onLoggedOn(gen, cb) } }
        callbacks.subscribe<LoggedOffCallback> { cb -> inSession(gen) { onLoggedOff(gen, cb) } }
        callbacks.subscribe<LicenseListCallback> { cb -> inSession(gen) { onLicenseList(gen, cb) } }
        callbacks.subscribe<AccountInfoCallback> { cb ->
            inSession(gen) { _state.update { it.copy(persona = cb.personaName) } }
        }

        Thread({
            while (gen == generation) {
                try {
                    callbacks.runWaitCallbacks(200)
                } catch (t: Throwable) {
                    if (gen == generation) log.add("callback loop: $t")
                }
            }
        }, "steam-callbacks").apply { isDaemon = true; start() }

        _state.value = SessionState(active = true, message = "正在连接 Steam…", account = account)
        // The proxy may carry credentials; keep the host but never the user info.
        val shownProxy = when {
            proxySpec.isBlank() -> "跟随系统"
            '@' in proxySpec -> "***@" + proxySpec.substringAfter('@')
            else -> proxySpec
        }
        log.add("连接 Steam CM，代理：$shownProxy")
        connectWithWatchdog(gen)
    }

    private fun inSession(gen: Int, block: () -> Unit) {
        main.launch { if (gen == generation) block() }
    }

    /** JavaSteam's WebSocket connect has no timeout; retry if it never reports back. */
    private fun connectWithWatchdog(gen: Int) {
        val sc = client ?: return
        if (gen != generation) return
        // Each attempt has its own number so an older watchdog cannot cut off a newer connection.
        val attempt = connectAttempt.incrementAndGet()
        // Fetching the server list is synchronous network I/O, so it must not run on the main thread.
        worker.execute {
            try {
                if (preparedClient !== sc) {
                    preparedClient = sc
                    onRememberedServer = useLastServer(serverPrefs, sc)
                    if (!onRememberedServer) preferHttpsServers(sc, log)
                    if (gen != generation) return@execute
                } else if (onRememberedServer) {
                    // The remembered server did not last; fall back to the full directory.
                    onRememberedServer = false
                    preferHttpsServers(sc, log)
                    if (gen != generation) return@execute
                }
                sc.connect()
            } catch (t: Throwable) {
                log.add("发起连接失败：$t")
            }
        }
        postDelayed(CONNECT_TIMEOUT_MS) {
            if (gen == generation && attempt == connectAttempt.get() && !sc.isConnected) {
                log.add("连接超时，重试…")
                setMessage("连接超时，正在换一个服务器…")
                runCatching { sc.disconnect() }
                retryLater(gen, 1000)
            }
        }
    }

    private fun postDelayed(delayMs: Long, block: () -> Unit) {
        main.launch {
            delay(delayMs)
            block()
        }
    }

    private fun retryLater(gen: Int, delayMs: Long) {
        val scheduled = connectAttempt.incrementAndGet()
        postDelayed(delayMs) {
            // Only the latest scheduled retry may run.
            val latest = scheduled == connectAttempt.get()
            if (latest && gen == generation && !loggedOn && client?.isConnected == false) connectWithWatchdog(gen)
        }
    }

    private fun stop() {
        generation++
        main.coroutineContext.cancelChildren()
        _guard.value.answer(null)
        _guard.value = GuardAuthenticator {}
        library.reset()
        val user = steamUser
        val sc = client
        loggedOn = false
        client = null
        steamUser = null
        publishedFile = null
        licenses = null
        country = null
        activeAccount = null
        activeToken = null
        logonAttempts = 0
        licenseAttempts = 0
        pendingCredentials = null
        requestedAccount = null
        loginStarted = false
        worker.shutdownNow()
        worker = newWorker()
        if (sc != null) {
            // Network teardown must stay off the main thread.
            Thread {
                runCatching { user?.logOff() }
                runCatching { sc.disconnect() }
            }.start()
        }
    }

    private fun onConnected(gen: Int) {
        if (gen != generation) return
        connectAttempt.incrementAndGet()
        log.add("已连接 Steam CM")
        client?.let { rememberServer(serverPrefs, it) }
        val account = activeAccount
        val token = activeToken
        if (!loggedOn && account != null && token != null) {
            logOn(account, token)
        } else if (!loginStarted) {
            loginStarted = true
            val credentials = pendingCredentials
            pendingCredentials = null
            val sc = client ?: return
            val requested = requestedAccount
            val savedToken = requested?.let(saved.tokens::get)
            if (requested != null && savedToken != null) {
                logOn(requested, savedToken)
            } else {
                val guard = _guard.value
                worker.execute { authenticate(gen, sc, credentials, guard) }
            }
        }
    }

    /** Obtains a refresh token (saved, credentials or QR) and logs on with it. */
    private fun authenticate(
        gen: Int,
        sc: SteamClient,
        credentials: Pair<String, String>?,
        guard: GuardAuthenticator,
    ) {
        try {
            val isActive = { gen == generation && !loggedOn }
            val result = if (credentials != null) {
                inSession(gen) { setMessage("正在验证账号…") }
                CredLogin(sc, deviceName, guard, log::add, isActive).authenticate(credentials.first, credentials.second)
            } else {
                inSession(gen) { setMessage("正在生成二维码…") }
                QrLogin(
                    client = sc,
                    deviceName = deviceName,
                    onQr = { url ->
                        inSession(gen) { _state.update { it.withMessage("用 Steam 手机 App 扫码").copy(qrUrl = url) } }
                    },
                    onLog = log::add,
                    isActive = isActive,
                ).authenticate()
            }
            inSession(gen) { logOn(result.accountName, result.refreshToken) }
        } catch (e: Throwable) {
            inSession(gen) {
                // AuthenticationException carries the Steam result; show it instead of its exception text.
                val detail = authFailure(e)?.result?.sourceText() ?: rootMessage(e)
                fail(gen, "登录失败：{0}", detail)
            }
        }
    }

    private fun logOn(account: String, token: String) {
        val user = steamUser ?: return
        val gen = generation
        activeAccount = account
        activeToken = token
        _state.update { it.withMessage("正在登录…").copy(account = account, qrUrl = null) }
        worker.execute {
            if (gen != generation) return@execute
            runCatching {
                user.logOn(
                    LogOnDetails(username = account, accessToken = token, loginID = loginId, shouldRememberPassword = true)
                )
            }.onFailure { fail(gen, "登录失败：{0}", rootMessage(it)) }
        }
    }

    private fun onLoggedOn(gen: Int, cb: LoggedOnCallback) {
        if (gen != generation) return
        if (cb.result != EResult.OK) {
            log.add("登录未成功：${cb.result} / ${cb.extendedResult}")
            val transient = cb.result == EResult.TryAnotherCM || cb.result == EResult.ServiceUnavailable
            if (transient && logonAttempts < MAX_LOGON_ATTEMPTS) {
                logonAttempts++
                setMessage("正在切换服务器…")
                runCatching { client?.disconnect() }
                retryLater(gen, 1200)
                return
            }
            // Only forget the token when Steam says it is no good.
            val account = activeAccount
            if (cb.result in REJECTED_TOKEN && account != null && saved.tokens[account] == activeToken) {
                forget(account)
            }
            // The status line stores source keys, so keep the untranslated form as its argument.
            fail(gen, "登录失败：{0}", cb.result.sourceText())
            return
        }
        loggedOn = true
        country = cb.ipCountryCode
        logonAttempts = 0
        val account = activeAccount
        val token = activeToken
        if (account != null && token != null && (saved.selected != account || saved.tokens[account] != token)) {
            saveAccounts(StoredSteamAccounts(account, saved.tokens + (account to token)))
        }
        if (account != null && licenses == null) {
            library.updateLicenseStatus(account, LibraryLoadStatus.Loading(t("正在获取 Steam 许可证…")))
            val attempt = connectAttempt.get()
            postDelayed(LICENSE_TIMEOUT_MS) {
                if (gen == generation && attempt == connectAttempt.get() && licenses == null) library.finishLicenseWait(account)
            }
        }
        _state.update {
            it.withMessage("已连接").copy(
                online = true,
                qrUrl = null,
                steamId = cb.clientSteamID?.convertToUInt64() ?: 0L,
            )
        }
        log.add("登录成功")
        loadProfileArt(gen)
    }

    private fun loadProfileArt(gen: Int) {
        val steamId = _state.value.steamId
        val player = client?.getHandler(SteamUnifiedMessages::class.java)?.createService(Player::class.java) ?: return
        worker.execute {
            try {
                val art = player.fetchProfileArt(steamId) ?: return@execute
                inSession(gen) { _state.update { it.copy(art = art) } }
            } catch (t: Throwable) {
                if (gen == generation) log.add("读取头像失败：$t")
            }
        }
    }

    private fun onLoggedOff(gen: Int, cb: LoggedOffCallback) {
        if (gen != generation) return
        log.add("已登出：${cb.result}")
        loggedOn = false
        if (cb.result in TAKEN_OVER) {
            // Reconnecting by itself would drop the other session, which would then do the same to this one.
            main.launch {
                if (gen != generation) return@launch
                val last = _state.value
                stop()
                _state.value = SessionState(
                    replaced = true,
                    message = "账号在别处登录，本设备已断开",
                    account = last.account,
                    persona = last.persona,
                    steamId = last.steamId,
                    art = last.art,
                )
            }
            return
        }
        if (cb.result == EResult.OK) {
            _state.update { it.withMessage("已从 Steam 登出").copy(online = false) }
        } else {
            // A non-OK logout (expired session, revoked token) needs its reason on screen, not only in the log.
            _state.update { it.withMessage("已从 Steam 登出：{0}", cb.result.sourceText()).copy(online = false) }
        }
    }

    private fun onDisconnected(gen: Int, cb: DisconnectedCallback) {
        if (gen != generation) return
        // The callback carries no result code, only whether this client asked for the disconnect.
        if (cb.isUserInitiated) {
            log.add(t("与 Steam 断开（用户主动）"))
            return
        }
        log.add(t("与 Steam 断开（非用户主动）"))
        loggedOn = false
        _state.update { if (it.active) it.withMessage("连接断开，正在重连…").copy(online = false) else it }
        retryLater(gen, 2000)
    }

    private fun onLicenseList(gen: Int, cb: LicenseListCallback) {
        if (gen != generation) return
        if (cb.result != EResult.OK) {
            log.add("获取许可证失败：${cb.result}")
            // Downloads need the license list; without a word here the queue waits forever.
            if (cb.result in LICENSE_RETRYABLE && licenseAttempts < LICENSE_RETRY_DELAYS_MS.size) {
                val waitMs = LICENSE_RETRY_DELAYS_MS[licenseAttempts]
                licenseAttempts++
                setMessage("许可证尚未就绪")
                activeAccount?.let { account ->
                    library.updateLicenseStatus(account, LibraryLoadStatus.Loading(t("许可证尚未就绪")))
                }
                log.add(t("许可证获取失败，{0} 秒后重试", waitMs / 1000))
                scheduleLicenseRetry(gen, waitMs)
            } else {
                setMessage("获取许可证失败，请重新登录后重试")
                activeAccount?.let { account ->
                    library.updateLicenseStatus(account, LibraryLoadStatus.Failed(t("获取许可证失败，请重新登录后重试")))
                }
            }
            return
        }
        licenseAttempts = 0
        licenses = cb.licenseList
        log.add("许可证：${cb.licenseList.size} 个")
        loadOwnedGames(false)
    }

    /**
     * A license list only arrives during a logon, so the retry is a fresh reconnect and logon.
     * The generation check keeps the pending retry tied to the session that scheduled it.
     */
    private fun scheduleLicenseRetry(gen: Int, waitMs: Long) {
        postDelayed(waitMs) {
            val sc = client ?: return@postDelayed
            // A reconnect that is already underway reports its own license list.
            if (gen != generation || licenses != null || loggedOn || sc.isConnected) return@postDelayed
            log.add(t("重试获取许可证…"))
            loggedOn = false
            runCatching { sc.disconnect() }
            retryLater(gen, 1200)
        }
    }

    private fun fail(gen: Int, source: String, vararg args: String) {
        val text = t(source, *args)
        log.add(text)
        inSession(gen) {
            stop()
            _state.value = SessionState(message = source, messageArgs = args.toList())
        }
    }

    private fun setMessage(source: String, vararg args: String) =
        _state.update { it.withMessage(source, *args) }

    /** Future.get() wraps the auth failure, so look through the cause chain. */
    private fun authFailure(t: Throwable): AuthenticationException? {
        var c: Throwable? = t
        while (c != null) {
            if (c is AuthenticationException) return c
            val next = c.cause
            if (next === c) break
            c = next
        }
        return null
    }

    private fun rootCause(t: Throwable): Throwable {
        var c = t
        while (true) {
            val next = c.cause ?: return c
            if (next === c) return c
            c = next
        }
    }

    private fun rootMessage(t: Throwable): String =
        rootCause(t).let { it.message ?: it.javaClass.simpleName }

    private fun newWorker() = Executors.newCachedThreadPool { r -> Thread(r, "steam-worker").apply { isDaemon = true } }

    private companion object {
        const val MAX_LOGON_ATTEMPTS = 5
        const val CONNECT_TIMEOUT_MS = 12_000L
        const val LICENSE_TIMEOUT_MS = 30_000L
        val REJECTED_TOKEN = setOf(
            EResult.InvalidPassword, EResult.AccessDenied, EResult.Expired,
            EResult.InvalidLoginAuthCode, EResult.Revoked,
        )
        val LICENSE_RETRYABLE = setOf(EResult.TryAnotherCM, EResult.ServiceUnavailable, EResult.RateLimitExceeded)
        val LICENSE_RETRY_DELAYS_MS = longArrayOf(15_000L, 45_000L, 120_000L)
        val TAKEN_OVER = setOf(EResult.LogonSessionReplaced, EResult.LoggedInElsewhere)
    }
}
