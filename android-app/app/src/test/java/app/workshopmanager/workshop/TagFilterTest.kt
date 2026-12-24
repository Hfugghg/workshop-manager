package app.workshopmanager.workshop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TagFilterTest {
    @Test
    fun cycleGoesFromRequiredToExcludedToIgnored() {
        val required = TagFilter().cycle("SciFi")
        val excluded = required.cycle("SciFi")

        assertEquals(TagFilter(include = setOf("SciFi")), required)
        assertEquals(TagFilter(exclude = setOf("SciFi")), excluded)
        assertTrue(excluded.cycle("SciFi").isEmpty)
    }

    @Test
    fun tagsOfOneSectionAreAlternativesAndUnknownTagsAreAllRequired() {
        val sections = listOf(
            TagGroup("类型", listOf(TagOption("Map", "地图"), TagOption("Skin", "皮肤"))),
            TagGroup("题材", listOf(TagOption("SciFi", "科幻"))),
        )
        val filter = TagFilter(include = linkedSetOf("Map", "SciFi", "Skin", "x", "y"))

        assertEquals(
            listOf(listOf("Map", "Skin"), listOf("SciFi"), listOf("x"), listOf("y")),
            filter.includeGroups(sections),
        )
    }
}
