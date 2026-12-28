package app.workshopmanager.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.bounceClick

/** Unknown states must not look like "not subscribed". */
internal enum class SubscriptionState { Offline, Checking, Failed, Subscribed, NotSubscribed }

@Composable
internal fun SubscribeButton(state: SubscriptionState, accent: Color, onClick: () -> Unit) {
    val subscribed = state == SubscriptionState.Subscribed
    val content = if (subscribed) accent else MaterialTheme.colorScheme.onSurface
    val enabled = state != SubscriptionState.Offline && state != SubscriptionState.Checking
    Column(
        Modifier.width(72.dp).height(56.dp)
            .bounceClick(enabled = enabled, onClick = onClick)
            .clip(CircleShape)
            .background(if (subscribed) accent.copy(alpha = 0.18f) else Color.Transparent),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state == SubscriptionState.Checking) {
            CircularProgressIndicator(Modifier.size(20.dp), color = content, strokeWidth = 2.dp)
        } else {
            val icon = when (state) {
                SubscriptionState.Subscribed -> Icons.Rounded.Bookmark
                SubscriptionState.Failed -> Icons.Rounded.Refresh
                SubscriptionState.Offline -> Icons.Rounded.CloudOff
                else -> Icons.Rounded.BookmarkBorder
            }
            Icon(icon, null, Modifier.size(22.dp), tint = content)
        }
        val label = when (state) {
            SubscriptionState.Offline -> t("未连接")
            SubscriptionState.Checking -> t("查询中")
            SubscriptionState.Failed -> t("重试")
            SubscriptionState.Subscribed -> t("已订阅")
            SubscriptionState.NotSubscribed -> t("订阅")
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = content)
    }
}
