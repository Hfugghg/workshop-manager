package app.workshopmanager.ui.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.download.DownloadStatus
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.LibraryLoadStatus
import app.workshopmanager.steam.OwnedGame
import app.workshopmanager.ui.components.EmptyState
import app.workshopmanager.ui.components.LocalWideLayout
import app.workshopmanager.ui.nav.LocalBarPadding
import app.workshopmanager.workshop.StoreGame
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch

/** Owned games, plus a search of the store for others; picking one opens its Workshop on the discover tab. */
@Composable
fun GamesScreen(store: AppStore, onOpenDownloads: (Int) -> Unit, onPick: (OwnedGame) -> Unit) {
    val games by store.session.library.games.collectAsStateWithLifecycle()
    val status by store.session.library.status.collectAsStateWithLifecycle()
    val loading = status is LibraryLoadStatus.Loading
    val settings by store.settings.collectAsStateWithLifecycle()
    val tasks by store.downloads.tasks.collectAsStateWithLifecycle()
    val downloadedCounts = remember(tasks) {
        tasks.asSequence()
            .filter { it.status == DownloadStatus.Done }
            .groupingBy { it.appId }
            .eachCount()
    }
    val wide = LocalWideLayout.current
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    var workshopOnly by rememberSaveable { mutableStateOf(true) }
    var localOnly by rememberSaveable { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<StoreGame>?>(null) }
    var searching by remember { mutableStateOf<Job?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val shown = remember(games, query, workshopOnly, localOnly, downloadedCounts) {
        games.filter {
            (!workshopOnly || it.hasWorkshop) &&
                (!localOnly || it.appId in downloadedCounts) &&
                (query.isBlank() || it.name.contains(query.trim(), true) || it.appId.toString() == query.trim())
        }
    }
    val summary = when {
        loading && shown.isNotEmpty() -> t("已显示 {0} 个游戏与应用，正在读取其余内容…", shown.size)
        status != null -> status?.message.orEmpty()
        else -> t("{0} 个游戏与应用 · {1} 个支持创意工坊", games.size, games.count { it.hasWorkshop })
    }

    fun searchStore() {
        if (query.isBlank()) return
        searching?.cancel()
        found = null
        searchError = null
        searching = scope.launch {
            try {
                found = store.gameSearch.search(query, settings.hideMature)
            } catch (e: TimeoutCancellationException) {
                searchError = t("请求超时")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                store.session.log.add("搜索游戏失败：$e")
                searchError = e.message ?: e.toString()
            }
            searching = null
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = if (wide && maxWidth >= maxHeight) GridCells.Adaptive(220.dp) else GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = LocalBarPadding.current + 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("游戏库"), Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
                        IconButton({ store.session.loadOwnedGames(true) }, enabled = !loading) {
                            Icon(Icons.Rounded.Refresh, t("刷新"))
                        }
                    }
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (loading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    val searchField: @Composable (Modifier) -> Unit = { modifier ->
                        GameSearchField(query, modifier, onQueryChange = {
                            query = it
                            searching?.cancel()
                            searching = null
                            found = null
                            searchError = null
                        }, onSearch = {
                            keyboard?.hide()
                            if (!localOnly) searchStore()
                        })
                    }
                    val filters: @Composable () -> Unit = {
                        GameFilters(
                            workshopOnly = workshopOnly,
                            localOnly = localOnly,
                            onToggleWorkshop = { workshopOnly = !workshopOnly },
                            onToggleLocal = { localOnly = !localOnly },
                            modifier = if (wide) Modifier.widthIn(max = 420.dp) else Modifier.fillMaxWidth(),
                        )
                    }
                    if (wide) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            searchField(Modifier.weight(1f))
                            filters()
                        }
                    } else {
                        searchField(Modifier.fillMaxWidth())
                        Spacer(Modifier.height(4.dp))
                        filters()
                    }
                }
            }
            items(shown, key = { it.appId }) { game ->
                GameCapsule(
                    game,
                    selected = game.appId == settings.appId,
                    downloadedCount = downloadedCounts[game.appId] ?: 0,
                    onOpenDownloads = { onOpenDownloads(game.appId) },
                    onClick = { onPick(game) },
                )
            }
            if (status == null && shown.isEmpty() && (query.isBlank() || localOnly)) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState(
                        Icons.Rounded.VideogameAsset,
                        when {
                            games.isEmpty() -> t("游戏库还是空的")
                            localOnly -> t("没有符合条件的已下载游戏")
                            else -> t("没有匹配的游戏")
                        },
                        detail = if (games.isEmpty()) t("登录后会自动读取你拥有的游戏") else "",
                    )
                }
            }
            if (query.isNotBlank() && !localOnly) {
                val owned = games.mapTo(HashSet()) { it.appId }
                val others = found?.filterNot { it.appId in owned }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        OutlinedButton(
                            {
                                keyboard?.hide()
                                searchStore()
                            },
                            Modifier.fillMaxWidth(),
                            enabled = searching == null,
                        ) {
                            Text(if (searching == null) t("在全部 Steam 游戏中搜索") else t("正在搜索…"))
                        }
                        val note = searchError ?: when {
                            others == null -> null
                            others.isEmpty() -> t("游戏库以外没有找到可浏览工坊的游戏")
                            else -> t("游戏库以外的游戏，下载可能会被 Steam 拒绝")
                        }
                        if (note != null) {
                            Text(
                                note,
                                Modifier.padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(others.orEmpty(), key = { "store-${it.appId}" }, span = { GridItemSpan(maxLineSpan) }) { game ->
                    StoreGameRow(game) { onPick(OwnedGame(game.appId, game.name, "game", true)) }
                }
            }
        }
    }
}

@Composable
private fun GameSearchField(query: String, modifier: Modifier, onQueryChange: (String) -> Unit, onSearch: () -> Unit) {
    TextField(
        query,
        onQueryChange,
        modifier,
        placeholder = { Text(t("按名称或 AppID 查找")) },
        leadingIcon = { Icon(Icons.Rounded.Search, null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun GameFilters(
    workshopOnly: Boolean,
    localOnly: Boolean,
    onToggleWorkshop: () -> Unit,
    onToggleLocal: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = workshopOnly,
            onClick = onToggleWorkshop,
            label = { Text(t("仅支持创意工坊"), maxLines = 1) },
            shape = CircleShape,
        )
        FilterChip(
            selected = localOnly,
            onClick = onToggleLocal,
            label = { Text(t("有本地内容"), maxLines = 1) },
            shape = CircleShape,
        )
    }
}
