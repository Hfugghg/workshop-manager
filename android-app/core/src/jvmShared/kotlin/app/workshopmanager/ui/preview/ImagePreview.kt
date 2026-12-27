package app.workshopmanager.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.workshopmanager.ui.LocalPlatformUi
import java.io.File

@Composable
internal fun ImagePreview(file: File) {
    var failed by remember(file) { mutableStateOf(false) }
    if (failed) UnsupportedPreview(file.name) else LocalPlatformUi.current.ZoomableImage(file, file.name) { failed = true }
}
