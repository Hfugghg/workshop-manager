package app.workshopmanager.ui.preview

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil3.request.ImageRequest
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage

/** Pinch and double-tap zoom with tiled decoding; coil-gif animates GIF and WebP. */
@Composable
internal fun AndroidZoomableImage(model: Any, description: String, onError: () -> Unit) {
    val context = LocalContext.current
    val request = remember(model) {
        ImageRequest.Builder(context).data(model).listener(onError = { _, _ -> onError() }).build()
    }
    ZoomableAsyncImage(model = request, contentDescription = description, modifier = Modifier.fillMaxSize())
}
