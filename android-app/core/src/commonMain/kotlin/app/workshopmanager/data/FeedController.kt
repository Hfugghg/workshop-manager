package app.workshopmanager.data

import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.WorkshopBrowseRepository
import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopPage
import app.workshopmanager.workshop.WorkshopSort
import app.workshopmanager.workshop.WorkshopSource
import app.workshopmanager.workshop.WorkshopTagCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Feed(
    val query: String = "",
    val source: WorkshopSource = WorkshopSource.Everyone,
    val sort: WorkshopSort = WorkshopSort.Trend,
    /** How far back the trending sort looks. */
    val trendDays: Int = 7,
    val filter: TagFilter = TagFilter(),
    val items: List<WorkshopItem> = emptyList(),
    /** Sections declared by the game; empty if it has none or they could not be read. */
    val sections: List<TagGroup> = emptyList(),
    val sectionsLoading: Boolean = false,
    /** Declared tags that no item carries. */
    val unusedTags: Set<String> = emptySet(),
    /** Frequent tags among the results, offered when there are no declared sections. */
    val commonTags: List<String> = emptyList(),
    val total: Int = 0,
    val nextCursor: String? = null,
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val error: String? = null,
)

/** The discover screen's paged query; lives outside composition so it survives navigation. */
class FeedController(
    private val scope: CoroutineScope,
    private val online: () -> Boolean,
    private val api: WorkshopBrowseRepository,
    private val settings: StateFlow<Settings>,
    private val tags: WorkshopTagCatalog,
    /** Steam's language code; declared tags come back localized in it. */
    private val languageTag: () -> String,
    private val log: (String) -> Unit,
) {
    private val _feed = MutableStateFlow(Feed())
    val feed = _feed.asStateFlow()
    private var job: Job? = null
    private var tagsJob: Job? = null
    private var unusedJob: Job? = null

    /** The language the loaded sections were fetched in; see [languageChanged]. */
    private var sectionsTag: String? = null

    /** Searching and sorting cover the whole workshop, so both leave a personal source. */
    fun search(query: String) = changeFilter { it.copy(query = query, source = WorkshopSource.Everyone) }

    fun sortBy(sort: WorkshopSort) =
        changeFilter { it.copy(sort = sort, query = "", source = WorkshopSource.Everyone) }

    fun trendOver(days: Int) = changeFilter { it.copy(trendDays = days) }

    fun browse(source: WorkshopSource) = changeFilter { it.copy(source = source, query = "") }

    fun filterBy(filter: TagFilter) = changeFilter { it.copy(filter = filter) }

    /** Drops all filters and results. */
    fun reset() {
        job?.cancel()
        tagsJob?.cancel()
        unusedJob?.cancel()
        _feed.value = Feed()
        sectionsTag = null
    }

    /**
     * Tag names are Steam's canonical terms, so filters and results survive a language switch;
     * only section titles and labels are localized, and those come from the fetched page. The old
     * sections stay on screen until the page for the new language arrives.
     */
    fun languageChanged() {
        if (sectionsTag == languageTag()) return
        tagsJob?.cancel()
        loadSections()
    }

    fun refresh() {
        job?.cancel()
        _feed.update { it.copy(items = emptyList(), nextCursor = null, total = 0, error = null, loading = false) }
        loadSections()
        findUnusedTags()
        load("*")
    }

    /** Tag sections come over HTTP, independently of the Steam connection. */
    private fun loadSections() {
        val appId = settings.value.appId
        val tag = languageTag()
        if (appId == 0 || tagsJob?.isActive == true) return
        if (_feed.value.sections.isNotEmpty() && sectionsTag == tag) return
        _feed.update { it.copy(sectionsLoading = true) }
        tagsJob = scope.launch {
            val sections = try {
                tags.load(appId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            sectionsTag = tag
            _feed.update { it.copy(sections = sections, sectionsLoading = false) }
            findUnusedTags()
        }
    }

    /** Counting needs the Steam connection, which may come after the sections do. */
    private fun findUnusedTags() {
        val appId = settings.value.appId
        val declaredTags = _feed.value.sections.flatMap { group -> group.options.map { it.name } }
        if (!online() || declaredTags.isEmpty() || unusedJob?.isActive == true) return
        unusedJob = scope.launch {
            try {
                val unused = tags.unused(appId, declaredTags) { api.tagCount(appId, it) }
                _feed.update { it.copy(unusedTags = unused) }
            } catch (e: TimeoutCancellationException) {
                log("统计标签数量超时")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("统计标签数量失败：$e")
            }
        }
    }

    fun loadMore() {
        val feed = _feed.value
        if (feed.loading || feed.error != null) return
        load(feed.nextCursor ?: return)
    }

    fun retry() {
        val cursor = _feed.value.nextCursor ?: "*"
        _feed.update { it.copy(error = null) }
        load(cursor)
    }

    private fun changeFilter(change: (Feed) -> Feed) {
        _feed.update(change)
        refresh()
    }

    private fun load(cursor: String) {
        if (!online() || settings.value.appId == 0) return
        _feed.update { it.copy(loading = true) }
        job = scope.launch {
            val feed = _feed.value
            val current = settings.value
            try {
                val page = api.query(
                    current.appId, feed.source, feed.sort, feed.trendDays, feed.query, feed.filter, feed.sections,
                    cursor, current.hideMature, current.blockedTags[current.appId].orEmpty(),
                )
                _feed.update { it.append(page) }
            } catch (e: TimeoutCancellationException) {
                fail("请求超时")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("工坊查询失败：$e")
                fail(e.message ?: e.toString())
            }
        }
    }

    private fun Feed.append(page: WorkshopPage): Feed {
        val merged = (items + page.items).distinctBy { it.id }
        val common = merged.flatMap { it.tags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(MAX_TAGS).map { it.key }
        return copy(
            items = merged,
            commonTags = (filter.include + filter.exclude + common).distinct(),
            total = page.total,
            nextCursor = page.nextCursor,
            loading = false,
            loaded = true,
        )
    }

    private fun fail(message: String) = _feed.update { it.copy(loading = false, loaded = true, error = message) }

    private companion object {
        const val MAX_TAGS = 16
    }
}
