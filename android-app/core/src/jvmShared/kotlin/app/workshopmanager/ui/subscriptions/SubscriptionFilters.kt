package app.workshopmanager.ui.subscriptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.sideScroll
import app.workshopmanager.ui.discover.FilterSheet
import app.workshopmanager.workshop.TagGroup

/** The tag sections filter and the bulk downloads, then whatever is currently narrowing the list. */
@Composable
internal fun SubscriptionToolbar(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    sectionsLoading: Boolean,
    all: List<Subscription>,
    shown: List<Subscription>,
    onDownload: (List<Subscription>) -> Unit,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val tags = criteria.tags
    // These act on what is listed, so a filter narrows them too.
    val missing = shown.filter { it.missing }
    val outdated = shown.filter { it.outdated && it.item.available }

    Row(
        Modifier.fillMaxWidth().padding(start = Edge, end = ButtonEdge, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = !tags.isEmpty,
            onClick = { sheetOpen = true },
            label = { Text(if (tags.isEmpty) t("标签筛选") else t("标签筛选 {0}", tags.size)) },
            leadingIcon = { Icon(Icons.Rounded.Tune, null) },
            shape = CircleShape,
        )
        Spacer(Modifier.weight(1f))
        if (outdated.isNotEmpty()) {
            TextButton({ onDownload(outdated) }) { Text(t("更新 {0}", outdated.size)) }
        }
        if (missing.isNotEmpty()) {
            TextButton({ onDownload(missing) }) {
                Icon(Icons.Rounded.Download, null)
                Text(" " + t("下载缺失 {0}", missing.size))
            }
        }
    }
    if (criteria.narrowed) AppliedFilters(criteria, onChange, groups, t("{0}/{1} 项", shown.size, all.size))

    if (sheetOpen) {
        val counts = remember(all) {
            all.flatMap { s -> s.item.tags.map { it.lowercase() }.distinct() }.groupingBy { it }.eachCount()
        }
        FilterSheet(
            tags, groups, sectionsLoading,
            onApply = { onChange(criteria.copy(tags = it)) },
            onDismiss = { sheetOpen = false },
            counts = counts,
        )
    }
}

@Composable
private fun AppliedFilters(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    groups: List<TagGroup>,
    result: String,
) {
    val labels = remember(groups) { tagLabels(groups) }
    val tags = criteria.tags
    Row(
        Modifier.fillMaxWidth().sideScroll().padding(horizontal = Edge),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(result, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        (tags.include + tags.exclude).forEach { tag ->
            val label = labels[tag.lowercase()] ?: tag
            Removable(if (tag in tags.exclude) t("排除 {0}", label) else label) {
                onChange(criteria.copy(tags = tags.remove(tag)))
            }
        }
        if (criteria.size != SizeRange.Any) {
            Removable(criteria.size.label) { onChange(criteria.copy(size = SizeRange.Any)) }
        }
        if (criteria.subscribed != Age.Any) {
            Removable(t("订阅于{0}", criteria.subscribed.label)) { onChange(criteria.copy(subscribed = Age.Any)) }
        }
        if (criteria.updated != Age.Any) {
            Removable(t("更新于{0}", criteria.updated.label)) { onChange(criteria.copy(updated = Age.Any)) }
        }
        if (criteria.vote != VoteFilter.Any) {
            Removable(criteria.vote.label) { onChange(criteria.copy(vote = VoteFilter.Any)) }
        }
        TextButton({ onChange(SubscriptionCriteria(sort = criteria.sort, reversed = criteria.reversed)) }) {
            Text(t("清除"))
        }
    }
}

@Composable
private fun Removable(label: String, onRemove: () -> Unit) {
    InputChip(
        selected = false,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Rounded.Close, t("移除")) },
        shape = CircleShape,
    )
}

/** Ordering and the conditions that are not tags; choices take effect at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConditionsSheet(
    criteria: SubscriptionCriteria,
    onChange: (SubscriptionCriteria) -> Unit,
    votesKnown: Boolean,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp),
        ) {
            Text(t("排序与条件"), style = MaterialTheme.typography.headlineSmall)
            Choices(t("排序"), SubscriptionSort.entries, criteria.sort, { it.label }) {
                onChange(criteria.copy(sort = it))
            }
            FilterChip(
                selected = criteria.reversed,
                onClick = { onChange(criteria.copy(reversed = !criteria.reversed)) },
                label = { Text(t("倒序")) },
                shape = CircleShape,
            )
            Choices(t("大小"), SizeRange.entries, criteria.size, { it.label }) { onChange(criteria.copy(size = it)) }
            Choices(t("订阅时间"), Age.entries, criteria.subscribed, { it.label }) {
                onChange(criteria.copy(subscribed = it))
            }
            Choices(t("更新时间"), Age.entries, criteria.updated, { it.label }) {
                onChange(criteria.copy(updated = it))
            }
            if (votesKnown) {
                Choices(t("我的投票"), VoteFilter.entries, criteria.vote, { it.label }) {
                    onChange(criteria.copy(vote = it))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Text(title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onPick(option) },
                label = { Text(label(option)) },
                shape = CircleShape,
            )
        }
    }
}
