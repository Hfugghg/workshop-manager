package app.workshopmanager.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import app.workshopmanager.ui.LocalPlatformUi
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An accent colour sampled from the preview image, animated in once it is known. */
@Composable
internal fun rememberAccentColor(imageUrl: String): Color {
    val context = LocalPlatformContext.current
    val platform = LocalPlatformUi.current
    var sampled by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(imageUrl) {
        if (imageUrl.isEmpty()) return@LaunchedEffect
        val request = ImageRequest.Builder(context).data(imageUrl).size(160).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
        val image = result?.image ?: return@LaunchedEffect
        sampled = withContext(Dispatchers.Default) { platform.accentColor(image) }
    }
    val accent by animateColorAsState(sampled ?: MaterialTheme.colorScheme.primary, tween(600), label = "accent")
    return accent
}
