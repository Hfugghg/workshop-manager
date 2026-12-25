package app.workshopmanager.ui.subscriptions

import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.LocalPlatformUi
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
    val platform = LocalPlatformUi.current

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

    val actions = SubscriptionActions(store, platform, appId)

    fun request(wanted: List<Subscription>) {
        if (wanted.size > 1) bulk = wanted else actions.enqueue(wanted)
    }

    fun download(subscriptions: List<Subscription>) = request(actions.downloadable(subscriptions))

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
                    actions.pause(selected)
                    finish()
                },
                onCopyLinks = { actions.copyLinks(selected) },
                onUnsubscribe = { confirm = Confirm.Unsubscribe },
                onDeleteLocal = { confirm = Confirm.DeleteLocal },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 92.dp),
            )
        }
    }

    bulk?.let { wanted -> BulkDownloadDialog(wanted, platform, { bulk = null }) { actions.enqueue(wanted) } }

    when (confirm) {
        Confirm.Unsubscribe -> {
            val targets = selected
            UnsubscribeDialog(targets.size, { confirm = null }) { alsoDelete ->
                finish()
                actions.unsubscribe(targets, alsoDelete)
            }
        }
        Confirm.DeleteLocal -> {
            val targets = selected.filter { it.task != null && !it.active }
            DeleteLocalDialog(targets.size, platform.deviceName, { confirm = null }) {
                finish()
                actions.deleteLocal(targets)
            }
        }
        null -> Unit
    }
}
