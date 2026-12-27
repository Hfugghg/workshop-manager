package app.workshopmanager.data

import app.workshopmanager.workshop.Author
import app.workshopmanager.workshop.AuthorGame
import app.workshopmanager.workshop.AuthorSort
import app.workshopmanager.workshop.WorkshopAuthorRepository
import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class AuthorControllerTest {
    private class FakeRepository : WorkshopAuthorRepository {
        var failPage = 0
        val requests = mutableListOf<Pair<Int, Int>>()

        override suspend fun author(id: Long) = Author(id, "someone", null)
        override suspend fun authorGames(authorId: Long) = listOf(AuthorGame(10, "A"), AuthorGame(20, "B"))
        override suspend fun authorCount(authorId: Long, appId: Int, hideMature: Boolean, blocked: Set<String>) = appId

        override suspend fun authorFiles(
            authorId: Long,
            appId: Int,
            page: Int,
            hideMature: Boolean,
            blocked: Set<String>,
        ): WorkshopPage {
            requests += appId to page
            check(page != failPage) { "boom" }
            val item = WorkshopItem(appId * 100L + page, appId, "$page", "")
            return WorkshopPage(listOf(item), 2, if (page == 1) "2" else null)
        }

        override suspend fun subscribedAmong(appId: Int, ids: List<Long>) = ids.filter { it == 1002L }.toSet()
    }

    private fun TestScope.controller(repository: FakeRepository) =
        AuthorController(this, 1, 10, repository, false, { emptySet() }, {})

    @Test
    fun loadsEveryPageAndKeepsEachGamesList() = runTest {
        val repository = FakeRepository()
        val controller = controller(repository)
        controller.start()
        advanceUntilIdle()
        controller.select(20)
        advanceUntilIdle()
        controller.select(10)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals(listOf(10 to 1, 10 to 2, 20 to 1, 20 to 2), repository.requests)
        assertEquals(listOf(1001L, 1002L), state.list.items.map { it.id })
        assertEquals(true, state.list.complete)
        assertEquals(setOf(1002L), state.subscribed)
        assertEquals(listOf(10, 20), state.games.map { it.count })
    }

    @Test
    fun startingAgainRetriesAFailedList() = runTest {
        val repository = FakeRepository().apply { failPage = 2 }
        val controller = controller(repository)
        controller.start()
        advanceUntilIdle()
        assertEquals("boom", controller.state.value.list.error)

        repository.failPage = 0
        controller.start()
        advanceUntilIdle()
        assertEquals(null, controller.state.value.list.error)
        assertEquals(2, controller.state.value.list.items.size)
    }

    @Test
    fun sortsFromTheNaturalEndAndReverses() {
        val items = listOf(
            WorkshopItem(1, 1, "b", "", subscriptions = 5),
            WorkshopItem(2, 1, "A", "", subscriptions = 9),
        )
        assertEquals(listOf(2L, 1L), AuthorSort.Subscriptions.sort(items, false).map { it.id })
        assertEquals(listOf(2L, 1L), AuthorSort.Name.sort(items, false).map { it.id })
        assertEquals(listOf(1L, 2L), AuthorSort.Name.sort(items, true).map { it.id })
    }
}
