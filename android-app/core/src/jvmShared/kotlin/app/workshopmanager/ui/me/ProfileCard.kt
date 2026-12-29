package app.workshopmanager.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import app.workshopmanager.steam.SessionState
import app.workshopmanager.steam.messageText
import app.workshopmanager.ui.components.Avatar
import app.workshopmanager.ui.theme.AccentBrush

@Composable
internal fun ProfileCard(session: SessionState, dataSaver: Boolean, onManageAccounts: () -> Unit) {
    val name = session.persona ?: session.account ?: if (session.active) t("连接中") else t("未登录")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AccentBrush)
            .clickable(onClickLabel = t("Steam 账号管理"), onClick = onManageAccounts)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            session,
            dataSaver,
            name,
            56.dp,
            MaterialTheme.typography.headlineMedium,
            Color.White,
            Color.White.copy(alpha = 0.22f),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
            Text(
                session.messageText.ifEmpty { t("登录后浏览和下载创意工坊") },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White)
    }
}
