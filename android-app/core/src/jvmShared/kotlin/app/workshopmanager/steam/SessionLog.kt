package app.workshopmanager.steam

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** In-memory ring buffer shown on the diagnostics screen. */
class SessionLog {
    private val _lines = MutableStateFlow(emptyList<String>())
    val lines = _lines.asStateFlow()

    fun add(message: String) {
        val line = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) + " " + message
        _lines.update { (it + line).takeLast(MAX_LINES) }
    }

    private companion object {
        const val MAX_LINES = 300
    }
}
