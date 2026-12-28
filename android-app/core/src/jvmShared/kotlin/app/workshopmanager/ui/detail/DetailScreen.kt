package app.workshopmanager.ui.detail

import app.workshopmanager.ui.author.AuthorRow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import app.workshopmanager.ui.components.LocalWideLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_CARD
import app.workshopmanager.ui.components.fullPreviewModel
import app.workshopmanager.ui.components.sharedPreview
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.workshop.WorkshopItem
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    store: AppStore,
    memory: DetailMemory,
    onBack: () -> Unit,
    onBrowse: (WorkshopItem) -> Unit,
    onAuthor: (authorId: Long, appId: Int) -> Unit,
    onImages: (ImageSet) -> Unit,
) {
    val platform = LocalPlatformUi.current
    val scope = rememberCoroutineScope()
    val session by store.session.state.collectAsStateWithLifecycle()
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    var item by memory::item
    var subscribed by memory::subscribed
    val id = item.id
    var busy by remember(id) { mutableStateOf(false) }
    var checkFailed by remember(id) { mutableStateOf(false) }
    var checkAttempt by remember(id) { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    val appId = if (item.appId > 0) item.appId else settings.appId
    val imageContext = LocalPlatformContext.current
    val preview = remember(item.previewUrl) {
        fullPreviewModel(SingletonImageLoader.get(imageContext).diskCache, item.previewUrl)
    }
    val thumbnail = thumbnailUrl(item.previewUrl, THUMB_CARD)
    val accent = rememberAccentColor(preview)
    val background = MaterialTheme.colorScheme.background

    suspend fun guard(fallback: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: TimeoutCancellationException) {
            store.message(t("请求超时"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            store.message(e.message ?: fallback)
        }
    }

    fun act(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                guard(t("操作失败"), block)
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(id, session.online) {
        if (!session.online || memory.detailsRead) return@LaunchedEffect
        guard(t("读取详情失败")) {
            val fresh = store.api.details(listOf(id)).firstOrNull()
            if (fresh == null) {
                store.message(t("找不到这个工坊物品"))
            } else {
                item = fresh.copy(previewUrl = fresh.previewUrl.ifEmpty { item.previewUrl })
                memory.detailsRead = true
            }
        }
    }

    // Only the file list, so that browsing opens at once.
    LaunchedEffect(item.id, item.timeUpdated, item.appId, session.online) {
        if (session.online && item.appId > 0) store.content.prepare(item.id, item.timeUpdated)
    }

    fun openImage(index: Int) {
        val urls = listOf(item.previewUrl) + item.screenshots
        onImages(ImageSet(urls.filter { it.isNotEmpty() }, if (item.previewUrl.isEmpty()) index - 1 else index))
    }

    // Independent of the details request; shared links only learn their appId from it.
    LaunchedEffect(id, item.appId, session.online, checkAttempt) {
        if (!session.online || item.appId <= 0 || subscribed != null) return@LaunchedEffect
        checkFailed = false
        guard(t("读取订阅状态失败")) { subscribed = store.api.isSubscribed(item.appId, id) }
        checkFailed = subscribed == null
    }

    Box(Modifier.fillMaxSize().background(background)) {
        val content: @Composable () -> Unit = {
            DetailContent(
                item,
                accent,
                onBrowse = { onBrowse(item) },
                onVote = { up ->
                    act {
                        store.api.vote(item.id, up)
                        store.subscriptions.invalidate()
                        store.message(if (up) t("已点赞") else t("已点踩"))
                    }
                },
                onScreenshot = { openImage(it + 1) },
                author = {
                    if (item.creator != 0L && appId > 0) {
                        AuthorRow(store, memory, item.creator, appId) { onAuthor(item.creator, appId) }
                    }
                },
            )
        }
        if (LocalWideLayout.current) {
            // Picture beside the text: a full-width square would fill the whole window.
            Row(Modifier.fillMaxSize().statusBarsPadding().padding(top = 68.dp)) {
                Box(
                    Modifier.weight(0.45f).fillMaxHeight().padding(start = 20.dp, bottom = 110.dp),
                    Alignment.TopCenter,
                ) {
                    NetworkImage(
                        preview,
                        Modifier.aspectRatio(1f).sharedPreview("preview-${item.id}", 22.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(enabled = item.previewUrl.isNotEmpty()) { openImage(0) },
                        placeholder = thumbnail,
                    )
                }
                Column(Modifier.weight(0.55f).fillMaxHeight().verticalScroll(scroll)) { content() }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer { translationY = scroll.value * 0.45f }) {
                    NetworkImage(
                        preview,
                        Modifier.fillMaxSize().sharedPreview("preview-${item.id}", 0.dp)
                            .clickable(enabled = item.previewUrl.isNotEmpty()) { openImage(0) },
                        placeholder = thumbnail,
                    )
                    Box(
                        Modifier.fillMaxSize()
                            .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to background))
                    )
                }
                content()
            }
        }

        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), Arrangement.SpaceBetween) {
            RoundButton(Icons.AutoMirrored.Rounded.ArrowBack, t("返回"), onBack)
            RoundButton(Icons.Rounded.Share, t("分享")) {
                val url = "https://steamcommunity.com/sharedfiles/filedetails/?id=${item.id}"
                platform.shareLink(url, item.title)?.let(store::message)
            }
        }

        val task = tasks.find { it.itemId == item.id }
        DetailActionBar(
            subscription = when {
                !session.online -> SubscriptionState.Offline
                busy -> SubscriptionState.Checking
                subscribed == true -> SubscriptionState.Subscribed
                subscribed == false -> SubscriptionState.NotSubscribed
                checkFailed -> SubscriptionState.Failed
                else -> SubscriptionState.Checking
            },
            task = task,
            latest = item.timeUpdated,
            accent = accent,
            onSubscriptionClick = {
                val current = subscribed
                if (current == null) {
                    checkAttempt++
                } else {
                    act {
                        store.api.setSubscribed(appId, item.id, !current)
                        subscribed = !current
                        store.subscriptions.invalidate()
                        store.message(if (current) t("已取消订阅") else t("已订阅"))
                    }
                }
            },
            onDownload = {
                when (task?.status) {
                    DownloadStatus.Running, DownloadStatus.Queued -> store.downloads.cancel(item.id)
                    else -> if (appId > 0) store.downloads.enqueue(item, appId) else store.message(t("详情还没加载完"))
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

@Composable
private fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(44.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape)) {
        Icon(icon, description, tint = Color.White)
    }
}
