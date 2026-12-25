package app.workshopmanager.data

import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SubscriptionsControllerTest {
    private var online = true
    private var now = 0L
    private var failing = false
    private val requests = mutableListOf<Pair<Int, Int>>()
    private var pages = listOf(listOf(1L, 2L), listOf(2L, 3L))
    private val refused = mutableSetOf<Long>()

    private fun TestScope.controller() = SubscriptionsController(
        this,
        online = { online },
        fetch = { appId, page ->
            requests += appId to page
            if (failing) error("offline")
            val items = pages[page - 1].map { WorkshopItem(it, appId, "$it", "") }
            WorkshopPage(items, 4, if (page < pages.size) "${page + 1}" else null)
        },
        remove = { _, id -> if (id in refused) error("refused") },
        log = {},
        clock = { now },
    )

    private val SubscriptionsController.ids get() = state.value.items.map { it.id }

    @Test
    fun readsEveryPageWithoutDuplicates() = runTest {
        val controller = controller()

        controller.load(10)
        controller.load(10)
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L, 3L), controller.ids)
        assertEquals(listOf(10 to 1, 10 to 2), requests)
        assertTrue(controller.state.value.complete)
    }

    @Test
    fun reloadsOnlyWhenStaleForcedOrInvalidated() = runTest {
        val controller = controller()
        fun reads(action: () -> Unit): Int {
            requests.clear()
            action()
            advanceUntilIdle()
            return requests.size
        }
        reads { controller.load(10) }

        assertEquals(0, reads { controller.load(10) })
        assertEquals(2, reads { controller.load(10, force = true) })
        assertEquals(2, reads { controller.invalidate(); controller.load(10) })
        now += 60_000
        assertEquals(2, reads { controller.load(10) })
    }

    @Test
    fun doesNothingOfflineOrWithoutAGame() = runTest {
        val controller = controller()

        controller.load(0)
        online = false
        controller.load(10)
        advanceUntilIdle()

        assertTrue(requests.isEmpty())
    }

    @Test
    fun aFailedRefreshKeepsTheListAndSwitchingGamesDropsIt() = runTest {
        val controller = controller()
        controller.load(10)
        advanceUntilIdle()

        failing = true
        controller.load(10, force = true)
        advanceUntilIdle()

        assertEquals(listOf(1L, 2L, 3L), controller.ids)
        assertEquals("offline", controller.state.value.error)

        controller.load(20)

        assertTrue(controller.ids.isEmpty())
        assertNull(controller.state.value.error)
        advanceUntilIdle()
    }

    @Test
    fun unsubscribeRemovesOnlyWhatSteamAccepted() = runTest {
        val controller = controller()
        controller.load(10)
        advanceUntilIdle()
        refused += 2L
        var outcome: Pair<List<Long>, Int>? = null

        controller.unsubscribe(controller.state.value.items) { removed, failed ->
            outcome = removed.map { it.id } to failed
        }
        assertEquals(3, controller.state.value.removing)
        advanceUntilIdle()

        assertEquals(listOf(1L, 3L) to 1, outcome)
        assertEquals(listOf(2L), controller.ids)
        assertEquals(0, controller.state.value.removing)
    }
}
