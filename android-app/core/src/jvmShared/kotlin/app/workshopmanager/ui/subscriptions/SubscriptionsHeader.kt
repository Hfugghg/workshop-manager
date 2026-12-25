package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.workshop.TagGroup

/** Title, game switcher, search, filters, sorting and the one-tap bulk downloads. */
@Composable
internal fun SubscriptionsHeader(
    gameName: String,
    all: List<Subscription>,
    shown: List<Subscription>,
    loading: Boolean,
    criteria: SubscriptionCriteria,
    onCriteria: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    sectionsLoading: Boolean,
    votesKnown: Boolean,
    managing: Boolean,
    onManage: () -> Unit,
    onRefresh: () -> Unit,
    onPickGame: () -> Unit,
    onDownload: (List<Subscription>) -> Unit,
) {
    var sorting by remember { mutableStateOf(false) }
    val query = criteria.query
    val sort = criteria.sort
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("订阅", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge)
            FilledTonalButton(onManage, enabled = managing || shown.isNotEmpty()) {
                Icon(if (managing) Icons.Rounded.Close else Icons.Rounded.Checklist, null)
                Text(if (managing) "  完成" else "  批量管理")
            }
            IconButton(onRefresh, enabled = !loading) { Icon(Icons.Rounded.Refresh, "刷新") }
            Box {
                IconButton({ sorting = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "排序") }
                DropdownMenu(sorting, { sorting = false }) {
                    SubscriptionSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label + if (option == sort) " ✓" else "") },
                            onClick = {
                                sorting = false
                                onCriteria(criteria.copy(sort = option))
                            },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("倒序" + if (criteria.reversed) " ✓" else "") },
                        onClick = {
                            sorting = false
                            onCriteria(criteria.copy(reversed = !criteria.reversed))
                        },
                    )
                }
            }
        }
        AssistChip(
            onClick = onPickGame,
            label = { Text(gameName) },
            trailingIcon = { Icon(Icons.Rounded.SwapHoriz, "切换游戏") },
        )
        OutlinedTextField(
            query,
            { onCriteria(criteria.copy(query = it)) },
            Modifier.fillMaxWidth(),
            placeholder = { Text("在订阅中搜索名称") },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton({ onCriteria(criteria.copy(query = "")) }) { Icon(Icons.Rounded.Close, "清除") }
                }
            },
            singleLine = true,
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SubscriptionFilter.entries.forEach { option ->
                val count = all.count(option.matches)
                if (option == SubscriptionFilter.All || count > 0 || option == criteria.status) {
                    FilterChip(
                        option == criteria.status,
                        { onCriteria(criteria.copy(status = option)) },
                        label = { Text("${option.label} $count") },
                    )
                }
            }
        }
        SubscriptionFilters(criteria, onCriteria, groups, sectionsLoading, all, votesKnown)
        if (criteria.narrowed) {
            Text("筛选出 ${shown.size} / ${all.size} 项", style = MaterialTheme.typography.bodySmall)
        }
        // These act on what is listed, so a filter narrows them too.
        val missing = shown.filter { it.missing }
        val outdated = shown.filter { it.outdated && it.item.available }
        if (missing.isNotEmpty() || outdated.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Row {
                if (missing.isNotEmpty()) {
                    Button({ onDownload(missing) }, Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Download, null)
                        Text("  下载缺失 ${missing.size}")
                    }
                }
                if (outdated.isNotEmpty()) {
                    if (missing.isNotEmpty()) Spacer(Modifier.width(8.dp))
                    FilledTonalButton({ onDownload(outdated) }, Modifier.weight(1f)) {
                        Icon(Icons.Rounded.SystemUpdateAlt, null)
                        Text("  全部更新 ${outdated.size}")
                    }
                }
            }
        }
    }
}
