package app.workshopmanager.ui.discover

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.TagFilter
import app.workshopmanager.workshop.TagGroup
import app.workshopmanager.workshop.TagOption

/** A game's declared sections, or the given tags as a single section when it declares none. */
internal fun tagGroups(sections: List<TagGroup>, commonTags: List<String>): List<TagGroup> = sections.ifEmpty {
    listOf(TagGroup("常见标签", commonTags.map { TagOption(it, it) })).filter { it.options.isNotEmpty() }
}

/**
 * All of a game's tag sections; choices take effect together when applied. `counts`, keyed by
 * lowercase tag name, shows how many items of a local list carry each tag.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FilterSheet(
    filter: TagFilter,
    groups: List<TagGroup>,
    loading: Boolean,
    onApply: (TagFilter) -> Unit,
    onDismiss: () -> Unit,
    counts: Map<String, Int>? = null,
) {
    var draft by remember { mutableStateOf(filter) }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text(t("筛选"), style = MaterialTheme.typography.headlineSmall)
            Text(
                when {
                    loading -> t("正在读取这个游戏的分组标签…")
                    groups.isEmpty() -> t("这个游戏没有可用的标签")
                    else -> t("点一下包含，再点排除，第三下取消。同组任选其一，不同组同时满足。")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                groups.forEach { group ->
                    // For a local list, a tag nothing carries is only kept while it is chosen.
                    val options = group.options.filter {
                        counts == null || it.name.lowercase() in counts ||
                            it.name in draft.include || it.name in draft.exclude
                    }
                    if (options.isEmpty()) return@forEach
                    Text(t(group.title), Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { option ->
                            val count = counts?.let { it[option.name.lowercase()] ?: 0 }
                            TagChip(option, draft, count) { draft = draft.cycle(option.name) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.spacedBy(12.dp)) {
                OutlinedButton({ draft = TagFilter() }, Modifier.weight(1f), enabled = !draft.isEmpty) { Text(t("重置")) }
                Button(
                    {
                        if (draft != filter) onApply(draft)
                        onDismiss()
                    },
                    Modifier.weight(2f),
                ) {
                    Text(if (draft.isEmpty) t("应用") else t("应用 {0} 项", draft.size))
                }
            }
        }
    }
}

@Composable
internal fun TagChip(option: TagOption, filter: TagFilter, count: Int?, onClick: () -> Unit) {
    val excluded = option.name in filter.exclude
    val included = option.name in filter.include
    FilterChip(
        selected = included || excluded,
        onClick = onClick,
        label = {
            Text(
                if (count == null) t(option.label) else t("{0} {1}", t(option.label), count),
                textDecoration = if (excluded) TextDecoration.LineThrough else null,
            )
        },
        leadingIcon = if (included || excluded) {
            { Icon(if (excluded) Icons.Rounded.Block else Icons.Rounded.Check, t(if (excluded) "排除" else "包含")) }
        } else {
            null
        },
        colors = if (excluded) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
        shape = CircleShape,
    )
}
