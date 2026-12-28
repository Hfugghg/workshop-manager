package app.workshopmanager.ui.author

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.workshopmanager.ui.discover.FilterSheet
import app.workshopmanager.ui.discover.tagGroups
import app.workshopmanager.workshop.TagFilter
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.data.AuthorController
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.ItemCard
import app.workshopmanager.ui.components.LocalWideLayout
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import app.workshopmanager.workshop.WorkshopItem

/** Everything an author has published that the account may see, one game at a time. */
@Composable
fun AuthorScreen(
    store: AppStore,
    controller: AuthorController,
    downloaded: Set<Long>,
    onBack: () -> Unit,
    onOpen: (WorkshopItem) -> Unit,
    onQuickDownload: (WorkshopItem) -> Unit,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val owned by store.session.library.games.collectAsStateWithLifecycle()
    val wide = LocalWideLayout.current
    val list = state.list
    val tagFilter = rememberAuthorFilter(store, controller, state)
    val items = remember(list.items, state.sort, state.reversed, tagFilter.filter, tagFilter.sections) {
        state.sort.sort(list.items.filter { tagFilter.filter.matches(it.tags, tagFilter.sections) }, state.reversed)
    }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(controller, session.online) {
        if (session.online) controller.start()
    }
    LaunchedEffect(controller) { controller.refreshMarks() }

    val homeName = owned.firstOrNull { it.appId == controller.homeAppId }?.name
    val gameChip: @Composable (Modifier) -> Unit = { modifier ->
        GameChip(state, controller.homeAppId, homeName, controller::select, modifier)
    }
    val sortChip: @Composable () -> Unit = {
        SortChip(state.sort, state.reversed, controller::sortBy, controller::reverse)
    }
    val filterButton: @Composable () -> Unit = { FilterButton(tagFilter.filter) { sheetOpen = true } }
    val notOwned = owned.isNotEmpty() && owned.none { it.appId == state.appId }

    Column(Modifier.fillMaxSize()) {
        val wideTools: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                gameChip(Modifier.widthIn(max = 260.dp))
                sortChip()
                filterButton()
            }
        }
        AuthorTopBar(state, onBack, wideTools.takeIf { wide })
        if (!wide) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Measured after the sort chip, so a long game name is what gets shortened.
                    gameChip(Modifier.weight(1f, fill = false))
                    sortChip()
                }
                Spacer(Modifier.width(8.dp))
                filterButton()
            }
        }
        if (notOwned) {
            Text(
                t("你的游戏库里没有这个游戏：可以浏览，但下载可能被 Steam 拒绝。"),
                Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        // Each game keeps its own scroll position.
        val grid = key(state.appId) { rememberLazyGridState() }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (wide) 240.dp else 150.dp),
            state = grid,
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, top = 8.dp, end = 14.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.id }) { item ->
                ItemCard(
                    item,
                    downloaded = item.id in downloaded,
                    onClick = { onOpen(item) },
                    onLongClick = { onQuickDownload(item) },
                    subscribed = item.id in state.subscribed,
                )
            }
            // No key: the grid would otherwise stay anchored to the spinner and open at the bottom.
            item(span = { GridItemSpan(maxLineSpan) }) {
                when {
                    list.error != null -> EmptyState(
                        Icons.Rounded.CloudOff, t("加载失败"), detail = list.error.orEmpty(),
                        action = t("重试"), onAction = controller::start,
                    )
                    list.loading -> Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        if (list.items.isNotEmpty()) {
                            Text(t("已加载 {0} 个", list.items.size), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    list.complete && items.isEmpty() && list.items.isNotEmpty() -> EmptyState(
                        Icons.Rounded.SearchOff, t("没有符合筛选的作品"),
                        action = t("清除筛选"), onAction = { tagFilter.apply(TagFilter()) },
                    )
                    list.complete && items.isEmpty() -> EmptyState(
                        Icons.Rounded.SearchOff, t("没有可见的作品"),
                        detail = t("作者可能设置了隐私，或作品被内容偏好、屏蔽标签过滤了"),
                    )
                    !list.complete && !session.online -> EmptyState(
                        Icons.Rounded.CloudOff, t("尚未连接到 Steam"), detail = session.messageText,
                    )
                }
            }
        }
    }

    if (sheetOpen) {
        // Counted over this author's items, so tags none of them carry are left out.
        val counts = list.items.flatMap { item -> item.tags.map { it.lowercase() }.distinct() }
            .groupingBy { it }.eachCount()
        val common = list.items.flatMap { it.tags }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.map { it.key }
        FilterSheet(
            tagFilter.filter,
            tagGroups(tagFilter.sections, common),
            tagFilter.loading,
            tagFilter.apply,
            { sheetOpen = false },
            counts,
        )
    }
}
