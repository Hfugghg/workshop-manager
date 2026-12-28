package app.workshopmanager.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import app.workshopmanager.ui.LocalPlatformUi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.ItemCard
import app.workshopmanager.ui.components.LocalWideLayout
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.ui.components.shimmer
import app.workshopmanager.workshop.WorkshopItem
import app.workshopmanager.workshop.WorkshopSource

private const val HERO_COUNT = 5

/** Pull to refresh only where there is touch: a mouse wheel reaching the top would trigger it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshContainer(onRefresh: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    if (LocalPlatformUi.current.canPullToRefresh) {
        PullToRefreshBox(isRefreshing = false, onRefresh, Modifier.fillMaxSize(), content = content)
    } else {
        Box(Modifier.fillMaxSize(), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    store: AppStore,
    downloaded: Set<Long>,
    onOpen: (WorkshopItem) -> Unit,
    onQuickDownload: (WorkshopItem) -> Unit,
    onPickGame: () -> Unit,
) {
    val feed by store.discover.feed.collectAsStateWithLifecycle()
    val settings by store.settings.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val grid = rememberLazyStaggeredGridState()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val wide = LocalWideLayout.current
    // The featured carousel presents the top of a workshop-wide ranking; wide windows show an even grid instead.
    val showHero = !wide && feed.source == WorkshopSource.Everyone &&
        feed.query.isEmpty() && feed.filter.isEmpty && feed.items.size > 8
    val rest = if (showHero) feed.items.drop(HERO_COUNT) else feed.items

    val nearEnd by remember {
        derivedStateOf {
            val last = grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= grid.layoutInfo.totalItemsCount - 8
        }
    }
    LaunchedEffect(nearEnd, feed.nextCursor, feed.loading) {
        if (nearEnd) store.discover.loadMore()
    }

    RefreshContainer(store.discover::refresh) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(if (wide) 260.dp else 150.dp),
            state = grid,
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = top + 12.dp, bottom = LocalBarPadding.current + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalItemSpacing = 12.dp,
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = StaggeredGridItemSpan.FullLine, key = "header") {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            GameSwitcher(settings.appId, settings.appName, session.online, session.messageText, onPickGame)
                        }
                        if (!LocalPlatformUi.current.canPullToRefresh && settings.appId != 0) {
                            IconButton(store.discover::refresh) { Icon(Icons.Rounded.Refresh, t("刷新")) }
                        }
                    }
                    if (settings.appId != 0) {
                        Spacer(Modifier.height(14.dp))
                        SearchBar(feed.query, store.discover::search)
                        Spacer(Modifier.height(10.dp))
                        FilterRows(
                            feed,
                            settings.blockedTags[settings.appId].orEmpty(),
                            onSort = store.discover::sortBy,
                            onTrendDays = store.discover::trendOver,
                            onSource = store.discover::browse,
                            onFilter = store.discover::filterBy,
                        )
                    }
                }
            }

            if (settings.appId == 0) {
                item(span = StaggeredGridItemSpan.FullLine, key = "pick") {
                    EmptyState(
                        Icons.Rounded.VideogameAsset, t("先选一个游戏"), detail = t("从你的游戏库里选择，浏览它的创意工坊"),
                        action = t("打开游戏库"), onAction = onPickGame,
                    )
                }
            }

            if (showHero) {
                item(span = StaggeredGridItemSpan.FullLine, key = "hero") {
                    HeroPager(t(feed.sort.label), feed.items.take(HERO_COUNT), onOpen)
                }
            }

            items(rest, key = { it.id }) { item ->
                // Varying the aspect ratio by id gives the staggered rhythm without layout jumps.
                ItemCard(
                    item,
                    downloaded = item.id in downloaded,
                    onClick = { onOpen(item) },
                    onLongClick = { onQuickDownload(item) },
                    aspect = if (!wide && item.id % 3 == 0L) 0.74f else 1f,
                )
            }

            if (settings.appId != 0 && feed.items.isEmpty() && (feed.loading || (!feed.loaded && session.active))) {
                items(8) { index ->
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(if (!wide && index % 3 == 0) 0.74f else 1f)
                            .clip(RoundedCornerShape(22.dp)).shimmer()
                    )
                }
            }

            item(span = StaggeredGridItemSpan.FullLine, key = "footer") {
                when {
                    feed.error != null -> EmptyState(
                        Icons.Rounded.CloudOff, t("加载失败"), detail = feed.error.orEmpty(),
                        action = t("重试"), onAction = store.discover::retry,
                    )
                    feed.loading && feed.items.isNotEmpty() ->
                        Box(Modifier.fillMaxWidth().padding(20.dp), Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(28.dp))
                        }
                    feed.loaded && !feed.loading && feed.items.isEmpty() ->
                        EmptyState(Icons.Rounded.SearchOff, t("没有找到内容"), detail = t("换个关键词、标签或游戏试试"))
                }
            }
        }
        // Scrim so scrolled content stays readable under the status bar.
        Box(
            Modifier.fillMaxWidth().height(top + 8.dp).background(
                Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, Color.Transparent))
            )
        )
    }
}
