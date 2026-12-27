package app.workshopmanager.steam

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProfileArtTest {
    @Test
    fun buildsTheAddressFromTheHash() {
        assertEquals(
            "https://avatars.steamstatic.com/00ff0a_full.jpg",
            avatarUrl(byteArrayOf(0, -1, 10), ""),
        )
    }

    @Test
    fun hasNoAddressWithoutAPicture() {
        assertNull(avatarUrl(ByteArray(20), ""))
        assertNull(avatarUrl(ByteArray(0), ""))
    }
}
