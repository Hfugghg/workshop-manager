package app.workshopmanager.ui.preview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.runtime.Composable
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.EmptyState

/** Shown for formats the app cannot display, including files that turn out to be undecodable. */
@Composable
fun UnsupportedPreview(fileName: String) {
    val extension = fileName.substringAfterLast('.', "")
    val title = if (extension.isEmpty()) {
        t("应用内无法预览这种格式")
    } else {
        t("应用内无法预览 .{0} 格式", extension)
    }
    EmptyState(
        Icons.Rounded.VisibilityOff,
        title,
        detail = t("请点下方的“其他应用打开”，或用游戏本身、专门的工具查看。"),
    )
}
