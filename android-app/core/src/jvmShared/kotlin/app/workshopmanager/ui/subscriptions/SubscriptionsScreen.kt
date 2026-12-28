package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.discover.tagGroups
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.ui.nav.barHeight
import app.workshopmanager.ui.nav.frosted
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import app.workshopmanager.workshop.WorkshopItem

private enum class Confirm { Unsubscribe, DeleteLocal }

/** Manages the account's subscriptions for the selected game. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    store: AppStore,
    onOpen: (WorkshopItem) -> Unit,
    onPickGame: () -> Unit,
    onLogin: () -> Unit,
    onSelecting: (Boolean) -> Unit,
) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val state by store.subscriptions.state.collectAsStateWithLifecycle()
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val appId = settings.appId
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    var criteria by rememberSaveable(appId) { mutableStateOf(SubscriptionCriteria()) }
    var searching by rememberSaveable(appId) { mutableStateOf(false) }
    var managing by rememberSaveable(appId) { mutableStateOf(false) }
    var selection by remember(appId) { mutableStateOf(emptySet<Long>()) }
    var conditions by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<Confirm, List<Subscription>>?>(null) }
    var bulk by remember { mutableStateOf<List<Subscription>?>(null) }
    val platform = LocalPlatformUi.current
    val haze = remember { HazeState() }

    LaunchedEffect(appId, session.online) { store.subscriptions.load(appId) }

    val byId = tasks.associateBy { it.itemId }
    val all = if (state.appId == appId) state.items.map { Subscription(it, byId[it.id]) } else emptyList()
    val common = remember(state.items) {
        state.items.flatMap { it.tags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
    }
    val groups = tagGroups(feed.sections, common)
    // A row only names what kind of item it is; games without such a group get the first two tags.
    val kinds = remember(groups) { tagLabels(groups.filter { it.singleChoice }) }
    val labels = remember(groups) { tagLabels(groups) }
    // A tag nearly every item carries tells the rows apart from nothing.
    val universal = remember(state.items) {
        state.items.flatMap { it.tags }.groupingBy { it.lowercase() }.eachCount()
            .filterValues { state.items.size > 4 && it * 10 >= state.items.size * 9 }.keys
    }
    fun type(item: WorkshopItem): String {
        val tags = item.tags.filterNot { it.lowercase() in universal }
        return tags.firstNotNullOfOrNull { kinds[it.lowercase()] }
            ?: tags.take(2).joinToString(" · ") { labels[it.lowercase()] ?: it }
    }

    val shown = criteria.apply(all, feed.sections, state.votes.orEmpty(), System.currentTimeMillis() / 1000)
    // Hidden rows stay out of bulk actions, so nothing is changed that the user cannot see.
    val selected = shown.filter { it.item.id in selection }
    val selecting = managing || selected.isNotEmpty()

    DisposableEffect(selecting) {
        onSelecting(selecting)
        onDispose { onSelecting(false) }
    }

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun finish() {
        managing = false
        selection = emptySet()
    }

    fun closeSearch() {
        searching = false
        criteria = criteria.copy(query = "")
    }

    val actions = SubscriptionActions(store, platform, appId)

    fun request(wanted: List<Subscription>) {
        if (wanted.size > 1) bulk = wanted else actions.enqueue(wanted)
    }

    fun download(subscriptions: List<Subscription>) = request(actions.downloadable(subscriptions))

    fun refresh() = store.subscriptions.load(appId, force = true)

    BackHandler(searching) { closeSearch() }
    BackHandler(selecting) { finish() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        when {
            selecting -> SelectionTopBar(
                selected.size,
                onClose = ::finish,
                onSelectAll = { selection = shown.map { it.item.id }.toSet() },
            )
            searching -> SearchBar(criteria.query, { criteria = criteria.copy(query = it) }, ::closeSearch)
            else -> SubscriptionsTopBar(
                appId, settings.appName, all.size,
                sortChanged = criteria.sort != SubscriptionSort.Default || criteria.reversed,
                canManage = shown.isNotEmpty(),
                onPickGame = onPickGame,
                onSearch = { searching = true },
                onConditions = { conditions = true },
                onManage = { managing = true },
                // Touch screens pull the list down instead.
                onRefresh = if (platform.canPullToRefresh) null else ({ refresh() }),
            )
        }
        StatusTabs(all, criteria.status) { criteria = criteria.copy(status = it) }
        SubscriptionToolbar(criteria, { criteria = it }, groups, feed.sectionsLoading, all, shown, ::download)
        if (state.removing > 0) {
            Text(t("正在取消订阅，剩余 {0} 项…", state.removing), Modifier.padding(horizontal = Edge, vertical = 4.dp))
        }

        val covered = if (selecting) barHeight() else LocalBarPadding.current
        val list: @Composable () -> Unit = {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = covered + 16.dp)) {
                items(shown, key = { it.item.id }) { subscription ->
                    val id = subscription.item.id
                    val one = listOf(subscription)
                    SubscriptionRow(
                        subscription,
                        type = type(subscription.item),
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
                        onDownload = { download(one) },
                        onPause = { actions.pause(one) },
                        menu = RowMenu(
                            onCopyLink = { actions.copyLinks(one) },
                            onRepair = { actions.enqueue(one) },
                            onDeleteLocal = { confirm = Confirm.DeleteLocal to one },
                            onUnsubscribe = { confirm = Confirm.Unsubscribe to one },
                        ),
                        modifier = Modifier.animateItem(),
                    )
                }
                item {
                    when {
                        appId == 0 -> EmptyState(
                            Icons.Rounded.BookmarkBorder, t("先选择一个游戏"), action = t("去游戏库"),
                            onAction = onPickGame,
                        )
                        !session.online && session.active ->
                            EmptyState(Icons.Rounded.BookmarkBorder, t("正在连接 Steam…"))
                        !session.online -> EmptyState(
                            Icons.Rounded.BookmarkBorder,
                            if (session.replaced) session.messageText else t("登录后管理订阅"),
                            action = if (session.replaced) t("重新连接") else t("登录"),
                            onAction = onLogin,
                        )
                        state.loading && all.isEmpty() ->
                            Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        state.error != null -> EmptyState(
                            Icons.Rounded.BookmarkBorder, t("读取失败"), detail = state.error.orEmpty(),
                            action = t("重试"), onAction = { refresh() },
                        )
                        all.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, t("这个游戏还没有订阅内容"))
                        shown.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, t("没有符合条件的订阅"))
                    }
                }
            }
        }
        Box(Modifier.weight(1f)) {
            Box(Modifier.fillMaxSize().hazeSource(haze).background(MaterialTheme.colorScheme.background)) {
                if (platform.canPullToRefresh) {
                    PullToRefreshBox(
                        isRefreshing = state.loading && all.isNotEmpty(),
                        onRefresh = { refresh() },
                        modifier = Modifier.fillMaxSize(),
                    ) { list() }
                } else {
                    list()
                }
            }
            if (selecting) {
                SelectionBar(
                    selected,
                    onInvert = {
                        managing = true
                        selection = shown.map { it.item.id }.filterNot { it in selection }.toSet()
                    },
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
                    onUnsubscribe = { confirm = Confirm.Unsubscribe to selected },
                    onDeleteLocal = {
                        confirm = Confirm.DeleteLocal to selected.filter { it.task != null && !it.active }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter).frosted(haze),
                )
            }
        }
    }

    if (conditions) {
        ConditionsSheet(criteria, { criteria = it }, state.votes != null) { conditions = false }
    }

    bulk?.let { wanted -> BulkDownloadDialog(wanted, platform, { bulk = null }) { actions.enqueue(wanted) } }

    confirm?.let { (kind, targets) ->
        when (kind) {
            Confirm.Unsubscribe -> UnsubscribeDialog(targets.size, { confirm = null }) { alsoDelete ->
                finish()
                actions.unsubscribe(targets, alsoDelete)
            }
            Confirm.DeleteLocal -> DeleteLocalDialog(targets.size, platform.deviceName, { confirm = null }) {
                finish()
                actions.deleteLocal(targets)
            }
        }
    }
}
