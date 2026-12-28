package app.workshopmanager.ui.subscriptions

import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.download.DownloadTask
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.WorkshopItem

/** A subscription together with what this phone has of it. */
internal data class Subscription(val item: WorkshopItem, val task: DownloadTask?) {
    val downloaded get() = task?.status == DownloadStatus.Done
    val outdated get() = downloaded && item.timeUpdated > (task?.timeUpdated ?: 0)
    val active get() = task?.active == true

    /** Downloaded, current and still on Steam, so it can be checked against its manifest again. */
    val repairable get() = downloaded && !outdated && item.available

    /** Never downloaded successfully and not on its way. */
    val missing get() = item.available && !downloaded && !active
}

internal enum class SubscriptionFilter(private val source: String, val matches: (Subscription) -> Boolean) {
    All("全部", { true }),
    Missing("未下载", { it.item.available && !it.downloaded }),
    Outdated("有更新", { it.outdated }),
    Downloaded("已下载", { it.downloaded }),
    Unavailable("已失效", { !it.item.available }),
    ;

    val label: String get() = t(source)
}

internal enum class SubscriptionSort(private val source: String, val order: Comparator<Subscription>?) {
    Default("默认顺序", null),
    Subscribed("订阅时间", compareByDescending { it.item.timeSubscribed }),
    Updated("最近更新", compareByDescending { it.item.timeUpdated }),
    Score("评分", compareByDescending { it.item.score }),
    Title("名称", compareBy(String.CASE_INSENSITIVE_ORDER) { it.item.title }),
    Size("大小", compareByDescending { it.item.fileSize }),
    ;

    val label: String get() = t(source)
}

private const val MB = 1L shl 20
private const val GB = 1L shl 30

internal enum class SizeRange(private val source: String, val range: LongRange) {
    Any("不限大小", 0..Long.MAX_VALUE),
    Small("10 MB 以下", 0 until 10 * MB),
    Medium("10–100 MB", 10 * MB until 100 * MB),
    Large("100 MB–1 GB", 100 * MB until GB),
    Huge("1 GB 以上", GB..Long.MAX_VALUE),
    ;

    val label: String get() = t(source)
}

/** How long ago something happened; an unknown time (0) only passes [Any]. */
internal enum class Age(private val source: String, private val days: Int, private val older: Boolean = false) {
    Any("不限时间", 0),
    Week("7 天内", 7),
    Month("30 天内", 30),
    Year("一年内", 365),
    Older("一年以前", 365, older = true),
    ;

    val label: String get() = t(source)

    /** Both times are in seconds. */
    fun matches(time: Long, now: Long): Boolean {
        if (this == Any) return true
        if (time <= 0) return false
        return (now - time > days * 86_400L) == older
    }
}

internal enum class VoteFilter(private val source: String, val vote: Boolean?) {
    Any("不限投票", null),
    Up("我赞过", true),
    Down("我踩过", false),
    ;

    val label: String get() = t(source)
}

/** Everything the subscription list is narrowed and ordered by. */
internal data class SubscriptionCriteria(
    val query: String = "",
    val status: SubscriptionFilter = SubscriptionFilter.All,
    val tags: TagFilter = TagFilter(),
    val size: SizeRange = SizeRange.Any,
    val subscribed: Age = Age.Any,
    val updated: Age = Age.Any,
    val vote: VoteFilter = VoteFilter.Any,
    val sort: SubscriptionSort = SubscriptionSort.Default,
    val reversed: Boolean = false,
) : java.io.Serializable {
    val narrowed get() = copy(sort = SubscriptionSort.Default, reversed = false) != SubscriptionCriteria()

    fun apply(
        all: List<Subscription>,
        sections: List<TagGroup>,
        votes: Map<Long, Boolean>,
        now: Long,
    ): List<Subscription> {
        val found = all.filter {
            val item = it.item
            status.matches(it) &&
                item.title.contains(query.trim(), ignoreCase = true) &&
                tags.matches(item.tags, sections) &&
                (size == SizeRange.Any || item.available && item.fileSize in size.range) &&
                subscribed.matches(item.timeSubscribed, now) &&
                updated.matches(item.timeUpdated, now) &&
                (vote.vote == null || votes[item.id] == vote.vote)
        }
        val sorted = sort.order?.let(found::sortedWith) ?: found
        return if (reversed) sorted.asReversed() else sorted
    }
}

/** Display names of tags, keyed by lowercase tag name. */
internal fun tagLabels(groups: List<TagGroup>): Map<String, String> =
    groups.flatMap { it.options }.associate { it.name.lowercase() to it.label }
