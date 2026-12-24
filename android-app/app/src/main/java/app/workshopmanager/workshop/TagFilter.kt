package app.workshopmanager.workshop

/** Tags the results must have and must not have. */
data class TagFilter(
    val include: Set<String> = emptySet(),
    val exclude: Set<String> = emptySet(),
) : java.io.Serializable {
    /** Applies the filter to an item that is already on the phone. */
    fun matches(tags: List<String>, sections: List<TagGroup>): Boolean {
        val present = tags.mapTo(HashSet()) { it.lowercase() }
        return includeGroups(sections).all { group -> group.any { it.lowercase() in present } } &&
            exclude.none { it.lowercase() in present }
    }

    val isEmpty get() = include.isEmpty() && exclude.isEmpty()
    val size get() = include.size + exclude.size

    /** Cycles a tag through: ignored, required, excluded. */
    fun cycle(tag: String) = when (tag) {
        in include -> TagFilter(include - tag, exclude + tag)
        in exclude -> TagFilter(include, exclude - tag)
        else -> TagFilter(include + tag, exclude)
    }

    fun remove(tag: String) = TagFilter(include - tag, exclude - tag)

    /**
     * Required tags as groups: a result needs one tag from every group. Tags from the same section
     * are alternatives; tags whose section is unknown are each required.
     */
    fun includeGroups(sections: List<TagGroup>): List<List<String>> =
        include.groupBy { tag ->
            val section = sections.indexOfFirst { group -> group.options.any { it.name == tag } }
            if (section < 0) tag else section
        }.values.toList()
}
