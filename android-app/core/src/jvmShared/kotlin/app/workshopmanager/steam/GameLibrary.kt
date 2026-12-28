package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import java.io.File
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LibraryLoadStatus {
    val message: String

    data class Loading(override val message: String) : LibraryLoadStatus
    data class Failed(override val message: String) : LibraryLoadStatus
}

/** The account's owned games, resolved through PICS and cached on disk. */
class GameLibrary(private val directory: File, private val log: SessionLog) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var currentAccount: String? = null
    private var complete = false

    private val _games = MutableStateFlow(emptyList<OwnedGame>())
    val games = _games.asStateFlow()

    private val _status = MutableStateFlow<LibraryLoadStatus?>(null)
    val status = _status.asStateFlow()

    @Synchronized
    fun updateLicenseStatus(account: String, status: LibraryLoadStatus) {
        selectAccount(account)
        if (job?.isActive != true) _status.value = status
    }

    @Synchronized
    fun finishLicenseWait(account: String) {
        if (currentAccount == account && job?.isActive != true && _status.value is LibraryLoadStatus.Loading) {
            _status.value = LibraryLoadStatus.Failed(t("获取许可证失败，请重新登录后重试"))
        }
    }

    @Synchronized
    fun load(account: String, apps: SteamApps, licenses: List<License>, force: Boolean) {
        selectAccount(account)
        if (job?.isActive == true) return
        _status.value = LibraryLoadStatus.Loading(t("正在读取游戏库…"))
        job = scope.launch(start = CoroutineStart.LAZY) {
            val request = coroutineContext[Job]
            try {
                val cached = if (force) null else GamesCache.load(directory, account, log::add)
                val list = cached ?: OwnedGames.fetch(apps, licenses, progress = { message ->
                    synchronized(this@GameLibrary) {
                        if (job === request) _status.value = LibraryLoadStatus.Loading(message)
                    }
                }, onBatch = { batch ->
                    synchronized(this@GameLibrary) {
                        if (job === request && !complete) _games.value = batch
                    }
                })
                synchronized(this@GameLibrary) {
                    if (job !== request) return@launch
                    _games.value = list
                    complete = true
                    if (cached == null) GamesCache.save(directory, account, list, log::add)
                    _status.value = null
                }
                if (cached == null) log.add("游戏库：${list.size} 个，支持工坊 ${list.count { it.hasWorkshop }} 个")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                synchronized(this@GameLibrary) {
                    if (job === request) {
                        _status.value = LibraryLoadStatus.Failed(t("读取失败：{0}", e.message ?: e.javaClass.simpleName))
                    }
                }
                log.add("获取游戏列表失败：$e")
            } finally {
                // A later load may already own the field; only clear our own reference.
                synchronized(this@GameLibrary) {
                    if (job === request) job = null
                }
            }
        }
        job?.start()
    }

    @Synchronized
    fun cancel() {
        job?.cancel()
        job = null
        _status.value = null
    }

    @Synchronized
    fun clear() {
        cancel()
        GamesCache.clear(directory)
        currentAccount = null
        complete = false
        _games.value = emptyList()
    }

    // Called with the library lock held.
    private fun selectAccount(account: String) {
        if (currentAccount == account) return
        cancel()
        currentAccount = account
        complete = false
        _games.value = emptyList()
    }
}
