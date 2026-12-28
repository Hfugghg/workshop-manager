package app.workshopmanager.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.AppLanguage
import app.workshopmanager.i18n.t

/** Picks the UI language; an empty tag means "follow the system". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(
    current: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp)) {
            Text(t("语言"), style = MaterialTheme.typography.headlineSmall)
            Text(
                t("跟随系统时会使用设备语言；工坊标签由 Steam 按同一语言返回。"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            (listOf(AppLanguage.SYSTEM) + AppLanguage.entries.filterNot { it == AppLanguage.SYSTEM })
                .forEach { language ->
                    val label = if (language == AppLanguage.SYSTEM) {
                        t("跟随系统（{0}）", AppLanguage.system().nativeName)
                    } else {
                        language.nativeName
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            onPick(language.tag)
                            onDismiss()
                        }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, Modifier.weight(1f))
                        if (language.tag == current) Icon(Icons.Rounded.Check, t("已选择"))
                    }
                }
        }
    }
}
