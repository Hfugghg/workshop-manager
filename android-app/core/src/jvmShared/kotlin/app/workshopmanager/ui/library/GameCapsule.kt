package app.workshopmanager.ui.library

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.steam.OwnedGame
import app.workshopmanager.ui.components.LocalWideLayout
import app.workshopmanager.ui.components.NetworkImage
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.ui.components.capsuleImage
import app.workshopmanager.ui.theme.AccentBrush

@Composable
internal fun GameCapsule(game: OwnedGame, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.bounceClick(onClick = onClick)) {
        val frame = if (selected) Modifier.border(3.dp, AccentBrush, shape) else Modifier
        NetworkImage(
            capsuleImage(game.appId),
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).then(frame).clip(shape),
            fallback = game.name,
        )
        Text(
            game.name,
            Modifier.padding(top = 6.dp, start = 2.dp),
            style = if (LocalWideLayout.current) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.labelMedium
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
