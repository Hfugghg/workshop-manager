package app.workshopmanager.content

import kotlin.test.Test
import kotlin.test.assertEquals

class ServerRankingTest {
    @Test
    fun triesEveryServerThenPrefersTheFastestAndStillRechecksOthers() {
        val ranking = ServerRanking(listOf("a", "b", "c"))
        assertEquals(listOf("a", "b", "c"), List(3) { ranking.order().first() })

        ranking.record("a", 1.0)
        ranking.record("b", 9.0)
        ranking.record("c", 5.0)
        val firsts = List(32) { ranking.order().first() }
        assertEquals(28, firsts.count { it == "b" })
        assertEquals(setOf("a", "b", "c"), firsts.toSet())

        repeat(10) { ranking.failed("b") }
        assertEquals("c", List(2) { ranking.order() }.last().first())
    }
}
