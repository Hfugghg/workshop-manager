package app.workshopmanager.steam

import app.workshopmanager.platform.StoredSteamAccounts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StoredSteamAccountsTest {
    @Test
    fun readsLegacyLoginAndKeepsBothAccountsAfterAddingAnother() {
        val legacy = StoredSteamAccounts.decode("first-token", "first")
        assertEquals("first", legacy.selected)

        val updated = StoredSteamAccounts("second", legacy.tokens + ("second" to "second-token"))
        val restored = StoredSteamAccounts.decode(updated.encode(), null)

        assertEquals("second", restored.selected)
        assertEquals(mapOf("first" to "first-token", "second" to "second-token"), restored.tokens)
    }

    @Test
    fun keepsOtherAccountsWhenTheSelectedAccountIsRemoved() {
        val updated = StoredSteamAccounts(tokens = mapOf("first" to "first-token"))
        val restored = StoredSteamAccounts.decode(updated.encode(), "")

        assertNull(restored.selected)
        assertEquals(updated.tokens, restored.tokens)
    }
}
