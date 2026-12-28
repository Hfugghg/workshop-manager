package app.workshopmanager.steam

import app.workshopmanager.i18n.t
import java.io.File
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The account's owned games, resolved through PICS and cached on disk. */
class GameLibrary(private val directory: File, private val log: SessionLog) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null

    private val _games = MutableStateFlow(emptyList<OwnedGame>())
    val games = _games.asStateFlow()

    /** Progress or error text; null when idle. */
    private val _status = MutableStateFlow<String?>(null)
    val status = _status.asStateFlow()

    @Synchronized
    fun load(account: String, apps: SteamApps, licenses: List<License>, force: Boolean) {
        if (!force) {
            val cached = GamesCache.load(directory, account, log::add)
            if (cached != null) {
                _games.value = cached
                // A previous failure must not leave its error on a loaded cache.
                _status.value = null
                return
            }
        }
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                _status.value = t("正在读取游戏库…")
                val list = OwnedGames.fetch(apps, licenses) {
                    ensureActive()
                    _status.value = it
                }
                ensureActive()
                GamesCache.save(directory, account, list, log::add)
                _games.value = list
                _status.value = null
                log.add("游戏库：${list.size} 个，支持工坊 ${list.count { it.hasWorkshop }} 个")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = t("读取失败：{0}", e.message ?: e.javaClass.simpleName)
                log.add("获取游戏列表失败：$e")
            } finally {
                // A later load may already own the field; only clear our own reference.
                synchronized(this@GameLibrary) {
                    if (job === coroutineContext[Job]) job = null
                }
            }
        }
    }

    @Synchronized
    fun cancel() {
        job?.cancel()
        _status.value = null
    }

    fun clear() {
        cancel()
        GamesCache.clear(directory)
        _games.value = emptyList()
    }
}
