package app.workshopmanager.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File

/** Pinch and double-tap zoom with tiled decoding; coil-gif animates GIF and WebP. */
@Composable
internal fun AndroidZoomableImage(file: File, onError: () -> Unit) {
    val context = LocalContext.current
    val request = remember(file) {
        ImageRequest.Builder(context).data(file).listener(onError = { _, _ -> onError() }).build()
    }
    ZoomableAsyncImage(model = request, contentDescription = file.name, modifier = Modifier.fillMaxSize())
}
