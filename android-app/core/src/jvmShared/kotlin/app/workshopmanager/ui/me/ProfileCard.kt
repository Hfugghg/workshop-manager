package app.workshopmanager.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.workshopmanager.steam.SessionState
import app.workshopmanager.ui.theme.AccentBrush

@Composable
internal fun ProfileCard(session: SessionState, onLogin: () -> Unit, onLogout: () -> Unit) {
    val name = session.persona ?: session.account ?: if (session.active) "连接中" else "未登录"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(AccentBrush).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), Alignment.Center) {
            Text(name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
            Text(
                session.message.ifEmpty { "登录后浏览和下载创意工坊" },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
        FilledTonalButton(if (session.active) onLogout else onLogin) {
            Text(
                when {
                    session.active -> "退出"
                    session.replaced -> "重新连接"
                    else -> "登录"
                }
            )
        }
    }
}
