package app.workshopmanager.ui.subscriptions

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Environment
import android.os.storage.StorageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.discover.tagGroups
import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopLinks

private enum class Confirm { Unsubscribe, DeleteLocal }

/** Manages the account's subscriptions for the selected game. */
@Composable
fun SubscriptionsScreen(
    store: AppStore,
    onOpen: (WorkshopItem) -> Unit,
    onPickGame: () -> Unit,
    onLogin: () -> Unit,
) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val state by store.subscriptions.state.collectAsStateWithLifecycle()
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val appId = settings.appId
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    var criteria by rememberSaveable(appId) { mutableStateOf(SubscriptionCriteria()) }
    var managing by rememberSaveable(appId) { mutableStateOf(false) }
    var selection by remember(appId) { mutableStateOf(emptySet<Long>()) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var bulk by remember { mutableStateOf<List<Subscription>?>(null) }
    val context = LocalContext.current

    LaunchedEffect(appId, session.online) { store.subscriptions.load(appId) }

    val byId = tasks.associateBy { it.itemId }
    val all = if (state.appId == appId) state.items.map { Subscription(it, byId[it.id]) } else emptyList()
    val common = remember(state.items) {
        state.items.flatMap { it.tags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
    }
    val groups = tagGroups(feed.sections, common)
    val labels = remember(groups) { tagLabels(groups) }
    val shown = criteria.apply(all, feed.sections, state.votes.orEmpty(), System.currentTimeMillis() / 1000)
    // Hidden rows stay out of bulk actions, so nothing is changed that the user cannot see.
    val selected = shown.filter { it.item.id in selection }
    val selecting = managing || selected.isNotEmpty()

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun finish() {
        managing = false
        selection = emptySet()
    }

    fun enqueue(subscriptions: List<Subscription>) {
        subscriptions.forEach { store.downloads.enqueue(it.item, appId) }
        store.message("已加入队列：${subscriptions.size} 项")
    }

    fun request(wanted: List<Subscription>) {
        // Several items can easily be gigabytes, so say how much before starting.
        if (wanted.size > 1) bulk = wanted else enqueue(wanted)
    }

    fun download(subscriptions: List<Subscription>) =
        request(subscriptions.filter { it.missing || (it.outdated && it.item.available) })

    fun copyLinks(subscriptions: List<Subscription>) {
        val links = subscriptions.joinToString("\n") { WorkshopLinks.url(it.item.id) }
        context.getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("工坊链接", links))
        store.message("已复制 ${subscriptions.size} 个链接")
    }

    BackHandler(selecting) { finish() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 14.dp, end = 14.dp, top = 12.dp, bottom = if (selecting) 290.dp else 128.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                SubscriptionsHeader(
                    gameName = if (appId == 0) "选择游戏" else settings.appName,
                    all = all,
                    shown = shown,
                    loading = state.loading,
                    criteria = criteria,
                    onCriteria = { criteria = it },
                    groups = groups,
                    sectionsLoading = feed.sectionsLoading,
                    votesKnown = state.votes != null,
                    managing = selecting,
                    onManage = { if (selecting) finish() else managing = true },
                    onRefresh = { store.subscriptions.load(appId, force = true) },
                    onPickGame = onPickGame,
                    onDownload = ::download,
                )
            }
            if (state.removing > 0) {
                item { Text("正在取消订阅，剩余 ${state.removing} 项…") }
            }
            items(shown, key = { it.item.id }) { subscription ->
                val id = subscription.item.id
                SubscriptionRow(
                    subscription,
                    tags = subscription.item.tags.joinToString(" · ") { labels[it.lowercase()] ?: it },
                    selecting = selecting,
                    selected = id in selection,
                    onClick = {
                        when {
                            selecting -> toggle(id)
                            subscription.item.available -> onOpen(subscription.item)
                            else -> toggle(id)
                        }
                    },
                    onLongClick = { toggle(id) },
                    onDownload = { download(listOf(subscription)) },
                    modifier = Modifier.animateItem(),
                )
            }
            item {
                when {
                    appId == 0 -> EmptyState(
                        Icons.Rounded.BookmarkBorder, "先选择一个游戏", action = "去游戏库", onAction = onPickGame,
                    )
                    !session.online && session.active -> EmptyState(Icons.Rounded.BookmarkBorder, "正在连接 Steam…")
                    !session.online -> EmptyState(
                        Icons.Rounded.BookmarkBorder, "登录后管理订阅", action = "登录", onAction = onLogin,
                    )
                    state.loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    state.error != null -> EmptyState(
                        Icons.Rounded.BookmarkBorder, "读取失败", detail = state.error.orEmpty(),
                        action = "重试", onAction = { store.subscriptions.load(appId, force = true) },
                    )
                    all.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, "这个游戏还没有订阅内容")
                    shown.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, "没有符合条件的订阅")
                }
            }
        }
        if (selecting) {
            SelectionBar(
                selected,
                onSelectAll = { selection = shown.map { it.item.id }.toSet() },
                onInvert = {
                    managing = true
                    selection = shown.map { it.item.id }.filterNot { it in selection }.toSet()
                },
                onClear = ::finish,
                onDownload = {
                    download(selected)
                    finish()
                },
                onRepair = {
                    request(selected.filter { it.repairable })
                    finish()
                },
                onPause = {
                    // Waiting items first, so that stopping the running one does not start the next.
                    selected.filter { it.active }.sortedBy { it.task?.status == DownloadStatus.Running }
                        .forEach { store.downloads.pause(it.item.id) }
                    finish()
                },
                onCopyLinks = { copyLinks(selected) },
                onUnsubscribe = { confirm = Confirm.Unsubscribe },
                onDeleteLocal = { confirm = Confirm.DeleteLocal },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
            )
        }
    }

    fun deleteLocal(ids: List<Long>) = ids.forEach { store.downloads.delete(it) }

    bulk?.let { wanted ->
        val size = wanted.sumOf { it.item.fileSize }
        // getAllocatableBytes includes cache the system can clear, unlike usableSpace.
        val free = remember {
            runCatching {
                val storage = context.getSystemService(StorageManager::class.java)
                storage.getAllocatableBytes(storage.getUuidForPath(Environment.getExternalStorageDirectory()))
            }.getOrDefault(0L)
        }
        AlertDialog(
            onDismissRequest = { bulk = null },
            title = { Text("下载 ${wanted.size} 项？") },
            text = {
                Text(
                    "共 ${formatBytes(size)}，手机剩余 ${formatBytes(free)}。" +
                        if (size > free) "空间不够放下全部内容。" else ""
                )
            },
            confirmButton = {
                TextButton({
                    bulk = null
                    enqueue(wanted)
                }) { Text("下载") }
            },
            dismissButton = { TextButton({ bulk = null }) { Text("返回") } },
        )
    }

    when (confirm) {
        Confirm.Unsubscribe -> {
            var alsoDelete by remember { mutableStateOf(false) }
            val targets = selected
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text("取消订阅 ${targets.size} 项？") },
                text = {
                    Column {
                        Text("会从你的 Steam 账号中移除订阅。")
                        Row(
                            Modifier.fillMaxWidth().clickable { alsoDelete = !alsoDelete },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(alsoDelete, { alsoDelete = it })
                            Text("同时删除本地文件")
                        }
                    }
                },
                confirmButton = {
                    TextButton({
                        confirm = null
                        finish()
                        store.subscriptions.unsubscribe(targets.map { it.item }) { removed, failed ->
                            if (alsoDelete) deleteLocal(removed.map { it.id })
                            store.message(
                                "已取消订阅 ${removed.size} 项" + if (failed > 0) "，$failed 项失败" else "",
                            )
                        }
                    }) { Text("取消订阅") }
                },
                dismissButton = { TextButton({ confirm = null }) { Text("返回") } },
            )
        }
        Confirm.DeleteLocal -> {
            val targets = selected.filter { it.task != null && !it.active }
            AlertDialog(
                onDismissRequest = { confirm = null },
                title = { Text("删除 ${targets.size} 项本地文件？") },
                text = { Text("只删除手机上的文件，Steam 订阅不受影响。") },
                confirmButton = {
                    TextButton({
                        confirm = null
                        finish()
                        deleteLocal(targets.map { it.item.id })
                    }) { Text("删除") }
                },
                dismissButton = { TextButton({ confirm = null }) { Text("返回") } },
            )
        }
        null -> Unit
    }
}
