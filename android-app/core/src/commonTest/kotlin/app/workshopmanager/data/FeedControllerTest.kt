package app.workshopmanager.data

import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.TagOption
import app.workshopmanager.workshop.WorkshopBrowseRepository
import app.workshopmanager.workshop.WorkshopPage
import app.workshopmanager.workshop.WorkshopSort
import app.workshopmanager.workshop.WorkshopSource
import app.workshopmanager.workshop.WorkshopTagCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class FeedControllerTest {
    private val language = MutableStateFlow("en")

    private class FakeApi : WorkshopBrowseRepository {
        override suspend fun query(
            appId: Int,
            source: WorkshopSource,
            sort: WorkshopSort,
            trendDays: Int,
            text: String,
            filter: TagFilter,
            sections: List<TagGroup>,
            cursor: String,
            hideMature: Boolean,
            blocked: Set<String>,
        ) = WorkshopPage(emptyList(), 0, null)

        override suspend fun tagCount(appId: Int, tag: String) = 1
        override suspend fun subscriptions(appId: Int, page: Int) = WorkshopPage(emptyList(), 0, null)
        override suspend fun votes(ids: List<Long>) = emptyMap<Long, Boolean>()
    }

    private class FakeCatalog(private val language: () -> String) : WorkshopTagCatalog {
        var loads = 0
            private set

        override suspend fun load(appId: Int): List<TagGroup> {
            loads++
            val japanese = language() == "ja"
            return listOf(
                TagGroup(
                    if (japanese) "ゲームモード" else "Game Modes",
                    listOf(TagOption("Map", if (japanese) "マップ" else "Map")),
                ),
            )
        }

        override suspend fun unused(appId: Int, tags: List<String>, count: suspend (String) -> Int) = emptySet<String>()
    }

    private fun controller(scope: kotlinx.coroutines.CoroutineScope): Pair<FeedController, FakeCatalog> {
        val catalog = FakeCatalog { language.value }
        val controller = FeedController(
            scope,
            online = { true },
            api = FakeApi(),
            settings = MutableStateFlow(settings()),
            tags = catalog,
            languageTag = { language.value },
            log = {},
        )
        return controller to catalog
    }

    private fun settings() = Settings(
        proxy = "",
        hideMature = false,
        dynamicColor = false,
        appId = 730,
        appName = "Counter-Strike 2",
        noticeAccepted = true,
        wifiOnly = false,
    )

    @Test
    fun languageChangeLoadsLocalizedSectionsAgain() = runTest {
        val (controller, catalog) = controller(this)
        controller.refresh()
        advanceUntilIdle()
        assertEquals("Game Modes", controller.feed.value.sections.single().title)
        assertEquals(1, catalog.loads)

        // The same sections in another language: reload instead of keeping the old labels.
        language.value = "ja"
        controller.languageChanged()
        advanceUntilIdle()
        assertEquals("ゲームモード", controller.feed.value.sections.single().title)
        assertEquals(2, catalog.loads)

        // Nothing changed, so a plain refresh must not fetch them again.
        controller.refresh()
        advanceUntilIdle()
        assertEquals(2, catalog.loads)
    }
}
