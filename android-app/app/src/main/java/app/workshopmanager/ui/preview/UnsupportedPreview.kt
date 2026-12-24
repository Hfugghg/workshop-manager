package app.workshopmanager.ui.preview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import app.workshopmanager.ui.components.EmptyState

/** Shown for formats the app cannot display, including files that turn out to be undecodable. */
@Composable
internal fun UnsupportedPreview(fileName: String) {
    val extension = fileName.substringAfterLast('.', "")
    val format = if (extension.isEmpty()) "这种格式" else " .$extension 格式"
    EmptyState(
        Icons.Rounded.VisibilityOff,
        "应用内无法预览$format",
        detail = "请点下方的“其他应用打开”，或把文件传到电脑上，用游戏本身或专门的工具查看。",
    )
}
