package app.workshopmanager.ui.preview

import app.workshopmanager.content.StreamingFile
import java.io.File

/** Where the player reads from: a finished file, or one that is still arriving. */
sealed interface Media {
    data class OnDisk(val file: File) : Media
    data class Streaming(val file: StreamingFile) : Media
}
