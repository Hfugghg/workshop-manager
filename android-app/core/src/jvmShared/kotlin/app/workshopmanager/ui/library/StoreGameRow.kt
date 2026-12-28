package app.workshopmanager.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.bounceClick
import app.workshopmanager.workshop.StoreGame

@Composable
internal fun StoreGameRow(game: StoreGame, onClick: () -> Unit) {
    Row(Modifier.bounceClick(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        LibraryArtwork(game.image, Modifier.width(120.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            GameTitle(game.name)
            Text(
                t("{0} 个工坊物品", game.items),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
