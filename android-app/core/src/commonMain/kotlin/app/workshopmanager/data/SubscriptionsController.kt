package app.workshopmanager.data

import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubscriptionsState(
    val appId: Int = 0,
    val items: List<WorkshopItem> = emptyList(),
    val loading: Boolean = false,
    /** True once every page has been read at least once. */
    val complete: Boolean = false,
    val error: String? = null,
    /** Number of items still being unsubscribed. */
    val removing: Int = 0,
    /** The account's votes on these items, true for up; null until they have been read. */
    val votes: Map<Long, Boolean>? = null,
)

/** The account's full subscription list for one game, shared across tab switches. */
class SubscriptionsController(
    private val scope: CoroutineScope,
    private val online: () -> Boolean,
    private val fetch: suspend (appId: Int, page: Int) -> WorkshopPage,
    private val remove: suspend (appId: Int, itemId: Long) -> Unit,
    private val log: (String) -> Unit,
    private val clock: () -> Long,
    private val votes: suspend (ids: List<Long>) -> Map<Long, Boolean> = { emptyMap() },
) {
    private val _state = MutableStateFlow(SubscriptionsState())
    val state = _state.asStateFlow()

    private var job: Job? = null
    private var loadedAt: Long? = null
    private val mutations = mutableListOf<Job>()

    fun load(appId: Int, force: Boolean = false) {
        if (appId <= 0 || !online()) return
        val current = _state.value
        val sameGame = current.appId == appId
        if (sameGame && job?.isActive == true && !force) return
        val fresh = current.complete && loadedAt?.let { clock() - it < FRESH_MS } == true
        if (sameGame && fresh && !force) return

        job?.cancel()
        _state.value = if (sameGame) {
            current.copy(loading = true, error = null)
        } else {
            SubscriptionsState(appId = appId, loading = true, removing = current.removing)
        }
        job = scope.launch {
            try {
                var items = emptyList<WorkshopItem>()
                var page: Int? = 1
                while (page != null) {
                    val result = fetch(appId, page)
                    items = (items + result.items).distinctBy { it.id }
                    page = result.nextCursor?.toInt()?.takeIf { result.items.isNotEmpty() }
                    // Show the first load page by page; a refresh swaps the list only once it is whole.
                    if (!_state.value.complete) _state.update { it.copy(items = items) }
                }
                loadedAt = clock()
                _state.update { it.copy(items = items, loading = false, complete = true) }
                loadVotes(items.map { it.id })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "读取订阅失败") }
            }
        }
    }

    /** Votes only feed one filter, so failing to read them does not fail the list. */
    private suspend fun loadVotes(ids: List<Long>) {
        try {
            val result = votes(ids)
            _state.update { it.copy(votes = result) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("读取投票记录失败：${e.message}")
        }
    }

    /** Call after subscribing or voting elsewhere so the next visit reloads. */
    fun invalidate() {
        loadedAt = null
    }

    fun reset() {
        job?.cancel()
        mutations.forEach(Job::cancel)
        mutations.clear()
        loadedAt = null
        _state.value = SubscriptionsState()
    }

    fun unsubscribe(items: List<WorkshopItem>, onDone: (removed: List<WorkshopItem>, failed: Int) -> Unit) {
        val appId = _state.value.appId
        _state.update { it.copy(removing = it.removing + items.size) }
        mutations.removeAll { it.isCompleted }
        mutations += scope.launch {
            val removed = mutableListOf<WorkshopItem>()
            for (item in items) {
                try {
                    remove(appId, item.id)
                    ensureActive()
                    removed += item
                    _state.update { s -> s.copy(items = s.items.filterNot { it.id == item.id }) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log("取消订阅 ${item.id} 失败：${e.message}")
                }
                _state.update { it.copy(removing = it.removing - 1) }
            }
            // A reload that was running may still hold the removed items.
            invalidate()
            onDone(removed, items.size - removed.size)
        }
    }

    private companion object {
        const val FRESH_MS = 60_000L
    }
}
