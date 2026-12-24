package app.workshopmanager.steam

import android.content.Context
import `in`.dragonbra.javasteam.steam.handlers.steamapps.License
import `in`.dragonbra.javasteam.steam.handlers.steamapps.SteamApps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The account's owned games, resolved through PICS and cached on disk. */
class GameLibrary(private val context: Context, private val log: SessionLog) {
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
            val cached = GamesCache.load(context, account)
            if (cached != null) {
                _games.value = cached
                return
            }
        }
        if (job?.isActive == true) return
        job = scope.launch {
            try {
                _status.value = "正在读取游戏库…"
                val list = OwnedGames.fetch(apps, licenses) {
                    ensureActive()
                    _status.value = it
                }
                ensureActive()
                GamesCache.save(context, account, list)
                _games.value = list
                _status.value = null
                log.add("游戏库：${list.size} 个，支持工坊 ${list.count { it.hasWorkshop }} 个")
            } catch (t: Exception) {
                ensureActive()
                _status.value = "读取失败：${t.message ?: t.javaClass.simpleName}"
                log.add("获取游戏列表失败：$t")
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
        GamesCache.clear(context)
        _games.value = emptyList()
    }
}
