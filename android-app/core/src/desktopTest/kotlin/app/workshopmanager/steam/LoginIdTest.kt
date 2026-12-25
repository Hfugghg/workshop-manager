package app.workshopmanager.steam

import app.workshopmanager.platform.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LoginIdTest {
    private class MemoryPreferences : Preferences {
        private val values = mutableMapOf<String, Any>()
        override fun getString(key: String) = values[key] as String?
        override fun getBoolean(key: String, default: Boolean) = default
        override fun getStringSet(key: String) = emptySet<String>()
        override fun put(values: Map<String, Any>) {
            this.values.putAll(values)
        }
    }

    @Test
    fun eachInstallationKeepsItsOwnId() {
        val first = MemoryPreferences()
        val id = installLoginId(first)

        assertEquals(id, installLoginId(first))
        assertNotEquals(id, installLoginId(MemoryPreferences()))
    }
}
