package app.workshopmanager.ui.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MarkdownTest {
    @Test
    fun parsesHeadingsListsLinksAndInlineStyles() {
        val blocks = parseMarkdown(
            """
            ## What's Changed

            * Fix **bold** thing by @x in https://github.com/a/b/pull/1
            * Add `code` and [link](https://example.com)
            """.trimIndent(),
        )
        assertEquals(2, blocks.size)
        val heading = assertIs<MdBlock.Heading>(blocks[0])
        assertEquals(2, heading.level)
        assertEquals("What's Changed", textOf(heading.content))

        val list = assertIs<MdBlock.ListBlock>(blocks[1])
        assertEquals(2, list.items.size)
        val first = list.items[0].blocks.single() as MdBlock.Paragraph
        assertTrue(first.content.any { it is MdInline.Strong && textOf(it.children) == "bold" })
        assertTrue(first.content.any { it is MdInline.Link && it.url == "https://github.com/a/b/pull/1" })

        val second = list.items[1].blocks.single() as MdBlock.Paragraph
        assertTrue(second.content.any { it is MdInline.Code && it.text == "code" })
        val link = second.content.filterIsInstance<MdInline.Link>().single()
        assertEquals("https://example.com", link.url)
        assertEquals("link", textOf(link.children))
    }

    @Test
    fun parsesCodeBlocksQuotesAlertsTablesAndRules() {
        val blocks = parseMarkdown(
            """
            > [!WARNING]
            > unsigned build

            ```
            val x = 1
            val y = 2
            ```

            | a | b |
            | - | - |
            | 1 | 2 |

            ---
            """.trimIndent(),
        )
        val quote = assertIs<MdBlock.Quote>(blocks[0])
        assertEquals("WARNING", quote.title)
        assertEquals("unsigned build", textOf((quote.blocks.single() as MdBlock.Paragraph).content))

        val code = assertIs<MdBlock.Code>(blocks[1])
        assertEquals("val x = 1\nval y = 2", code.text)

        val table = assertIs<MdBlock.Table>(blocks[2])
        assertEquals(listOf("a", "b"), table.header.map(::textOf))
        assertEquals(listOf(listOf("1", "2")), table.rows.map { row -> row.map(::textOf) })

        assertIs<MdBlock.Rule>(blocks[3])
    }

    @Test
    fun resolvesReferenceLinksAndCheckBoxes() {
        val blocks = parseMarkdown(
            """
            - [x] done
            - [ ] todo

            See [docs][d].

            [d]: https://example.com/docs
            """.trimIndent(),
        )
        val list = assertIs<MdBlock.ListBlock>(blocks[0])
        assertEquals(listOf(true, false), list.items.map { it.checked })

        val paragraph = assertIs<MdBlock.Paragraph>(blocks[1])
        val link = paragraph.content.filterIsInstance<MdInline.Link>().single()
        assertEquals("https://example.com/docs", link.url)
        assertEquals("docs", textOf(link.children))
    }

    private fun textOf(items: List<MdInline>): String = items.joinToString("") { item ->
        when (item) {
            is MdInline.Text -> item.text
            is MdInline.Code -> item.text
            is MdInline.Link -> textOf(item.children)
            is MdInline.Strong -> textOf(item.children)
            is MdInline.Emph -> textOf(item.children)
            is MdInline.Strike -> textOf(item.children)
        }
    }
}
