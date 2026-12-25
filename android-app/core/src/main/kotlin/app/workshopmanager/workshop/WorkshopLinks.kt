package app.workshopmanager.workshop

object WorkshopLinks {
    private val ITEM = Regex("""steamcommunity\.com/(?:sharedfiles|workshop)/filedetails/?\?(?:[^\s#]*&)?id=(\d+)""")

    fun url(itemId: Long) = "https://steamcommunity.com/sharedfiles/filedetails/?id=$itemId"

    /** Extracts the published file id from shared text containing a Workshop link, or from a bare id. */
    fun parseItemId(text: String): Long? {
        val trimmed = text.trim()
        return (ITEM.find(trimmed)?.groupValues?.get(1) ?: trimmed).toLongOrNull()?.takeIf { it > 0 }
    }
}
