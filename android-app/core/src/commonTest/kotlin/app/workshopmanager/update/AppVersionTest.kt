package app.workshopmanager.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppVersionTest {
    @Test
    fun parsesTagsWithPrefixesAndSuffixes() {
        assertEquals(listOf(0, 2, 0), AppVersion.parts("v0.2.0"))
        assertEquals(listOf(1, 2, 3), AppVersion.parts("1.2.3-beta.1"))
        assertEquals(listOf(1, 2), AppVersion.parts("V1.2+build5"))
        assertNull(AppVersion.parts("nightly"))
        assertNull(AppVersion.parts("v1.x"))
        assertNull(AppVersion.parts(""))
    }

    @Test
    fun comparesNumericParts() {
        assertTrue(AppVersion.isNewer("0.2.0", "0.1.0"))
        assertTrue(AppVersion.isNewer("0.10.0", "0.9.0"))
        assertTrue(AppVersion.isNewer("1.0", "0.9.9"))
        assertFalse(AppVersion.isNewer("0.1.0", "0.1.0"))
        assertFalse(AppVersion.isNewer("0.1.0", "0.1.1"))
        assertTrue(AppVersion.isNewer("v0.2.0", "0.1.0"))
        assertFalse(AppVersion.isNewer("invalid", "0.1.0"))
        assertFalse(AppVersion.isNewer("0.2.0", "unknown"))
    }
}
