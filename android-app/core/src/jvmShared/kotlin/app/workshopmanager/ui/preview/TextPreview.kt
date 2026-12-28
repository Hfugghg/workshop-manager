package app.workshopmanager.ui.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import app.workshopmanager.i18n.t
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.Charset

private const val MAX_BYTES = 256 * 1024
private const val MAX_HIGHLIGHT_CHARS = 64 * 1024
private const val LINE_WIDTH = 2000

@Composable
internal fun TextPreview(file: File) {
    val lines by produceState(emptyList<AnnotatedString>(), file) {
        // The file may have been deleted or locked since it was listed; a failed read must not crash.
        value = runCatching { withContext(Dispatchers.Default) { render(file) } }
            .getOrElse { listOf(AnnotatedString(t("加载失败"))) }
    }
    MonospaceLines(lines)
}

private fun render(file: File): List<AnnotatedString> {
    val text = readText(file)
    val styled = if (text.length <= MAX_HIGHLIGHT_CHARS) highlight(text, file.extension) else AnnotatedString(text)
    val lines = mutableListOf<AnnotatedString>()
    var start = 0
    while (start <= text.length) {
        val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
        var from = start
        do {
            val to = minOf(from + LINE_WIDTH, end)
            lines += styled.subSequence(from, to)
            from = to
        } while (from < end)
        start = end + 1
    }
    if (file.length() > MAX_BYTES) lines += AnnotatedString(t("…… 文件过大，只显示前 256 KB"))
    return lines
}

private fun highlight(text: String, extension: String): AnnotatedString {
    val language = when (extension.lowercase()) {
        "js", "json" -> SyntaxLanguage.JAVASCRIPT
        "cs" -> SyntaxLanguage.CSHARP
        "py" -> SyntaxLanguage.PYTHON
        "sh" -> SyntaxLanguage.SHELL
        "hlsl", "glsl", "frag", "vert", "shader" -> SyntaxLanguage.CPP
        "lua" -> SyntaxLanguage.DEFAULT
        else -> return AnnotatedString(text)
    }
    val highlights = runCatching {
        Highlights.Builder().code(text).language(language).theme(SyntaxThemes.atom(darkMode = true)).build()
            .getHighlights()
    }.getOrDefault(emptyList())
    return buildAnnotatedString {
        append(text)
        highlights.forEach {
            val start = it.location.start.coerceIn(0, text.length)
            val end = it.location.end.coerceIn(start, text.length)
            when (it) {
                is ColorHighlight -> addStyle(SpanStyle(Color(0xFF000000L or it.rgb.toLong())), start, end)
                is BoldHighlight -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
            }
        }
    }
}

private fun readText(file: File): String {
    val bytes = file.inputStream().use { input ->
        val buffer = ByteArray(minOf(file.length(), MAX_BYTES.toLong()).toInt())
        var filled = 0
        while (filled < buffer.size) {
            val read = input.read(buffer, filled, buffer.size - filled)
            if (read < 0) break
            filled += read
        }
        buffer.copyOf(filled)
    }
    var text = decode(bytes)
    if (file.extension.equals("json", true) && file.length() <= MAX_BYTES) {
        runCatching {
            val pretty =
                if (text.trimStart().startsWith("[")) JSONArray(text).toString(2) else JSONObject(text).toString(2)
            text = pretty.replace("\\/", "/")
        }
    }
    return text.replace("\r", "")
}

private fun decode(bytes: ByteArray): String {
    val bom = bytes.take(2).map { it.toInt() and 0xFF }
    if (bom == listOf(0xFF, 0xFE) || bom == listOf(0xFE, 0xFF)) return String(bytes, Charsets.UTF_16)
    val utf8 = String(bytes, Charsets.UTF_8).removePrefix("\uFEFF")
    // Older Chinese mods are often GBK encoded.
    return if (utf8.count { it == '\uFFFD' } > 2) String(bytes, Charset.forName("GB18030")) else utf8
}
