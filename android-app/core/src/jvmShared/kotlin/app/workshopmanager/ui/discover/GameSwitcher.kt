package app.workshopmanager.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.ui.components.headerImage

/** Discover header: connection state plus the game whose Workshop is shown. */
@Composable
internal fun GameSwitcher(appId: Int, name: String, online: Boolean, status: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).bounceClick(onClick = onClick)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape)
                        .background(if (online) Color(0xFF52E0CF) else Color(0xFFFFB454))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (online) t("创意工坊") else status,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name.ifEmpty { t("选择游戏") },
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Rounded.UnfoldMore, t("切换游戏"), tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (appId != 0) {
            Spacer(Modifier.width(12.dp))
            NetworkImage(
                headerImage(appId),
                Modifier.width(96.dp).height(45.dp).bounceClick(onClick = onClick).clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}
