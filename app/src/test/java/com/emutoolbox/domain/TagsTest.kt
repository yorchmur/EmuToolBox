package com.emutoolbox.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagsTest {
    @Test
    fun `messy input is trimmed, emptied and deduplicated ignoring case`() {
        assertEquals(listOf("Sony", "PSP", "Handheld"), parseTags(" Sony , ,PSP,sony, Handheld "))
    }

    @Test
    fun `only commas and spaces give no tags`() {
        assertEquals(emptyList<String>(), parseTags(" , , "))
        assertEquals(emptyList<String>(), parseTags(""))
    }

    @Test
    fun `at most 20 tags`() {
        val twenty = (1..20).map { "t$it" }
        assertTrue(tagsWithinLimits(twenty))
        assertFalse(tagsWithinLimits(twenty + "t21"))
    }

    @Test
    fun `each tag at most 30 characters`() {
        assertTrue(tagsWithinLimits(listOf("a".repeat(30))))
        assertFalse(tagsWithinLimits(listOf("ok", "a".repeat(31))))
    }

    @Test
    fun `length is measured after trimming`() {
        assertTrue(tagsWithinLimits(parseTags("  ${"a".repeat(30)}  ")))
    }

    @Test
    fun `encode and decode round-trip`() {
        val tags = listOf("Sony", "PSP", "Hand held")
        assertEquals("Sony,PSP,Hand held", encodeTags(tags))
        assertEquals(tags, decodeTags(encodeTags(tags)))
        assertEquals(emptyList<String>(), decodeTags(encodeTags(emptyList())))
    }

    @Test
    fun `display form uses comma and space`() {
        assertEquals("Sony, PSP", formatTags(listOf("Sony", "PSP")))
        assertEquals("", formatTags(emptyList()))
    }

    @Test
    fun `tag match ignores case`() {
        assertTrue(hasTag(listOf("Sony", "PSP"), "psp"))
        assertFalse(hasTag(listOf("Sony"), "Sega"))
    }

    @Test
    fun `Drivers tag marks a drivers source ignoring case`() {
        assertTrue(isDriversSource(listOf("GPU", "Drivers")))
        assertTrue(isDriversSource(listOf("drivers")))
        assertFalse(isDriversSource(listOf("Sony", "PSP")))
        assertFalse(isDriversSource(emptyList()))
    }
}
