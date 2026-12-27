package app.workshopmanager.data

import app.workshopmanager.workshop.Author
import app.workshopmanager.workshop.AuthorGame
import app.workshopmanager.workshop.AuthorSort
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.WorkshopAuthorRepository
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthorList(
    val items: List<WorkshopItem> = emptyList(),
    val loading: Boolean = false,
    val complete: Boolean = false,
    val error: String? = null,
)

data class AuthorState(
    /** The game being shown; independent of the app's current game. */
    val appId: Int,
    val author: Author? = null,
    val games: List<AuthorGame> = emptyList(),
    val lists: Map<Int, AuthorList> = emptyMap(),
    val sort: AuthorSort = AuthorSort.Updated,
    val reversed: Boolean = false,
    val subscribed: Set<Long> = emptySet(),
    /** Tag filters of games other than the app's current one, which shares discover's filter. */
    val filters: Map<Int, TagFilter> = emptyMap(),
) {
    val list: AuthorList get() = lists[appId] ?: AuthorList()
}

/** One author page. It outlives the screen so that returning from an item keeps the lists. */
class AuthorController(
    private val scope: CoroutineScope,
    val authorId: Long,
    /** The game the page was opened from; it stays first among the games. */
    val homeAppId: Int,
    private val repository: WorkshopAuthorRepository,
    private val hideMature: Boolean,
    private val blocked: (appId: Int) -> Set<String>,
    private val log: (String) -> Unit,
) {
    private val _state = MutableStateFlow(AuthorState(homeAppId))
    val state = _state.asStateFlow()

    private var profileJob: Job? = null
    private var gamesJob: Job? = null
    private var gamesComplete = false
    private val listJobs = mutableMapOf<Int, Job>()

    /** Reads whatever is still missing, so it also serves as the retry. */
    fun start() {
        if (_state.value.author == null && profileJob?.isActive != true) {
            profileJob = scope.launch {
                attempt("读取作者资料失败") {
                    val author = repository.author(authorId)
                    _state.update { it.copy(author = author) }
                }
            }
        }
        if (!gamesComplete && gamesJob?.isActive != true) gamesJob = scope.launch { loadGames() }
        load(_state.value.appId)
    }

    fun select(appId: Int) {
        _state.update { it.copy(appId = appId) }
        load(appId)
    }

    fun filterBy(appId: Int, filter: TagFilter) = _state.update { it.copy(filters = it.filters + (appId to filter)) }

    fun sortBy(sort: AuthorSort) = _state.update { it.copy(sort = sort) }

    fun reverse() = _state.update { it.copy(reversed = !it.reversed) }

    /** Subscriptions may have changed on an item's page. */
    fun refreshMarks() {
        _state.value.lists.forEach { (appId, list) ->
            if (list.complete) scope.launch { mark(appId, list.items.map { it.id }) }
        }
    }

    fun close() = scope.cancel()

    private suspend fun loadGames() {
        attempt("读取作者的游戏列表失败") {
            val games = repository.authorGames(authorId)
            _state.update { it.copy(games = games) }
            var missing = false
            for (game in games) {
                val counted = attempt("读取 ${game.name} 的作品数失败") {
                    val count = repository.authorCount(authorId, game.appId, hideMature, blocked(game.appId))
                    _state.update { s ->
                        s.copy(games = s.games.map { if (it.appId == game.appId) it.copy(count = count) else it })
                    }
                }
                missing = missing || !counted
            }
            gamesComplete = !missing
        }
    }

    private fun load(appId: Int) {
        if (listJobs[appId]?.isActive == true || _state.value.lists[appId]?.complete == true) return
        listJobs[appId] = scope.launch {
            var items = emptyList<WorkshopItem>()
            edit(appId) { AuthorList(loading = true) }
            try {
                var page: Int? = 1
                while (page != null) {
                    val result = repository.authorFiles(authorId, appId, page, hideMature, blocked(appId))
                    val added = result.items.filterNot { new -> items.any { it.id == new.id } }
                    items = items + added
                    edit(appId) { it.copy(items = items) }
                    mark(appId, added.map { it.id })
                    page = result.nextCursor?.toInt()
                }
                edit(appId) { it.copy(loading = false, complete = true) }
            } catch (e: TimeoutCancellationException) {
                edit(appId) { it.copy(loading = false, error = "请求超时") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                edit(appId) { it.copy(loading = false, error = e.message ?: "读取作品失败") }
            }
        }
    }

    private suspend fun mark(appId: Int, ids: List<Long>) {
        if (ids.isEmpty()) return
        attempt("读取订阅状态失败") {
            val subscribed = repository.subscribedAmong(appId, ids)
            _state.update { it.copy(subscribed = it.subscribed - ids.toSet() + subscribed) }
        }
    }

    private fun edit(appId: Int, change: (AuthorList) -> AuthorList) = _state.update {
        it.copy(lists = it.lists + (appId to change(it.lists[appId] ?: AuthorList())))
    }

    /** For the parts the page can do without: failures are only logged. */
    private suspend fun attempt(failure: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: TimeoutCancellationException) {
        log("$failure：请求超时")
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log("$failure：${e.message}")
        false
    }
}
