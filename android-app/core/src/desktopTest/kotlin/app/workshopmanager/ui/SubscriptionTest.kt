package app.workshopmanager.ui

import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.download.DownloadTask
import app.workshopmanager.i18n.I18n
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.components.formatCount
import app.workshopmanager.ui.subscriptions.Age
import app.workshopmanager.ui.subscriptions.SizeRange
import app.workshopmanager.ui.subscriptions.Subscription
import app.workshopmanager.ui.subscriptions.SubscriptionCriteria
import app.workshopmanager.ui.subscriptions.SubscriptionFilter
import app.workshopmanager.ui.subscriptions.SubscriptionSort
import app.workshopmanager.ui.subscriptions.VoteFilter
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.TagOption
import app.workshopmanager.workshop.WorkshopItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.util.Locale

class SubscriptionTest {
    private fun subscription(id: Long, status: DownloadStatus?, updated: Long = 1, available: Boolean = true) =
        Subscription(
            WorkshopItem(id, 1, "$id", "", timeUpdated = updated, available = available),
            status?.let { DownloadTask(id, 1, "$id", "", 0, 1, it) },
        )

    @Test
    fun filtersByWhatThePhoneHas() {
        val all = listOf(
            subscription(1, null),
            subscription(2, DownloadStatus.Done),
            subscription(3, DownloadStatus.Done, updated = 2),
            subscription(4, DownloadStatus.Running),
            subscription(5, DownloadStatus.Failed),
            subscription(6, null, available = false),
        )
        fun ids(filter: SubscriptionFilter) = all.filter(filter.matches).map { it.item.id }

        assertEquals(listOf(1L, 4L, 5L), ids(SubscriptionFilter.Missing))
        assertEquals(listOf(3L), ids(SubscriptionFilter.Outdated))
        assertEquals(listOf(2L, 3L), ids(SubscriptionFilter.Downloaded))
        assertEquals(listOf(6L), ids(SubscriptionFilter.Unavailable))
        // Bulk download skips what is already on its way or gone.
        assertEquals(listOf(1L, 5L), all.filter { it.missing }.map { it.item.id })
    }

    @Test
    fun narrowsByTagsSizeTimeAndVote() {
        val day = 86_400L
        val now = 1000 * day
        fun of(id: Long, tags: List<String>, size: Long, subscribedDaysAgo: Long) = Subscription(
            WorkshopItem(id, 1, "$id", "", fileSize = size, tags = tags, timeSubscribed = now - subscribedDaysAgo * day),
            null,
        )
        val all = listOf(
            of(1, listOf("Map", "SciFi"), 5L shl 20, 1),
            of(2, listOf("skin", "SciFi"), 500L shl 20, 20),
            of(3, listOf("Skin", "Fantasy"), 2L shl 30, 400),
        )
        val sections = listOf(
            TagGroup("类型", listOf(TagOption("Map", "地图"), TagOption("Skin", "皮肤"))),
            TagGroup("风格", listOf(TagOption("SciFi", "科幻"), TagOption("Fantasy", "奇幻"))),
        )
        fun ids(criteria: SubscriptionCriteria, votes: Map<Long, Boolean> = emptyMap()) =
            criteria.apply(all, sections, votes, now).map { it.item.id }

        // Either type within a section, and the style from the other section as well.
        val tags = TagFilter(include = setOf("Map", "Skin", "SciFi"))
        assertEquals(listOf(1L, 2L), ids(SubscriptionCriteria(tags = tags)))
        assertEquals(listOf(1L), ids(SubscriptionCriteria(tags = TagFilter(exclude = setOf("Skin")))))
        assertEquals(listOf(3L), ids(SubscriptionCriteria(size = SizeRange.Huge)))
        assertEquals(listOf(1L, 2L), ids(SubscriptionCriteria(subscribed = Age.Month)))
        assertEquals(listOf(3L), ids(SubscriptionCriteria(subscribed = Age.Older)))
        assertEquals(listOf(2L), ids(SubscriptionCriteria(vote = VoteFilter.Down), mapOf(1L to true, 2L to false)))
        assertEquals(listOf(3L, 2L, 1L), ids(SubscriptionCriteria(sort = SubscriptionSort.Size)))
        assertEquals(listOf(1L, 2L, 3L), ids(SubscriptionCriteria(sort = SubscriptionSort.Size, reversed = true)))
    }

    @Test
    fun criteriaSurviveSavedInstanceState() {
        val criteria = SubscriptionCriteria(tags = TagFilter().cycle("Map").cycle("Skin").cycle("Skin"))
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(criteria) }.toByteArray()
        assertEquals(criteria, ObjectInputStream(bytes.inputStream()).readObject())
    }

    @Test
    fun formatsSizesAndCounts() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.US)
        // Counts follow the UI language, not the JVM locale.
        I18n.set("zh-Hans")
        try {
            assertEquals("1023 B", formatBytes(1023))
            assertEquals("1.5 MB", formatBytes(3L shl 19))
            assertEquals("2.00 GB", formatBytes(2L shl 30))
            assertEquals("9999", formatCount(9999))
            assertEquals("1.3万", formatCount(13_000))
        } finally {
            Locale.setDefault(previous)
            I18n.set("")
        }
    }
}
