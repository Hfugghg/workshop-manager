package app.workshopmanager.ui.notice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** The notice from assets/notice.md, typeset. */
@Composable
internal fun NoticeBody(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blocks = remember {
        parseNotice(context.assets.open("notice.md").bufferedReader().use { it.readText() })
    }
    val body = MaterialTheme.typography.bodyMedium
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
        blocks.forEach { block ->
            when (block) {
                is Block.Title -> Text(
                    block.text, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.headlineMedium,
                )
                is Block.Heading -> Text(
                    block.text, Modifier.padding(top = 20.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                )
                is Block.Paragraph -> Text(rich(block.text), Modifier.padding(top = 8.dp), style = body, color = muted)
                is Block.Item -> Row(Modifier.padding(top = 8.dp)) {
                    // A fixed column for the number gives every item the same hanging indent.
                    Text("${block.number}.", Modifier.width(24.dp), style = body, color = muted)
                    Column {
                        Text(rich(block.text), style = body, color = muted)
                        block.body.forEach {
                            Text(rich(it), Modifier.padding(top = 6.dp), style = body, color = muted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rich(text: String): AnnotatedString {
    val strong = SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    return buildAnnotatedString {
        text.split("**").forEachIndexed { index, part ->
            if (index % 2 == 1) withStyle(strong) { append(part) } else append(part)
        }
    }
}
