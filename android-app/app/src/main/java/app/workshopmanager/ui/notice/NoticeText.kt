package app.workshopmanager.ui.notice

/** One block of the notice; [bold] ranges are marked with `**` in the source. */
internal sealed interface Block {
    data class Title(val text: String) : Block
    data class Heading(val text: String) : Block
    data class Paragraph(val text: String) : Block

    /** A numbered item; [body] holds the indented lines that belong to it. */
    data class Item(val number: String, val text: String, val body: List<String> = emptyList()) : Block
}

private val NUMBERED = Regex("""^(\d+)\.\s+(.*)""")

/** Understands only what the notice uses: two heading levels, numbered items and paragraphs. */
internal fun parseNotice(source: String): List<Block> {
    val blocks = mutableListOf<Block>()
    for (line in source.lineSequence().filter { it.isNotBlank() }) {
        val numbered = NUMBERED.find(line)
        val last = blocks.lastOrNull()
        when {
            line.startsWith("## ") -> blocks += Block.Heading(line.removePrefix("## "))
            line.startsWith("# ") -> blocks += Block.Title(line.removePrefix("# "))
            numbered != null -> blocks += Block.Item(numbered.groupValues[1], numbered.groupValues[2])
            line.startsWith(" ") && last is Block.Item ->
                blocks[blocks.lastIndex] = last.copy(body = last.body + line.trim())
            else -> blocks += Block.Paragraph(line.trim())
        }
    }
    return blocks
}
