package app.workshopmanager.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.workshopmanager.content.FileKind
import app.workshopmanager.ui.components.bounceClick
import coil3.compose.AsyncImage
import java.io.File

val FileKind.icon: ImageVector
    get() = when (this) {
        FileKind.Image -> Icons.Rounded.Image
        FileKind.Video -> Icons.Rounded.Movie
        FileKind.Audio -> Icons.Rounded.MusicNote
        FileKind.Text -> Icons.Rounded.Description
        FileKind.Web -> Icons.Rounded.Language
        FileKind.Archive -> Icons.Rounded.FolderZip
        FileKind.Other -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }

private val FileKind.tint: Color
    get() = when (this) {
        FileKind.Image -> Color(0xFF5EE6C5)
        FileKind.Video -> Color(0xFFFF8FB1)
        FileKind.Audio -> Color(0xFFFFC971)
        FileKind.Text -> Color(0xFF8FB8FF)
        FileKind.Web -> Color(0xFFB79CFF)
        FileKind.Archive -> Color(0xFFD9B38C)
        FileKind.Other -> Color(0xFFA8A6B8)
    }

@Composable
internal fun FolderRow(name: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    EntryRow(Icons.Rounded.Folder, MaterialTheme.colorScheme.primary, null, name, detail, onClick, modifier)
}

/** @param onDevice the file as stored locally, or null if it would have to be downloaded. */
@Composable
internal fun FileRow(
    kind: FileKind,
    name: String,
    detail: String,
    onDevice: File?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbnail = onDevice.takeIf { kind == FileKind.Image }
    EntryRow(kind.icon, kind.tint, thumbnail, name, detail, onClick, modifier)
}

@Composable
private fun EntryRow(
    icon: ImageVector,
    tint: Color,
    thumbnail: File?,
    name: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier.fillMaxWidth().bounceClick(onClick = onClick).clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.16f)),
            Alignment.Center,
        ) {
            Icon(icon, null, tint = tint)
            if (thumbnail != null) {
                AsyncImage(thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
