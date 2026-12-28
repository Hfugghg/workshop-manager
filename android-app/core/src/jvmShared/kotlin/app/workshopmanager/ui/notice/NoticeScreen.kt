package app.workshopmanager.ui.notice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.workshopmanager.i18n.t
import app.workshopmanager.ui.components.TopBar

/** Shown before anything else on first launch; agreeing unlocks once the end has been reached. */
@Composable
fun NoticeGate(onAccept: () -> Unit, onDecline: () -> Unit) {
    val scroll = rememberScrollState()
    var reachedEnd by rememberSaveable { mutableStateOf(false) }
    val atEnd by remember(scroll) {
        derivedStateOf { scroll.maxValue != Int.MAX_VALUE && scroll.value >= scroll.maxValue }
    }
    LaunchedEffect(atEnd) {
        if (atEnd) reachedEnd = true
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            // Long lines are hard to read, so wide windows leave margins.
            Modifier.statusBarsPadding().navigationBarsPadding().wrapContentWidth().widthIn(max = 760.dp),
        ) {
            Column(Modifier.weight(1f).verticalScroll(scroll)) {
                Spacer(Modifier.height(20.dp))
                NoticeBody()
                Spacer(Modifier.height(24.dp))
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                val size = Modifier.weight(1f).height(48.dp)
                val padding = PaddingValues(horizontal = 8.dp)
                OutlinedButton(onDecline, size, contentPadding = padding) { Text(t("不同意并退出"), maxLines = 1) }
                Button(onAccept, size, enabled = reachedEnd, contentPadding = padding) {
                    Text(if (reachedEnd) t("我已阅读并同意") else t("请阅读到底部"), maxLines = 1)
                }
            }
        }
    }
}

/** For reading again later. */
@Composable
fun NoticeScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopBar(t("使用须知"), onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            NoticeBody()
            Spacer(Modifier.height(24.dp))
        }
    }
}
