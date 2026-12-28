package app.workshopmanager.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.MarkdownParser

/** The subset of Markdown release notes use; [parseMarkdown] turns a document into these blocks. */
internal sealed interface MdBlock {
    data class Heading(val level: Int, val content: List<MdInline>) : MdBlock
    data class Paragraph(val content: List<MdInline>) : MdBlock
    data class Code(val language: String, val text: String) : MdBlock
    data class Quote(val blocks: List<MdBlock>, val title: String? = null) : MdBlock
    data class ListBlock(val ordered: Boolean, val items: List<MdItem>) : MdBlock
    data class Table(val header: List<List<MdInline>>, val rows: List<List<List<MdInline>>>) : MdBlock
    data object Rule : MdBlock
}

internal data class MdItem(val marker: String, val checked: Boolean?, val blocks: List<MdBlock>)

internal sealed interface MdInline {
    data class Text(val text: String) : MdInline
    data class Strong(val children: List<MdInline>) : MdInline
    data class Emph(val children: List<MdInline>) : MdInline
    data class Strike(val children: List<MdInline>) : MdInline
    data class Code(val text: String) : MdInline
    data class Link(val url: String, val children: List<MdInline>) : MdInline
}

private val headingLevels = mapOf(
    MarkdownElementTypes.ATX_1 to 1,
    MarkdownElementTypes.ATX_2 to 2,
    MarkdownElementTypes.ATX_3 to 3,
    MarkdownElementTypes.ATX_4 to 4,
    MarkdownElementTypes.ATX_5 to 5,
    MarkdownElementTypes.ATX_6 to 6,
    MarkdownElementTypes.SETEXT_1 to 1,
    MarkdownElementTypes.SETEXT_2 to 2,
)

internal fun parseMarkdown(source: String): List<MdBlock> {
    val root = runCatching {
        MarkdownParser(GFMFlavourDescriptor(), false, CancellationToken.NonCancellable)
            .buildMarkdownTreeFromString(source as CharSequence)
    }.getOrNull() ?: return listOf(MdBlock.Paragraph(listOf(MdInline.Text(source))))

    // Reference links ([text][label]) point at definitions elsewhere in the document.
    val references = mutableMapOf<String, String>()
    root.children.forEach { node ->
        if (node.type != MarkdownElementTypes.LINK_DEFINITION) return@forEach
        val label = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_LABEL }
            ?.text(source)?.removeSurrounding("[", "]")?.trim()?.lowercase().orEmpty()
        val destination = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_DESTINATION }
            ?.text(source)?.trim()?.removeSurrounding("<", ">").orEmpty()
        if (label.isNotEmpty() && destination.isNotEmpty()) references[label] = destination
    }
    return root.children.mapNotNull { block(it, source, references) }
}

private fun ASTNode.text(source: String): String = source.substring(startOffset, endOffset)

private fun block(node: ASTNode, source: String, references: Map<String, String>): MdBlock? {
    val type = node.type
    headingLevels[type]?.let { level ->
        val content = node.children.firstOrNull {
            it.type == MarkdownTokenTypes.ATX_CONTENT || it.type == MarkdownTokenTypes.SETEXT_CONTENT
        }
        val inlines = if (content != null) {
            trimInlines(inlines(content, source, references))
        } else {
            trimInlines(listOf(MdInline.Text(node.text(source).trimStart('#', ' ', '\t', '\r', '\n'))))
        }
        return MdBlock.Heading(level, inlines)
    }
    return when (type) {
        MarkdownElementTypes.PARAGRAPH -> {
            val content = trimInlines(inlines(node, source, references))
            if (content.isEmpty()) null else MdBlock.Paragraph(content)
        }
        MarkdownElementTypes.CODE_FENCE -> {
            val language = node.children.firstOrNull { it.type == MarkdownTokenTypes.FENCE_LANG }
                ?.text(source)?.trim().orEmpty()
            val start = node.children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_START }?.endOffset
                ?: node.startOffset
            val end = node.children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_END }?.startOffset
                ?: node.endOffset
            val code = source.substring(start, end).trimStart('\r', '\n').trimEnd('\r', '\n')
            MdBlock.Code(language, code)
        }
        MarkdownElementTypes.CODE_BLOCK -> {
            val code = node.children.filter { it.type == MarkdownTokenTypes.CODE_LINE }
                .joinToString("\n") { it.text(source).removePrefix("    ") }
            MdBlock.Code("", code)
        }
        MarkdownElementTypes.BLOCK_QUOTE -> {
            val blocks = node.children.mapNotNull { block(it, source, references) }
            if (blocks.isEmpty()) null else MdBlock.Quote(blocks)
        }
        GFMElementTypes.ALERT -> {
            val title = node.children.firstOrNull { it.type == GFMTokenTypes.ALERT_TITLE }
                ?.text(source)?.trim()?.removePrefix("[!")?.removeSuffix("]")?.trim()
                ?.takeIf { it.isNotEmpty() }
            val blocks = node.children.mapNotNull { block(it, source, references) }
            if (blocks.isEmpty()) null else MdBlock.Quote(blocks, title)
        }
        MarkdownElementTypes.UNORDERED_LIST, MarkdownElementTypes.ORDERED_LIST -> {
            val ordered = type == MarkdownElementTypes.ORDERED_LIST
            val items = node.children.filter { it.type == MarkdownElementTypes.LIST_ITEM }
                .mapNotNull { listItem(it, source, references, ordered) }
            if (items.isEmpty()) null else MdBlock.ListBlock(ordered, items)
        }
        GFMElementTypes.TABLE -> {
            val header = node.children.firstOrNull { it.type == GFMElementTypes.HEADER }
                ?.children?.filter { it.type == GFMTokenTypes.CELL }
                ?.map { trimInlines(inlines(it, source, references)) }
                .orEmpty()
            val rows = node.children.filter { it.type == GFMElementTypes.ROW }.map { row ->
                row.children.filter { it.type == GFMTokenTypes.CELL }
                    .map { trimInlines(inlines(it, source, references)) }
            }
            if (header.isEmpty() && rows.isEmpty()) null else MdBlock.Table(header, rows)
        }
        MarkdownTokenTypes.HORIZONTAL_RULE -> MdBlock.Rule
        MarkdownElementTypes.HTML_BLOCK -> {
            val raw = node.text(source).trim()
            if (raw.isEmpty()) null else MdBlock.Paragraph(listOf(MdInline.Text(raw)))
        }
        else -> null
    }
}

private fun listItem(
    node: ASTNode,
    source: String,
    references: Map<String, String>,
    ordered: Boolean,
): MdItem? {
    val marker = if (ordered) {
        node.children.firstOrNull { it.type == MarkdownTokenTypes.LIST_NUMBER }?.text(source)?.trim() ?: "1."
    } else {
        "•"
    }
    val checked = node.children.firstOrNull { it.type == GFMTokenTypes.CHECK_BOX }
        ?.text(source)?.let { it.contains('x', ignoreCase = true) }
    val blocks = node.children.mapNotNull { block(it, source, references) }
    return if (blocks.isEmpty()) null else MdItem(marker, checked, blocks)
}

private class InlineListBuilder {
    private val items = mutableListOf<MdInline>()
    private val text = StringBuilder()

    fun append(value: String) {
        if (value.isNotEmpty()) text.append(value)
    }

    fun add(item: MdInline) {
        flush()
        items += item
    }

    fun finish(): List<MdInline> {
        flush()
        return items.toList()
    }

    private fun flush() {
        if (text.isNotEmpty()) {
            items += MdInline.Text(text.toString())
            text.clear()
        }
    }
}

private val linkTextMarkup = setOf(MarkdownTokenTypes.LBRACKET, MarkdownTokenTypes.RBRACKET)
private val emphasisMarkup = setOf(MarkdownTokenTypes.EMPH)
private val strikeMarkup = setOf(GFMTokenTypes.TILDE)
private val highlightMarkup = setOf(GFMTokenTypes.EQUALS)

private fun inlines(
    node: ASTNode,
    source: String,
    references: Map<String, String>,
    skip: Set<IElementType> = emptySet(),
): List<MdInline> {
    val builder = InlineListBuilder()
    node.children.forEach { collectInline(it, source, references, builder, skip) }
    return builder.finish()
}

private fun collectInline(
    node: ASTNode,
    source: String,
    references: Map<String, String>,
    out: InlineListBuilder,
    skip: Set<IElementType>,
) {
    val type = node.type
    when {
        type in skip -> Unit
        type == MarkdownTokenTypes.TEXT || type == MarkdownTokenTypes.WHITE_SPACE ->
            out.append(node.text(source))
        type == MarkdownTokenTypes.EOL || type == MarkdownTokenTypes.HARD_LINE_BREAK ->
            out.append("\n")
        type == MarkdownElementTypes.STRONG ->
            out.add(MdInline.Strong(inlines(node, source, references, emphasisMarkup)))
        type == MarkdownElementTypes.EMPH ->
            out.add(MdInline.Emph(inlines(node, source, references, emphasisMarkup)))
        type == GFMElementTypes.STRIKETHROUGH ->
            out.add(MdInline.Strike(inlines(node, source, references, strikeMarkup)))
        type == GFMElementTypes.HIGHLIGHT ->
            out.add(MdInline.Strong(inlines(node, source, references, highlightMarkup)))
        type == MarkdownElementTypes.CODE_SPAN ->
            out.add(MdInline.Code(codeSpan(node.text(source))))
        type == MarkdownElementTypes.INLINE_LINK ->
            out.add(inlineLink(node, source, references))
        type == MarkdownElementTypes.FULL_REFERENCE_LINK ||
            type == MarkdownElementTypes.SHORT_REFERENCE_LINK -> {
            val textNode = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT }
            val labelNode = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_LABEL } ?: textNode
            val key = labelNode?.text(source)?.removeSurrounding("[", "]")?.trim()?.lowercase().orEmpty()
            val children = textNode?.let { inlines(it, source, references, linkTextMarkup) }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(MdInline.Text(node.text(source)))
            val url = references[key]
            out.add(if (url != null) MdInline.Link(url, children) else MdInline.Text(node.text(source)))
        }
        type == MarkdownElementTypes.IMAGE -> {
            val inner = node.children.firstOrNull { it.type == MarkdownElementTypes.INLINE_LINK }
            val link = inner?.let { inlineLink(it, source, references) }
            if (link is MdInline.Link) {
                val alt = link.children.ifEmpty { listOf(MdInline.Text(link.url)) }
                out.add(MdInline.Link(link.url, alt))
            } else if (link != null) {
                out.add(link)
            }
        }
        type == GFMTokenTypes.GFM_AUTOLINK || type == MarkdownTokenTypes.AUTOLINK -> {
            val raw = node.text(source).trim()
            if (raw.isNotEmpty()) {
                val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                out.add(MdInline.Link(url, listOf(MdInline.Text(raw))))
            }
        }
        type == MarkdownTokenTypes.EMAIL_AUTOLINK -> {
            val raw = node.text(source).trim()
            if (raw.isNotEmpty()) out.add(MdInline.Link("mailto:$raw", listOf(MdInline.Text(raw))))
        }
        type == MarkdownTokenTypes.HTML_TAG -> Unit
        type == MarkdownTokenTypes.BLOCK_QUOTE -> Unit
        node.children.isEmpty() -> out.append(node.text(source))
        else -> node.children.forEach { collectInline(it, source, references, out, skip) }
    }
}

private fun inlineLink(node: ASTNode, source: String, references: Map<String, String>): MdInline {
    val textNode = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_TEXT }
    val destination = node.children.firstOrNull { it.type == MarkdownElementTypes.LINK_DESTINATION }
        ?.text(source)?.trim()?.removeSurrounding("<", ">").orEmpty()
    val children = textNode?.let { inlines(it, source, references, linkTextMarkup) }
        ?.takeIf { it.isNotEmpty() }
        ?: destination.takeIf { it.isNotEmpty() }?.let { listOf(MdInline.Text(it)) }
        ?: emptyList()
    return if (destination.isEmpty()) MdInline.Text(plainText(children)) else MdInline.Link(destination, children)
}

private fun codeSpan(raw: String): String {
    val trimmed = raw.trim('`')
    return if (trimmed.length >= 2 && trimmed.startsWith(' ') && trimmed.endsWith(' ') && trimmed.isNotBlank()) {
        trimmed.substring(1, trimmed.length - 1)
    } else {
        trimmed
    }
}

private fun plainText(items: List<MdInline>): String = buildString {
    fun appendAll(list: List<MdInline>) {
        list.forEach { item ->
            when (item) {
                is MdInline.Text -> append(item.text)
                is MdInline.Code -> append(item.text)
                is MdInline.Link -> appendAll(item.children)
                is MdInline.Strong -> appendAll(item.children)
                is MdInline.Emph -> appendAll(item.children)
                is MdInline.Strike -> appendAll(item.children)
            }
        }
    }
    appendAll(items)
}

private fun trimInlines(items: List<MdInline>): List<MdInline> {
    val result = items.toMutableList()
    while (result.isNotEmpty()) {
        val first = result.first()
        if (first is MdInline.Text) {
            val trimmed = first.text.trimStart()
            if (trimmed.isEmpty()) {
                result.removeAt(0)
                continue
            }
            if (trimmed != first.text) result[0] = MdInline.Text(trimmed)
        }
        break
    }
    while (result.isNotEmpty()) {
        val last = result.last()
        if (last is MdInline.Text) {
            val trimmed = last.text.trimEnd()
            if (trimmed.isEmpty()) {
                result.removeAt(result.lastIndex)
                continue
            }
            if (trimmed != last.text) result[result.lastIndex] = MdInline.Text(trimmed)
        }
        break
    }
    return result
}

private class MdStyles(
    val body: TextStyle,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val codeBackground: Color,
    val quoteBar: Color,
    val warning: Color,
)

@Composable
internal fun Markdown(source: String, modifier: Modifier = Modifier) {
    val blocks = remember(source) { parseMarkdown(source) }
    val colors = MaterialTheme.colorScheme
    val styles = MdStyles(
        body = MaterialTheme.typography.bodyMedium,
        text = colors.onSurface,
        muted = colors.onSurfaceVariant,
        accent = colors.primary,
        codeBackground = colors.surfaceVariant,
        quoteBar = colors.outlineVariant,
        warning = colors.error,
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { BlockView(it, styles) }
    }
}

@Composable
private fun BlockView(block: MdBlock, styles: MdStyles) {
    when (block) {
        is MdBlock.Heading -> {
            val style = when (block.level) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                3 -> MaterialTheme.typography.titleSmall
                else -> MaterialTheme.typography.labelLarge
            }
            Text(
                inlineText(block.content, styles, bold = block.level <= 2),
                Modifier.padding(top = if (block.level <= 2) 6.dp else 2.dp),
                style = style,
                color = styles.text,
            )
        }
        is MdBlock.Paragraph -> Text(
            inlineText(block.content, styles),
            style = styles.body,
            color = styles.muted,
        )
        is MdBlock.Code -> Text(
            block.text,
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(styles.codeBackground)
                .horizontalScroll(rememberScrollState())
                .padding(10.dp),
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = styles.text,
        )
        MdBlock.Rule -> HorizontalDivider(Modifier.padding(vertical = 4.dp), color = styles.quoteBar)
        is MdBlock.Quote -> {
            val alert = block.title
            val barColor = if (alert == "WARNING" || alert == "CAUTION") styles.warning else styles.accent
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 2.dp)) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(barColor))
                Column(
                    Modifier.weight(1f).padding(start = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (alert != null) {
                        Text(alert, style = MaterialTheme.typography.labelLarge, color = barColor)
                    }
                    block.blocks.forEach { BlockView(it, styles) }
                }
            }
        }
        is MdBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            block.items.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth()) {
                    val marker = when {
                        item.checked == true -> "☑"
                        item.checked == false -> "☐"
                        block.ordered -> item.marker.ifBlank { "${index + 1}." }
                        else -> "•"
                    }
                    Text(
                        marker,
                        Modifier.width(24.dp),
                        style = styles.body,
                        color = styles.muted,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item.blocks.forEach { BlockView(it, styles) }
                    }
                }
            }
        }
        is MdBlock.Table -> Column(Modifier.fillMaxWidth()) {
            val columns = maxOf(block.header.size, block.rows.maxOfOrNull { it.size } ?: 0)
            if (columns == 0) return@Column
            @Composable
            fun row(cells: List<List<MdInline>>, bold: Boolean) {
                Row(Modifier.fillMaxWidth()) {
                    for (column in 0 until columns) {
                        val cell = cells.getOrNull(column).orEmpty()
                        Text(
                            inlineText(cell, styles, bold = bold),
                            Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bold) styles.text else styles.muted,
                        )
                    }
                }
            }
            if (block.header.isNotEmpty()) {
                row(block.header, bold = true)
                HorizontalDivider(color = styles.quoteBar)
            }
            block.rows.forEach { row(it, bold = false) }
        }
    }
}

private fun inlineText(inlines: List<MdInline>, styles: MdStyles, bold: Boolean = false): AnnotatedString {
    val linkStyle = SpanStyle(color = styles.accent, textDecoration = TextDecoration.Underline)
    val codeStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        background = styles.codeBackground,
        color = styles.text,
    )
    return buildAnnotatedString {
        fun appendAll(list: List<MdInline>) {
            list.forEach { item ->
                when (item) {
                    is MdInline.Text -> append(item.text)
                    is MdInline.Strong -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendAll(item.children) }
                    is MdInline.Emph -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendAll(item.children) }
                    is MdInline.Strike -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        appendAll(item.children)
                    }
                    is MdInline.Code -> withStyle(codeStyle) { append(item.text) }
                    is MdInline.Link -> {
                        val url = item.url
                        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("mailto:")) {
                            withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) { appendAll(item.children) }
                        } else {
                            withStyle(linkStyle) { appendAll(item.children) }
                        }
                    }
                }
            }
        }
        if (bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendAll(inlines) }
        } else {
            appendAll(inlines)
        }
    }
}
