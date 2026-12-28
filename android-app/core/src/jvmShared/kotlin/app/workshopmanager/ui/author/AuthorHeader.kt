package app.workshopmanager.ui.author

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.data.AuthorState
import app.workshopmanager.i18n.t
import app.workshopmanager.workshop.AuthorGame
import app.workshopmanager.workshop.AuthorSort

/** Back button and the author on one line; wide windows put [tools] on the same line. */
@Composable
internal fun AuthorTopBar(state: AuthorState, onBack: () -> Unit, tools: (@Composable () -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, top = 8.dp, end = 14.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("返回")) }
        AuthorAvatar(state.author, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                state.author?.name ?: t("读取中…"),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            state.games.firstOrNull { it.appId == state.appId }?.count?.let {
                Text(
                    t("{0} 个作品", it),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        tools?.invoke()
    }
}

/**
 * The games the author can be switched between, with [homeAppId] (where the page was opened from) first and
 * others only when something of theirs is visible. Nothing is shown when there is only one.
 */
@Composable
internal fun GameChip(
    state: AuthorState,
    homeAppId: Int,
    homeName: String?,
    onGame: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val home = state.games.firstOrNull { it.appId == homeAppId }
        ?: AuthorGame(homeAppId, homeName ?: t("当前游戏"))
    val others = state.games
        .filter { it.appId != homeAppId && (it.count ?: 0) > 0 }
        .sortedByDescending { it.count }
    if (others.isEmpty()) return
    val games = listOf(home) + others
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        FilterChip(
            selected = state.appId != homeAppId,
            onClick = { open = true },
            label = {
                Text(
                    games.firstOrNull { it.appId == state.appId }?.name ?: home.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
            shape = CircleShape,
        )
        DropdownMenu(open, { open = false }) {
            games.forEach { game ->
                DropdownMenuItem(
                    { Text(game.count?.let { t("{0} · {1}", game.name, it) } ?: game.name) },
                    { open = false; onGame(game.appId) },
                )
            }
        }
    }
}

/** The sort order; its arrow shows the direction, which the menu's last entry flips. */
@Composable
internal fun SortChip(sort: AuthorSort, reversed: Boolean, onSort: (AuthorSort) -> Unit, onReverse: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = false,
            onClick = { open = true },
            label = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(t(sort.label))
                    Icon(
                        if (reversed) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        t(if (reversed) "已倒序" else "默认顺序"),
                        Modifier.size(14.dp),
                    )
                }
            },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, null) },
            shape = CircleShape,
        )
        DropdownMenu(open, { open = false }) {
            AuthorSort.entries.forEach { option ->
                DropdownMenuItem({ Text(t(option.label)) }, { open = false; onSort(option) })
            }
            HorizontalDivider()
            DropdownMenuItem(
                { Text(t("倒序")) },
                { open = false; onReverse() },
                trailingIcon = { if (reversed) Icon(Icons.Rounded.Check, t("已开启")) },
            )
        }
    }
}
