package app.workshopmanager.workshop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkshopLinksTest {
    @Test
    fun readsIdsFromLinksAndBareNumbers() {
        val base = "https://steamcommunity.com"
        assertEquals(123L, WorkshopLinks.parseItemId("$base/sharedfiles/filedetails/?id=123"))
        assertEquals(123L, WorkshopLinks.parseItemId("看看这个 $base/workshop/filedetails?l=schinese&id=123&x=1 不错"))
        assertEquals(123L, WorkshopLinks.parseItemId("  123\n"))
    }

    @Test
    fun rejectsOtherText() {
        assertNull(WorkshopLinks.parseItemId("https://example.com/?id=123"))
        assertNull(WorkshopLinks.parseItemId("hello"))
        assertNull(WorkshopLinks.parseItemId("-5"))
        assertNull(WorkshopLinks.parseItemId("0"))
    }
}
