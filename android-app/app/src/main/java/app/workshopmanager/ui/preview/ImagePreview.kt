package app.workshopmanager.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File

/** Pinch and double-tap zoom with tiled decoding; coil-gif animates GIF and WebP. */
@Composable
internal fun ImagePreview(file: File) {
    val context = LocalContext.current
    var failed by remember(file) { mutableStateOf(false) }
    if (failed) {
        UnsupportedPreview(file.name)
        return
    }
    val request = remember(file) {
        ImageRequest.Builder(context).data(file).listener(onError = { _, _ -> failed = true }).build()
    }
    ZoomableAsyncImage(model = request, contentDescription = file.name, modifier = Modifier.fillMaxSize())
}
