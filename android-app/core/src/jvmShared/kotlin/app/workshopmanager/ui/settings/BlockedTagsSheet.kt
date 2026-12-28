package app.workshopmanager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.TagGroup

/** Picks the tags of the current game that browsing should always leave out. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BlockedTagsSheet(
    groups: List<TagGroup>,
    blocked: Set<String>,
    onChange: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp)) {
            Text(t("屏蔽标签"), style = MaterialTheme.typography.headlineSmall)
            Text(
                if (groups.isEmpty()) t("还没有读到这个游戏的标签，先去“发现”页加载一次") else t("浏览工坊时不显示带这些标签的物品"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            groups.forEach { group ->
                Text(group.title, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.options.forEach { option ->
                        val selected = option.name in blocked
                        FilterChip(
                            selected = selected,
                            onClick = { onChange(if (selected) blocked - option.name else blocked + option.name) },
                            label = { Text(option.label) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Block, t("已屏蔽")) }
                            } else {
                                null
                            },
                            shape = CircleShape,
                        )
                    }
                }
            }
        }
    }
}
