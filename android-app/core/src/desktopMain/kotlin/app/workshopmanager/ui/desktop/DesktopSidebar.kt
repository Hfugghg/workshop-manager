package app.workshopmanager.ui.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.components.Avatar
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.capsuleImage
import app.workshopmanager.ui.nav.Tab

private val RowShape = RoundedCornerShape(10.dp)

/** The current game on top, the pages below it, the account at the bottom. */
@Composable
internal fun DesktopSidebar(
    store: AppStore,
    selected: Tab,
    pending: Int,
    onSelect: (Tab) -> Unit,
    onSettings: () -> Unit,
) {
    val settings by store.settings.collectAsStateWithLifecycle()
    val session by store.session.state.collectAsStateWithLifecycle()
    val subscriptions by store.subscriptions.state.collectAsStateWithLifecycle()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier.width(208.dp).fillMaxHeight().background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RowShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { onSelect(Tab.Games) }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (settings.appId != 0) {
                NetworkImage(
                    capsuleImage(settings.appId),
                    Modifier.size(width = 48.dp, height = 36.dp).clip(RoundedCornerShape(8.dp)),
                    fallback = settings.appName.take(1),
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(t("当前游戏"), style = MaterialTheme.typography.labelSmall, color = muted)
                Text(
                    if (settings.appId == 0) t("选择游戏") else settings.appName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Rounded.UnfoldMore, t("切换游戏"), Modifier.size(18.dp), tint = muted)
        }
        Spacer(Modifier.size(8.dp))
        Tab.entries.filter { it != Tab.Me }.forEach { tab ->
            val count = when {
                tab == Tab.Downloads && pending > 0 -> pending
                tab == Tab.Subscriptions && subscriptions.appId == settings.appId && subscriptions.items.isNotEmpty() ->
                    subscriptions.items.size
                else -> null
            }
            NavRow(tab.icon, tab.label, tab == selected, count?.toString()) { onSelect(tab) }
        }
        Spacer(Modifier.weight(1f))
        NavRow(Icons.Rounded.Settings, t("设置"), false, null, onSettings)
        Row(
            Modifier.fillMaxWidth().clip(RowShape)
                .background(
                    if (selected == Tab.Me) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                )
                .clickable { onSelect(Tab.Me) }.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val name = session.persona ?: session.account
            Avatar(
                session,
                settings.dataSaver,
                name ?: "?",
                36.dp,
                MaterialTheme.typography.titleMedium,
                muted,
                MaterialTheme.colorScheme.surfaceContainerHigh,
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name ?: t("未登录"),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (session.online) t("● 在线") else session.messageText.ifEmpty { t("○ 离线") },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (session.online) MaterialTheme.colorScheme.secondary else muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, label: String, selected: Boolean, count: String?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val color = if (selected) {
        colors.onPrimaryContainer
    } else {
        colors.onSurface
    }
    Row(
        Modifier.fillMaxWidth().clip(RowShape)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Spacer(Modifier.width(10.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = color)
        if (count != null) Text(count, style = MaterialTheme.typography.labelMedium, color = color)
    }
}
