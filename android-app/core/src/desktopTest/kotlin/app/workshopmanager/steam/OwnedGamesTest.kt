package app.workshopmanager.steam

import `in`.dragonbra.javasteam.types.KeyValue
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OwnedGamesTest {
    @Test
    fun `first games arrive before the remaining license packages and app data`() = runTest {
        val batches = mutableListOf<List<OwnedGame>>()
        val requestedApps = mutableSetOf<Int>()
        val finished = OwnedGames.resolve((1..301).toList(), {}, batches::add) { ids, packages ->
            if (packages) {
                if (301 in ids) assertTrue(batches.single().isNotEmpty())
                ids.associateWith { id ->
                    KeyValue().apply {
                        children.add(KeyValue("appids").apply {
                            children.add(KeyValue("0", id.toString()))
                            children.add(KeyValue("1", "1")) // Duplicate across license packages.
                        })
                    }
                }
            } else {
                if (301 in ids) assertTrue(batches.single().isNotEmpty())
                for (id in ids) assertTrue(requestedApps.add(id), "App $id queried more than once")
                ids.associateWith { id ->
                    app(name = "Game ${id.toString().padStart(3, '0')}", workshop = id == 301)
                }
            }
        }
        assertEquals(48, batches.first().size)
        assertEquals(301, finished.size)
        assertEquals(301, finished.first().appId)
        assertEquals(finished, batches.last())
    }

    @Test
    fun `a later failure leaves the published first results available`() = runTest {
        val batches = mutableListOf<List<OwnedGame>>()
        assertFailsWith<IllegalStateException> {
            OwnedGames.resolve((1..301).toList(), {}, batches::add) { ids, packages ->
                when {
                    !packages -> mapOf(1234 to app("First game", workshop = true))
                    301 in ids -> error("Connection dropped")
                    else -> mapOf(1 to KeyValue().apply {
                        children.add(KeyValue("appids").apply { children.add(KeyValue("0", "1234")) })
                    })
                }
            }
        }
        assertEquals(listOf(1234), batches.single().map { it.appId })
    }

    private fun app(name: String, workshop: Boolean) = KeyValue().apply {
        children.add(KeyValue("common").apply {
            children.add(KeyValue("name", name))
            children.add(KeyValue("type", "game"))
        })
        if (workshop) children.add(KeyValue("workshop_visible", "1"))
    }
}
