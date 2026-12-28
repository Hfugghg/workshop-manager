package app.workshopmanager.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.fullPreviewModel
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import kotlinx.coroutines.launch

/** An item's pictures and the one to start with. */
class ImageSet(val urls: List<String>, val index: Int)

/** Full-window pictures: zoom each one, page between them. */
@Composable
internal fun ImageViewer(images: ImageSet, onClose: () -> Unit) {
    val platform = LocalPlatformUi.current
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(images.index) { images.urls.size }
    BackHandler(onBack = onClose)

    fun turn(by: Int) {
        scope.launch { pager.animateScrollToPage(pager.currentPage + by) }
    }

    // The click handler keeps touches from reaching the page underneath.
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
            val url = images.urls[page]
            val model = remember(url) { fullPreviewModel(SingletonImageLoader.get(context).diskCache, url) }
            var failed by remember(url) { mutableStateOf(false) }
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                if (failed) {
                    Text(t("图片加载失败"), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                } else {
                    platform.ZoomableImage(model, t("图片 {0}", page + 1)) { failed = true }
                }
            }
        }
        ViewerButton(Icons.Rounded.Close, t("关闭"), Modifier.align(Alignment.TopStart), onClose)
        if (images.urls.size > 1) {
            Text(
                "${pager.currentPage + 1} / ${images.urls.size}",
                Modifier.align(Alignment.TopCenter).padding(22.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
            // A mouse cannot swipe, so there are buttons too.
            if (pager.currentPage > 0) {
                ViewerButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, t("上一张"), Modifier.align(Alignment.CenterStart)) {
                    turn(-1)
                }
            }
            if (pager.currentPage < images.urls.lastIndex) {
                ViewerButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, t("下一张"), Modifier.align(Alignment.CenterEnd)) {
                    turn(1)
                }
            }
        }
    }
}

@Composable
private fun ViewerButton(icon: ImageVector, description: String, modifier: Modifier, onClick: () -> Unit) {
    IconButton(onClick, modifier.padding(12.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape)) {
        Icon(icon, description, tint = Color.White)
    }
}
