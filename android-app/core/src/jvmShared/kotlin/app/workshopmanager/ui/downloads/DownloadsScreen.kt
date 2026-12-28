package app.workshopmanager.ui.downloads

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.download.DownloadTask
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.LocalWideLayout
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.workshop.WorkshopItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Running first, then the queue in the order it will be worked through. */
private val QUEUE_ORDER = listOf(
    DownloadStatus.Running, DownloadStatus.Queued, DownloadStatus.Paused,
    DownloadStatus.Failed, DownloadStatus.Cancelled,
)

/** The queue and the local library. */
@Composable
fun DownloadsScreen(
    store: AppStore,
    onOpen: (WorkshopItem) -> Unit,
    onBrowse: (WorkshopItem) -> Unit,
    requestedGameId: Int? = null,
    onRequestedGameHandled: () -> Unit = {},
) {
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val games by store.session.library.games.collectAsStateWithLifecycle()
    val waitingForWifi by store.downloads.waitingForWifi.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var gameFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    var updates by remember { mutableStateOf(emptyMap<Long, WorkshopItem>()) }
    var checking by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    var queueMenu by remember { mutableStateOf(false) }
    val queueScroll = rememberLazyListState()
    val libraryScroll = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val queue = tasks.filter { it.status != DownloadStatus.Done }.sortedBy { QUEUE_ORDER.indexOf(it.status) }
    val library = tasks.filter { it.status == DownloadStatus.Done }.reversed()
    val gameNames = remember(games) { games.associate { it.appId to it.name } }
    fun gameName(appId: Int) = gameNames[appId] ?: "AppID $appId"

    val libraryGames = remember(library, gameNames) {
        library.map { it.appId }.distinct().sortedBy { gameName(it).lowercase() }
    }
    val matchingLibrary = remember(library, gameFilter, query, gameNames) {
        val term = query.trim()
        library.filter { task ->
            (gameFilter == null || task.appId == gameFilter) &&
                (task.title.contains(term, ignoreCase = true) ||
                    gameName(task.appId).contains(term, ignoreCase = true) || task.itemId.toString() == term)
        }.groupBy { it.appId }
    }
    LaunchedEffect(requestedGameId) {
        if (requestedGameId != null) {
            tab = 1
            query = ""
            gameFilter = requestedGameId
            libraryScroll.requestScrollToItem(0)
            onRequestedGameHandled()
        }
    }

    fun checkUpdates() {
        if (checking) return
        checking = true
        scope.launch {
            // Leaving the screen cancels this scope; that is not a failed check.
            try {
                val fresh = library.map { it.itemId }.chunked(50).flatMap { store.api.details(it) }
                updates = fresh.filter { item ->
                    library.any { it.itemId == item.id && item.timeUpdated > it.timeUpdated }
                }.associateBy { it.id }
                store.message(
                    if (updates.isEmpty()) t("全部都是最新的") else t("{0} 个物品有更新", updates.size),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                store.message(e.message ?: t("检查更新失败"))
            } finally {
                checking = false
            }
        }
    }

    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text(t("清空下载队列？")) },
            text = {
                Text(t("队列中的任务会被取消，已经下载到{0}上的文件不会删除。", LocalPlatformUi.current.deviceName))
            },
            confirmButton = {
                TextButton({
                    clearing = false
                    store.downloads.clearQueue()
                }) { Text(t("清空")) }
            },
            dismissButton = { TextButton({ clearing = false }) { Text(t("返回")) } },
        )
    }

    @Composable
    fun DownloadEntry(task: DownloadTask, modifier: Modifier = Modifier) {
        val update = updates[task.itemId]
        TaskRow(
            task,
            hasUpdate = update != null && update.timeUpdated > task.timeUpdated,
            onOpen = { onOpen(WorkshopItem(task.itemId, task.appId, task.title, task.previewUrl)) },
            onCancel = { store.downloads.cancel(task.itemId) },
            onPause = { store.downloads.pause(task.itemId) },
            onRetry = { store.downloads.retry(task.itemId) },
            onUpdate = { update?.let { store.downloads.enqueue(it, task.appId) } },
            onDelete = { store.downloads.delete(task.itemId) },
            onBrowse = { onBrowse(WorkshopItem(task.itemId, task.appId, task.title, task.previewUrl)) },
            modifier = modifier,
        )
    }

    val waitReason = when {
        queue.isEmpty() -> null
        !session.online -> t("等待连接 · {0} 项", queue.size)
        store.session.licenses == null -> t("许可证尚未就绪")
        waitingForWifi -> t("等待 Wi-Fi · {0} 项", queue.size)
        else -> null
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("下载"), style = MaterialTheme.typography.headlineLarge)
                Text(
                    t("本地 {0} 项 · {1}", library.size, formatBytes(library.sumOf { it.size })),
                    Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            val tabWidth = if (LocalWideLayout.current) Modifier.widthIn(max = 360.dp) else Modifier
            SingleChoiceSegmentedButtonRow(tabWidth.fillMaxWidth()) {
                listOf(t("队列 {0}", queue.size), t("本地文件 {0}", library.size)).forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = tab == index,
                        onClick = { tab = index },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            HorizontalDivider()
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = if (tab == 0) queueScroll else libraryScroll,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = LocalBarPadding.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (tab == 0) {
                if (waitReason != null) {
                    item("queue-wait") {
                        Text(waitReason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (queue.isNotEmpty()) {
                    item("queue-actions") {
                        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                            if (queue.any { it.active }) {
                                TextButton(store.downloads::pauseAll) { Text(t("全部暂停"), maxLines = 1) }
                            }
                            if (queue.any { it.status == DownloadStatus.Paused }) {
                                TextButton(store.downloads::resumeAll) { Text(t("全部继续"), maxLines = 1) }
                            }
                            Box {
                                IconButton({ queueMenu = true }) { Icon(Icons.Rounded.MoreVert, t("更多")) }
                                DropdownMenu(queueMenu, { queueMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text(t("清空队列")) },
                                        onClick = {
                                            queueMenu = false
                                            clearing = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                items(queue, key = { "queue-${it.itemId}" }) { DownloadEntry(it, Modifier.animateItem()) }
                if (queue.isEmpty()) {
                    item("queue-empty") {
                        EmptyState(Icons.Rounded.CloudDownload, t("队列是空的"), detail = t("在发现页长按卡片即可快速下载"))
                    }
                }
            } else {
                if (library.isNotEmpty() || gameFilter != null) {
                    item("local-actions") {
                        LocalFileActions(
                            query = query,
                            onQuery = { query = it },
                            gameFilter = gameFilter,
                            gameOptions = libraryGames.map { it to gameName(it) },
                            gameLabel = gameFilter?.let(::gameName),
                            onGameFilter = { gameFilter = it },
                            onCheckUpdates = ::checkUpdates,
                            canCheckUpdates = !checking && library.isNotEmpty(),
                        )
                    }
                }
                matchingLibrary.forEach { (appId, files) ->
                    item("local-game-$appId") {
                        Text(
                            "${gameName(appId)} (${files.size})",
                            Modifier.padding(top = 6.dp, start = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(files, key = { "local-${it.itemId}" }) { DownloadEntry(it, Modifier.animateItem()) }
                }
                if (matchingLibrary.isEmpty()) {
                    item("local-empty") {
                        if (library.isEmpty() && gameFilter == null) {
                            EmptyState(Icons.Rounded.Inventory2, t("还没有下载内容"), detail = t("下载完成的物品会出现在这里"))
                        } else {
                            EmptyState(Icons.Rounded.Search, t("没有符合条件的本地文件"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalFileActions(
    query: String,
    onQuery: (String) -> Unit,
    gameFilter: Int?,
    gameOptions: List<Pair<Int, String>>,
    gameLabel: String?,
    onGameFilter: (Int?) -> Unit,
    onCheckUpdates: () -> Unit,
    canCheckUpdates: Boolean,
) {
    var showGames by remember { mutableStateOf(false) }
    val search: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(
            query,
            onQuery,
            modifier,
            placeholder = { Text(t("搜索本地文件")) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
        )
    }
    val filters: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            FilterChip(
                selected = gameFilter != null,
                onClick = { showGames = true },
                label = { Text(gameLabel ?: t("全部游戏"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
            DropdownMenu(showGames, { showGames = false }) {
                DropdownMenuItem(
                    text = { Text(t("全部游戏")) },
                    onClick = {
                        onGameFilter(null)
                        showGames = false
                    },
                )
                gameOptions.forEach { (appId, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            onGameFilter(appId)
                            showGames = false
                        },
                    )
                }
            }
        }
    }
    val updatesButton: @Composable () -> Unit = {
        TextButton(onCheckUpdates, enabled = canCheckUpdates) {
            Icon(Icons.Rounded.Refresh, null)
            Text(t("检查更新"), Modifier.padding(start = 6.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (LocalWideLayout.current) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            search(Modifier.weight(2f))
            filters(Modifier.weight(1f, fill = false))
            updatesButton()
        }
    } else {
        Column {
            search(Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                filters(Modifier.weight(1f, fill = false))
                updatesButton()
            }
        }
    }
}
