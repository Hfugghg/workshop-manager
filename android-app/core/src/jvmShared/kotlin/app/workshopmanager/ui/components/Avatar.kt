package app.workshopmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import app.workshopmanager.steam.SessionState

/** Steam draws frames this much larger than the picture they surround. */
private const val FRAME_SCALE = 1.22f

/** The account's picture inside its frame, or the first letter of [name] without one. */
@Composable
internal fun Avatar(
    session: SessionState,
    dataSaver: Boolean,
    name: String,
    size: Dp,
    letterStyle: TextStyle,
    letterColor: Color,
    background: Color,
) {
    // The space for a frame is always reserved so the layout does not move when one arrives.
    Box(Modifier.size(size * FRAME_SCALE), Alignment.Center) {
        Box(Modifier.size(size).clip(RoundedCornerShape(size / 10)).background(background), Alignment.Center) {
            Text(name.take(1).uppercase(), style = letterStyle, color = letterColor)
            val art = session.art
            art.avatarUrl?.let {
                AsyncImage(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
            // Drawn over the still, which stays visible while the animation downloads.
            if (!dataSaver) art.animatedAvatarUrl?.let {
                AsyncImage(it, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            }
        }
        val still: @Composable () -> Unit = {
            session.art.frameUrl?.let { AsyncImage(it, null, Modifier.matchParentSize()) }
        }
        val animated = session.art.animatedFrameUrl
        if (dataSaver || animated == null) still() else AnimatedPng(animated, Modifier.matchParentSize(), still)
    }
}
