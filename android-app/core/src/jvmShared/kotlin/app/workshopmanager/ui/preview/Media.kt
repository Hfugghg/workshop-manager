package app.workshopmanager.ui.preview

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.workshopmanager.content.StreamStats
import app.workshopmanager.content.StreamingFile
import kotlinx.coroutines.delay
import java.io.File

/** Where the player reads from: a finished file, or one that is still arriving. */
sealed interface Media {
    data class OnDisk(val file: File) : Media
    data class Streaming(val file: StreamingFile) : Media {
        val stalls = StallMonitor()
        var stats by mutableStateOf(StreamStats())
            private set

        /** Keeps [stats] current until cancelled. */        suspend fun watch() {
            val speed = SpeedMeter()
            while (true) {
                val now = file.stats()
                stats = now.copy(bytesPerSecond = speed.sample(System.nanoTime() / 1_000_000, now.loadedBytes))
                delay(500)
            }
        }
    }
}
