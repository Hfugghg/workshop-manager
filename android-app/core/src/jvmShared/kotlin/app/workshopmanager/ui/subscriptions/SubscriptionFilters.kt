package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.ui.discover.FilterSheet
import app.workshopmanager.ui.discover.TagChip
import app.workshopmanager.workshop.TagGroup

/** Type tags up front, then every tag section and the size, date and vote filters. */
@Composable
internal fun SubscriptionFilters(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    sectionsLoading: Boolean,
    all: List<Subscription>,
    votesKnown: Boolean,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val counts = remember(all) {
        all.flatMap { s -> s.item.tags.map { it.lowercase() }.distinct() }.groupingBy { it }.eachCount()
    }
    val labels = remember(groups) { tagLabels(groups) }
    val tags = criteria.tags
    // Only one classification is up front, preferably one where an item has a single value.
    val main = groups.firstOrNull { it.singleChoice } ?: groups.firstOrNull()
    val quick = main?.options.orEmpty()
        .filter { (counts[it.name.lowercase()] ?: 0) > 0 || it.name in tags.include || it.name in tags.exclude }
        .sortedByDescending { counts[it.name.lowercase()] ?: 0 }

    ChipRow {
        quick.forEach { option ->
            TagChip(option, tags, counts[option.name.lowercase()] ?: 0) {
                onChange(criteria.copy(tags = tags.cycle(option.name)))
            }
        }
        val others = (tags.include + tags.exclude).filter { tag -> quick.none { it.name == tag } }
        FilterChip(
            selected = !tags.isEmpty,
            onClick = { sheetOpen = true },
            label = { Text(if (tags.isEmpty) "全部标签" else "标签 ${tags.size}") },
            leadingIcon = { Icon(Icons.Rounded.Tune, null) },
        )
        others.forEach { tag ->
            val label = labels[tag.lowercase()] ?: tag
            InputChip(
                selected = false,
                onClick = { onChange(criteria.copy(tags = tags.remove(tag))) },
                label = { Text(if (tag in tags.exclude) "排除 $label" else label) },
                trailingIcon = { Icon(Icons.Rounded.Close, "移除") },
            )
        }
        ChoiceChip("大小", SizeRange.entries, criteria.size, { it.label }) { onChange(criteria.copy(size = it)) }
        ChoiceChip("订阅时间", Age.entries, criteria.subscribed, { it.label }) {
            onChange(criteria.copy(subscribed = it))
        }
        ChoiceChip("更新时间", Age.entries, criteria.updated, { it.label }) {
            onChange(criteria.copy(updated = it))
        }
        if (votesKnown) {
            ChoiceChip("我的投票", VoteFilter.entries, criteria.vote, { it.label }) {
                onChange(criteria.copy(vote = it))
            }
        }
        if (criteria.narrowed) {
            InputChip(
                selected = false,
                onClick = { onChange(SubscriptionCriteria(sort = criteria.sort, reversed = criteria.reversed)) },
                label = { Text("清除筛选") },
            )
        }
    }
    if (sheetOpen) {
        FilterSheet(
            tags, groups, sectionsLoading,
            onApply = { onChange(criteria.copy(tags = it)) },
            onDismiss = { sheetOpen = false },
            counts = counts,
        )
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** A chip opening a single-choice menu; the first option means "do not filter". */
@Composable
private fun <T> ChoiceChip(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val active = selected != options.first()
    Box {
        FilterChip(
            selected = active,
            onClick = { open = true },
            label = { Text(if (active) label(selected) else title) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
        )
        DropdownMenu(open, { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option) + if (option == selected) " ✓" else "") },
                    onClick = {
                        open = false
                        onPick(option)
                    },
                )
            }
        }
    }
}
