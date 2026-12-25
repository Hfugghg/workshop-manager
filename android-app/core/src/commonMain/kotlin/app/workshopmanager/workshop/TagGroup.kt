package app.workshopmanager.workshop

/** `name` is what queries filter on; `label` is what the developer wants shown. */
data class TagOption(val name: String, val label: String)

/** One section of a game's Workshop filters. */
data class TagGroup(val title: String, val options: List<TagOption>, val singleChoice: Boolean = false)
