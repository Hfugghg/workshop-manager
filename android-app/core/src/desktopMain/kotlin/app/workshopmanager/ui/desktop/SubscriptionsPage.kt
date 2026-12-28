package app.workshopmanager.ui.desktop

import androidx.compose.foundation.ContextMenuArea
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.BackHandler
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.THUMB_ROW
import app.workshopmanager.ui.components.thumbnailUrl
import app.workshopmanager.ui.components.formatBytes
import app.workshopmanager.ui.discover.tagGroups
import app.workshopmanager.ui.subscriptions.Age
import app.workshopmanager.ui.subscriptions.BulkDownloadDialog
import app.workshopmanager.ui.subscriptions.DeleteLocalDialog
import app.workshopmanager.ui.subscriptions.SizeRange
import app.workshopmanager.ui.subscriptions.Subscription
import app.workshopmanager.ui.subscriptions.SubscriptionActions
import app.workshopmanager.ui.subscriptions.SubscriptionCriteria
import app.workshopmanager.ui.subscriptions.SubscriptionFilter
import app.workshopmanager.ui.subscriptions.SubscriptionSort
import app.workshopmanager.ui.subscriptions.UnsubscribeDialog
import app.workshopmanager.ui.subscriptions.VoteFilter
import app.workshopmanager.ui.subscriptions.tagLabels
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.WorkshopItem
import java.io.File

/** Orange reads as "needs attention" on both themes; the theme has no role for it. */
internal val UpdateColor = Color(0xFFE09A2D)

private enum class Confirm { Unsubscribe, DeleteLocal }

/** Subscriptions as a list with tick boxes on the left and the focused item's details on the right. */
@Composable
internal fun SubscriptionsPage(
    store: AppStore,
    reveal: (File) -> Unit,
    onOpen: (WorkshopItem) -> Unit,
    onBrowse: (WorkshopItem) -> Unit,
    onPickGame: () -> Unit,
    onLogin: () -> Unit,
) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val state by store.subscriptions.state.collectAsStateWithLifecycle()
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    val platform = LocalPlatformUi.current
    val window = LocalWindowInfo.current
    val appId = settings.appId
    var criteria by rememberSaveable(appId) { mutableStateOf(SubscriptionCriteria()) }
    var selection by remember(appId) { mutableStateOf(emptySet<Long>()) }
    var focused by rememberSaveable(appId) { mutableStateOf<Long?>(null) }
    var anchor by remember(appId) { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf<Pair<Confirm, List<Subscription>>?>(null) }
    var bulk by remember { mutableStateOf<List<Subscription>?>(null) }
    val keyboard = remember { FocusRequester() }
    val list = rememberLazyListState()

    LaunchedEffect(appId, session.online) { store.subscriptions.load(appId) }

    val byId = tasks.associateBy { it.itemId }
    val all = if (state.appId == appId) state.items.map { Subscription(it, byId[it.id]) } else emptyList()
    val common = remember(state.items) {
        state.items.flatMap { it.tags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
    }
    val groups = tagGroups(feed.sections, common)
    val labels = remember(groups) { tagLabels(groups) }
    val now = System.currentTimeMillis() / 1000
    val shown = criteria.apply(all, feed.sections, state.votes.orEmpty(), now)
    // Hidden rows stay out of bulk actions, so nothing is changed that the user cannot see.
    val selected = shown.filter { it.item.id in selection }
    val detail = shown.find { it.item.id == focused }
    val actions = SubscriptionActions(store, platform, appId)

    fun toggle(id: Long) {
        selection = if (id in selection) selection - id else selection + id
        anchor = id
    }

    fun click(id: Long) {
        keyboard.requestFocus()
        val modifiers = window.keyboardModifiers
        val from = shown.indexOfFirst { it.item.id == anchor }
        when {
            modifiers.isShiftPressed && from >= 0 -> {
                val to = shown.indexOfFirst { it.item.id == id }
                selection = selection + shown.subList(minOf(from, to), maxOf(from, to) + 1).map { it.item.id }
            }
            modifiers.isCtrlPressed -> toggle(id)
            else -> anchor = id
        }
        focused = id
    }

    fun download(wanted: List<Subscription>) {
        val useful = actions.downloadable(wanted)
        if (useful.size > 1) bulk = useful else if (useful.isNotEmpty()) actions.enqueue(useful)
    }

    fun menu(subscription: Subscription): List<ContextMenuItem> {
        // A right click on a ticked row acts on everything ticked.
        val targets = if (subscription.item.id in selection) selected else listOf(subscription)
        return buildList {
            if (actions.downloadable(targets).isNotEmpty()) add(ContextMenuItem(t("下载或更新")) { download(targets) })
            if (targets.any { it.active }) add(ContextMenuItem(t("暂停下载")) { actions.pause(targets) })
            if (targets.size == 1 && subscription.item.available) {
                add(ContextMenuItem(t("查看详情")) { onOpen(subscription.item) })
                add(ContextMenuItem(t("浏览文件")) { onBrowse(subscription.item) })
            }
            add(ContextMenuItem(t("复制链接")) { actions.copyLinks(targets) })
            val local = targets.filter { it.task != null && !it.active }
            if (local.isNotEmpty()) add(ContextMenuItem(t("删除本地文件")) { confirm = Confirm.DeleteLocal to local })
            add(ContextMenuItem(t("取消订阅")) { confirm = Confirm.Unsubscribe to targets })
        }
    }

    BackHandler(selection.isNotEmpty()) { selection = emptySet() }

    Row(
        Modifier.fillMaxSize().focusRequester(keyboard).focusable().onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when {
                it.isCtrlPressed && it.key == Key.A -> selection = shown.map { s -> s.item.id }.toSet()
                it.key == Key.F5 -> store.subscriptions.load(appId, force = true)
                it.key == Key.Delete -> {
                    val targets = selected.ifEmpty { listOfNotNull(detail) }
                    if (targets.isNotEmpty()) confirm = Confirm.Unsubscribe to targets
                }
                else -> return@onKeyEvent false
            }
            true
        }
    ) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 24.dp, end = 12.dp, top = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("我的订阅"), Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
                if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                IconButton({ store.subscriptions.load(appId, force = true) }) { Icon(Icons.Rounded.Refresh, t("刷新")) }
            }
            Spacer(Modifier.size(8.dp))
            StatusTabs(all, criteria.status) { criteria = criteria.copy(status = it) }
            Spacer(Modifier.size(12.dp))
            Toolbar(criteria, { criteria = it }, groups, all, state.votes != null)
            Spacer(Modifier.size(8.dp))
            SelectionRow(
                shown = shown,
                selected = selected,
                removing = state.removing,
                onSelectAll = { on -> selection = if (on) shown.map { it.item.id }.toSet() else emptySet() },
                onDownloadAll = { download(shown) },
                downloadable = actions.downloadable(shown).size,
            ) {
                if (actions.downloadable(selected).isNotEmpty()) TextButton({ download(selected) }) { Text(t("下载")) }
                if (selected.any { it.active }) TextButton({ actions.pause(selected) }) { Text(t("暂停")) }
                TextButton({ actions.copyLinks(selected) }) { Text(t("复制链接")) }
                val local = selected.filter { it.task != null && !it.active }
                if (local.isNotEmpty()) TextButton({ confirm = Confirm.DeleteLocal to local }) { Text(t("删除本地")) }
                TextButton({ confirm = Confirm.Unsubscribe to selected }) {
                    Text(t("取消订阅"), color = MaterialTheme.colorScheme.error)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    Modifier.fillMaxSize().padding(end = 10.dp),
                    state = list,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(shown, key = { it.item.id }) { subscription ->
                        val id = subscription.item.id
                        ContextMenuArea(items = { menu(subscription) }) {
                            SubscriptionLine(
                                subscription,
                                tags = subscription.item.tags.take(3)
                                    .joinToString(" · ") { labels[it.lowercase()] ?: it },
                                ticked = id in selection,
                                focused = id == focused,
                                onTick = { toggle(id) },
                                onClick = { click(id) },
                            )
                        }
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
                            state.error != null -> EmptyState(
                                Icons.Rounded.BookmarkBorder, t("读取失败"), detail = state.error.orEmpty(),
                                action = t("重试"), onAction = { store.subscriptions.load(appId, force = true) },
                            )
                            state.loading -> Unit
                            all.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, t("这个游戏还没有订阅内容"))
                            shown.isEmpty() -> EmptyState(Icons.Rounded.BookmarkBorder, t("没有符合条件的订阅"))
                        }
                    }
                }
                VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
        }
        if (detail != null) {
            SubscriptionPanel(
                detail,
                directory = detail.task?.takeIf { it.status == DownloadStatus.Done }
                    ?.let { store.downloads.directory(it) },
                onClose = { focused = null },
                onDownload = { download(listOf(detail)) },
                onPause = { actions.pause(listOf(detail)) },
                onOpen = { onOpen(detail.item) },
                onBrowse = { onBrowse(detail.item) },
                onReveal = reveal,
                onCopyLink = { actions.copyLinks(listOf(detail)) },
                onDeleteLocal = { confirm = Confirm.DeleteLocal to listOf(detail) },
                onUnsubscribe = { confirm = Confirm.Unsubscribe to listOf(detail) },
            )
        }
    }

    bulk?.let { wanted -> BulkDownloadDialog(wanted, platform, { bulk = null }) { actions.enqueue(wanted) } }
    confirm?.let { (kind, targets) ->
        when (kind) {
            Confirm.Unsubscribe -> UnsubscribeDialog(targets.size, { confirm = null }) { alsoDelete ->
                selection = emptySet()
                actions.unsubscribe(targets, alsoDelete)
            }
            Confirm.DeleteLocal -> DeleteLocalDialog(targets.size, platform.deviceName, { confirm = null }) {
                selection = emptySet()
                actions.deleteLocal(targets)
            }
        }
    }
}

@Composable
private fun StatusTabs(
    all: List<Subscription>,
    selected: SubscriptionFilter,
    onSelect: (SubscriptionFilter) -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SubscriptionFilter.entries.forEach { filter ->
                val on = filter == selected
                Column(
                    Modifier.clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).clickable { onSelect(filter) }
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "${filter.label} ${all.count(filter.matches)}",
                        Modifier.padding(vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (on) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Box(
                        Modifier.size(width = 24.dp, height = 3.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun Toolbar(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    all: List<Subscription>,
    votesKnown: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(
            criteria.query,
            { onChange(criteria.copy(query = it)) },
            Modifier.weight(1f),
            placeholder = { Text(t("搜索订阅内容")) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
        TagMenu(criteria, onChange, groups, all)
        MoreFilters(criteria, onChange, votesKnown)
        MenuButton(
            if (criteria.reversed) t("{0}（倒序）", criteria.sort.label) else criteria.sort.label
        ) { close ->
            SubscriptionSort.entries.forEach { sort ->
                Choice(sort.label, sort == criteria.sort) {
                    onChange(criteria.copy(sort = sort))
                    close()
                }
            }
            HorizontalDivider()
            Choice(t("倒序"), criteria.reversed) {
                onChange(criteria.copy(reversed = !criteria.reversed))
                close()
            }
        }
    }
}

/** Stays open, so that several tags can be chosen; clicking one cycles include, exclude, off. */
@Composable
private fun TagMenu(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    all: List<Subscription>,
) {
    val counts = remember(all) {
        all.flatMap { s -> s.item.tags.map { it.lowercase() }.distinct() }.groupingBy { it }.eachCount()
    }
    val tags = criteria.tags
    MenuButton(if (tags.isEmpty) t("标签") else t("标签 {0}", tags.size)) {
        var any = false
        groups.forEach { group ->
            val options = group.options.filter {
                (counts[it.name.lowercase()] ?: 0) > 0 || it.name in tags.include || it.name in tags.exclude
            }
            if (options.isEmpty()) return@forEach
            any = true
            Text(
                group.title,
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            options.forEach { option ->
                val mark = when (option.name) {
                    in tags.include -> "✓ "
                    in tags.exclude -> t("✕ 排除") + " "
                    else -> ""
                }
                DropdownMenuItem(
                    text = { Text(t("{0}{1}（{2}）", mark, option.label, counts[option.name.lowercase()] ?: 0)) },
                    onClick = { onChange(criteria.copy(tags = tags.cycle(option.name))) },
                )
            }
        }
        if (!any) DropdownMenuItem(text = { Text(t("没有可用的标签")) }, onClick = {}, enabled = false)
    }
}

@Composable
private fun MoreFilters(criteria: SubscriptionCriteria, onChange: (SubscriptionCriteria) -> Unit, votesKnown: Boolean) {
    val active = listOf(
        criteria.size != SizeRange.Any, criteria.subscribed != Age.Any, criteria.updated != Age.Any,
        criteria.vote != VoteFilter.Any,
    ).count { it }
    MenuButton(if (active == 0) t("筛选") else t("筛选 {0}", active)) { close ->
        FilterSection(t("大小"), SizeRange.entries, criteria.size, { it.label }) { onChange(criteria.copy(size = it)) }
        FilterSection(t("订阅时间"), Age.entries, criteria.subscribed, { it.label }) {
            onChange(criteria.copy(subscribed = it))
        }
        FilterSection(t("更新时间"), Age.entries, criteria.updated, { it.label }) {
            onChange(criteria.copy(updated = it))
        }
        if (votesKnown) {
            FilterSection(t("我的投票"), VoteFilter.entries, criteria.vote, { it.label }) {
                onChange(criteria.copy(vote = it))
            }
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(t("清除全部筛选")) },
            enabled = criteria.narrowed,
            onClick = {
                onChange(SubscriptionCriteria(sort = criteria.sort, reversed = criteria.reversed))
                close()
            },
        )
    }
}

@Composable
private fun <T> FilterSection(title: String, options: List<T>, selected: T, label: (T) -> String, pick: (T) -> Unit) {
    Text(
        title,
        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
    options.forEach { option -> Choice(label(option), option == selected) { pick(option) } }
}

@Composable
private fun MenuButton(label: String, content: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ open = true }, shape = RoundedCornerShape(10.dp)) {
            Text(label)
            Icon(Icons.Rounded.ArrowDropDown, null)
        }
        DropdownMenu(open, { open = false }) { content { open = false } }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(if (selected) "✓ $label" else label) }, onClick = onClick)
}

/** A tick box for everything shown, followed by what can be done with the ticked rows. */
@Composable
private fun SelectionRow(
    shown: List<Subscription>,
    selected: List<Subscription>,
    removing: Int,
    onSelectAll: (Boolean) -> Unit,
    onDownloadAll: () -> Unit,
    downloadable: Int,
    actions: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(
                if (selected.isEmpty()) Color.Transparent else MaterialTheme.colorScheme.primaryContainer
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            shown.isNotEmpty() && selected.size == shown.size,
            onSelectAll,
            enabled = shown.isNotEmpty(),
        )
        val summary = if (selected.isEmpty()) {
            t("{0} 项 · {1}", shown.size, formatBytes(shown.sumOf { it.item.fileSize }))
        } else {
            t("已选 {0} 项 · {1}", selected.size, formatBytes(selected.sumOf { it.item.fileSize }))
        }
        Text(
            if (removing > 0) t("正在取消订阅，剩余 {0} 项…", removing) else summary,
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected.isNotEmpty()) {
            actions()
        } else if (downloadable > 0) {
            TextButton(onDownloadAll) { Text(t("下载缺失和更新（{0}）", downloadable)) }
        }
    }
}

@Composable
private fun SubscriptionLine(
    subscription: Subscription,
    tags: String,
    ticked: Boolean,
    focused: Boolean,
    onTick: () -> Unit,
    onClick: () -> Unit,
) {
    val item = subscription.item
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    focused -> MaterialTheme.colorScheme.surfaceContainerHigh
                    ticked -> MaterialTheme.colorScheme.surfaceContainer
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(ticked, { onTick() })
        NetworkImage(thumbnailUrl(item.previewUrl, THUMB_ROW), Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (tags.isNotEmpty()) {
                Text(
                    tags,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        val status = subscription.status()
        Text(status.first, Modifier.width(112.dp), style = MaterialTheme.typography.labelLarge, color = status.second)
        Text(
            if (item.available) formatBytes(item.fileSize) else "—",
            Modifier.width(88.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A short state with its colour; the symbol keeps it readable without the colour. */
@Composable
internal fun Subscription.status(): Pair<String, Color> {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val error = MaterialTheme.colorScheme.error
    if (!item.available) return t("✕ 已失效") to error
    val current = task
    return when (current?.status) {
        null, DownloadStatus.Cancelled -> t("○ 未下载") to muted
        DownloadStatus.Queued -> t("… 排队中") to muted
        DownloadStatus.Running -> t("↓ {0}%", (current.progress * 100).toInt()) to MaterialTheme.colorScheme.primary
        DownloadStatus.Paused -> t("‖ 已暂停") to muted
        DownloadStatus.Failed -> t("! 下载失败") to error
        DownloadStatus.Done -> if (outdated) {
            t("↑ 有更新") to UpdateColor
        } else {
            t("✓ 已下载") to MaterialTheme.colorScheme.secondary
        }
    }
}
