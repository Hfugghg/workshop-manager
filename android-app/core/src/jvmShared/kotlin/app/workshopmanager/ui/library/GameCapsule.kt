package app.workshopmanager.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.steam.OwnedGame
import app.workshopmanager.ui.components.capsuleImage
import app.workshopmanager.ui.components.headerImage
import coil3.compose.AsyncImage

@Composable
internal fun GameCapsule(
    game: OwnedGame,
    selected: Boolean,
    downloadedCount: Int,
    onOpenDownloads: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) colors.secondaryContainer else colors.surface,
            contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
        ),
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        LibraryArtwork(
            capsuleImage(game.appId),
            Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp),
            fallbackUrl = headerImage(game.appId),
        )
        GameCardDetails(
            game.name, downloadedCount, onOpenDownloads,
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
internal fun LibraryArtwork(url: String, modifier: Modifier, fallbackUrl: String? = null) {
    if (url.isBlank()) return
    var useFallback by remember(url, fallbackUrl) { mutableStateOf(false) }
    val source = if (useFallback) fallbackUrl ?: return else url
    var ratio by remember(source) { mutableStateOf<Float?>(null) }
    var unavailable by remember(source) { mutableStateOf(false) }
    if (unavailable) return
    val size = ratio?.let { Modifier.aspectRatio(it) } ?: Modifier.heightIn(min = 64.dp)
    AsyncImage(
        model = source,
        contentDescription = null,
        modifier = modifier.then(size).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentScale = ContentScale.Fit,
        onSuccess = { state ->
            val image = state.result.image
            if (image.width > 0 && image.height > 0) ratio = image.width.toFloat() / image.height
        },
        onError = {
            if (!useFallback && fallbackUrl != null) useFallback = true else unavailable = true
        },
    )
}

@Composable
private fun GameCardDetails(name: String, downloadedCount: Int, onOpenDownloads: () -> Unit, modifier: Modifier) {
    Column(modifier) {
        GameTitle(name)
        if (downloadedCount > 0) {
            TextButton(
                onClick = onOpenDownloads,
                contentPadding = PaddingValues(horizontal = 0.dp),
            ) {
                Text(t("{0} 项已下载", downloadedCount), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
internal fun GameTitle(name: String) {
    Text(
        name,
        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        softWrap = false,
    )
}
