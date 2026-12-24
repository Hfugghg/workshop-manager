package app.workshopmanager.workshop

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class TagPageParserTest {
    private fun page(declaredTags: JSONObject): String {
        val loader = JSONObject().put("page", JSONObject().put("declaredTags", declaredTags))
        val data = JSONObject().put("loaderData", JSONArray().put("{}").put(loader.toString()))
        return """<html><script type="application/json" id="valve-ssr-data">$data</script></html>"""
    }

    private fun tag(name: String, label: String = "", adminOnly: Boolean = false) =
        JSONObject().put("name", name).put("display_name", label).put("admin_only", adminOnly)

    private fun group(name: String, vararg tags: JSONObject) =
        JSONObject().put("name", name).put("tags", JSONArray(tags.toList()))

    @Test
    fun readsSectionsAndSkipsWhatPlayersCannotFilterOn() {
        val groups = JSONArray()
            .put(group("Category", tag("Map", "地图"), tag("Map"), tag("Hidden", adminOnly = true))
                .put("htmlelement", "select"))
            .put(group("#untranslated", tag("SciFi")))
            .put(group("Empty"))

        val parsed = TagPageParser.parse(page(JSONObject().put("readytouse_tags", groups)))

        assertEquals(
            listOf(
                TagGroup("Category", listOf(TagOption("Map", "地图")), singleChoice = true),
                TagGroup("标签", listOf(TagOption("SciFi", "SciFi"))),
            ),
            parsed,
        )
    }

    @Test
    fun fallsBackToTheNextSectionThatHasTags() {
        val declared = JSONObject()
            .put("readytouse_tags", JSONArray())
            .put("mtx_tags", JSONArray().put(group("Item", tag("Hat"))))

        assertEquals("Item", TagPageParser.parse(page(declared)).single().title)
        assertEquals(emptyList<TagGroup>(), TagPageParser.parse(page(JSONObject())))
    }

    @Test
    fun failsOnAPageWithoutTheData() {
        assertThrows(IllegalStateException::class.java) { TagPageParser.parse("<html></html>") }
    }
}
