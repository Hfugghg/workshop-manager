package app.workshopmanager.ui.discover

import androidx.compose.animation.core.animateDpAsState
import app.workshopmanager.ui.components.sideScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.data.Feed
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.WorkshopSort
import app.workshopmanager.workshop.WorkshopSource

/** Sort order pills, the filter button and the tags currently applied. */
@Composable
internal fun FilterRows(
    feed: Feed,
    blocked: Set<String>,
    onSort: (WorkshopSort) -> Unit,
    onTrendDays: (Int) -> Unit,
    onSource: (WorkshopSource) -> Unit,
    onFilter: (TagFilter) -> Unit,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val labels = remember(feed.sections) {
        feed.sections.flatMap { it.options }.associate { it.name to it.label }
    }
    val everyone = feed.source == WorkshopSource.Everyone
    // Personal lists have their own fixed order, so the sort pills do not apply to them.
    if (everyone) {
        Row(
            Modifier.fillMaxWidth().sideScroll(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WorkshopSort.entries.forEach { sort ->
                SortPill(t(sort.label), feed.query.isEmpty() && feed.sort == sort) { onSort(sort) }
            }
        }
    }
    Row(
        Modifier.fillMaxWidth().sideScroll(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SourceChip(feed.source, onSource)
        if (everyone && feed.query.isEmpty() && feed.sort == WorkshopSort.Trend) {
            PeriodChip(feed.trendDays, onTrendDays)
        }
        FilterChip(
            selected = !feed.filter.isEmpty,
            onClick = { sheetOpen = true },
            label = { Text(if (feed.filter.isEmpty) t("筛选") else t("筛选 {0}", feed.filter.size)) },
            leadingIcon = { Icon(Icons.Rounded.Tune, null) },
            shape = CircleShape,
        )
        (feed.filter.include + feed.filter.exclude).forEach { tag ->
            val label = labels[tag]?.let { t(it) } ?: tag
            InputChip(
                selected = false,
                onClick = { onFilter(feed.filter.remove(tag)) },
                label = { Text(if (tag in feed.filter.exclude) t("排除 {0}", label) else label) },
                trailingIcon = { Icon(Icons.Rounded.Close, t("移除")) },
                shape = CircleShape,
            )
        }
    }
    if (sheetOpen) {
        // Blocked and unused tags would only give empty results; chosen ones stay so they can be cleared.
        val hidden = blocked + feed.unusedTags - feed.filter.include - feed.filter.exclude
        fun List<TagGroup>.offered() = map { group -> group.copy(options = group.options.filterNot { it.name in hidden }) }
            .filter { it.options.isNotEmpty() }
        val groups = tagGroups(feed.sections.offered(), feed.commonTags).offered()
        FilterSheet(feed.filter, groups, feed.sectionsLoading, onFilter, { sheetOpen = false })
    }
}

@Composable
private fun SortPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val padding by animateDpAsState(if (selected) 22.dp else 16.dp, label = "pill")
    Surface(
        modifier = Modifier.bounceClick(onClick = onClick),
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(label, Modifier.padding(horizontal = padding, vertical = 10.dp), style = MaterialTheme.typography.labelLarge)
    }
}
