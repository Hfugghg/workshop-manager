package app.workshopmanager.ui.me

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.workshopmanager.data.AppStore
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.LocalPlatformUi
import app.workshopmanager.ui.components.TopBar

@Composable
fun LogsScreen(store: AppStore, onBack: () -> Unit) {
    val lines by store.session.log.lines.collectAsStateWithLifecycle()
    val platform = LocalPlatformUi.current
    SelectionContainer {
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                TopBar(t("运行日志"), onBack) {
                    // Bug reports need the log somewhere other than a screenshot.
                    IconButton({ platform.copyText(t("运行日志"), lines.joinToString("\n")) }) {
                        Icon(Icons.Rounded.ContentCopy, t("复制日志"))
                    }
                }
            }
            items(lines.asReversed()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                    Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                }
            }
        }
    }
}
