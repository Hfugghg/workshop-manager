package app.workshopmanager.workshop

import org.json.JSONArray
import org.json.JSONObject

/**
 * Reads the filter sections a developer declared from the Workshop browse page. This is page data,
 * not a documented API, so callers must cope with it failing.
 */
internal object TagPageParser {
    private val SSR = Regex("""<script[^>]*id="valve-ssr-data"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)

    /** Sections that describe downloadable items, in order of preference. */
    private val SECTIONS = listOf("readytouse_tags", "mtx_tags", "merch_tags")

    fun parse(html: String): List<TagGroup> {
        val data = SSR.find(html)?.groupValues?.get(1) ?: error("页面里没有标签数据")
        val loaders = JSONObject(data).getJSONArray("loaderData")
        val declared = (0 until loaders.length()).firstNotNullOfOrNull { index ->
            find(JSONObject(loaders.getString(index)), "declaredTags")
        } ?: error("页面里没有标签数据")
        val section = SECTIONS.firstNotNullOfOrNull { key -> declared.optJSONArray(key)?.takeIf { it.length() > 0 } }
            ?: return emptyList()
        return section.objects().map { group ->
            // Unnamed sections come through blank or as an untranslated "#..." token.
            val title = group.optString("name").takeUnless { it.isBlank() || it.startsWith("#") } ?: "标签"
            val options = group.optJSONArray("tags")?.objects().orEmpty()
                .filterNot { it.optBoolean("admin_only") }
                .map { TagOption(it.getString("name"), it.optString("display_name").ifBlank { it.getString("name") }) }
                .distinctBy { it.name }
            TagGroup(title, options, singleChoice = group.optString("htmlelement") == "select")
        }.filter { it.options.isNotEmpty() }
    }

    private fun find(node: Any?, key: String): JSONObject? = when (node) {
        is JSONObject -> node.optJSONObject(key)
            ?: node.keys().asSequence().firstNotNullOfOrNull { find(node.opt(it), key) }
        is JSONArray -> (0 until node.length()).firstNotNullOfOrNull { find(node.opt(it), key) }
        else -> null
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
