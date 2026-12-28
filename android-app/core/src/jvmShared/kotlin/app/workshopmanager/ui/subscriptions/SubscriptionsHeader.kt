package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.capsuleImage

/** The left edge of everything on this screen; icon buttons sit closer so their glyphs line up with it. */
internal val Edge = 16.dp
internal val ButtonEdge = 4.dp
private val BarHeight = 64.dp

/** The game being managed, with search, ordering and bulk management. */
@Composable
internal fun SubscriptionsTopBar(
    appId: Int,
    gameName: String,
    total: Int,
    sortChanged: Boolean,
    canManage: Boolean,
    onPickGame: () -> Unit,
    onSearch: () -> Unit,
    onConditions: () -> Unit,
    onManage: () -> Unit,
    onRefresh: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().height(BarHeight).padding(start = Edge, end = ButtonEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = onPickGame),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (appId != 0) {
                NetworkImage(
                    capsuleImage(appId),
                    Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                    fallback = gameName.take(1),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (appId == 0) t("选择游戏") else gameName,
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Rounded.ArrowDropDown, t("切换游戏"))
                }
                Text(
                    t("{0} 项订阅", total),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onSearch) { Icon(Icons.Rounded.Search, t("搜索")) }
        if (onRefresh != null) IconButton(onRefresh) { Icon(Icons.Rounded.Refresh, t("刷新")) }
        IconButton(onConditions) {
            Icon(
                Icons.AutoMirrored.Rounded.Sort, t("排序与条件"),
                tint = if (sortChanged) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(onManage, enabled = canManage) { Icon(Icons.Rounded.Checklist, t("批量管理")) }
    }
}

@Composable
internal fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(
        Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = ButtonEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("退出搜索")) }
        TextField(
            query,
            onQuery,
            Modifier.weight(1f).focusRequester(focus),
            placeholder = { Text(t("在订阅中搜索名称")) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton({ onQuery("") }) { Icon(Icons.Rounded.Close, t("清除")) }
                }
            },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun SelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(BarHeight).padding(horizontal = ButtonEdge),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClose) { Icon(Icons.Rounded.Close, t("退出多选")) }
        Text(t("已选 {0} 项", count), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        TextButton(onSelectAll) { Text(t("全选")) }
    }
}

/** Equal-width tabs; all of them stay, so that none moves when a count drops to zero. */
@Composable
internal fun StatusTabs(all: List<Subscription>, selected: SubscriptionFilter, onSelect: (SubscriptionFilter) -> Unit) {
    PrimaryTabRow(selected.ordinal, containerColor = Color.Transparent) {
        SubscriptionFilter.entries.forEach { filter ->
            Tab(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text(filter.label, maxLines = 1)
                        Text("${all.count(filter.matches)}", style = MaterialTheme.typography.labelSmall)
                    }
                },
            )
        }
    }
}
