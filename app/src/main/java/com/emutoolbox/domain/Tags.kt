package com.emutoolbox.domain

const val MAX_TAGS = 20
const val MAX_TAG_LENGTH = 30

private const val SEPARATOR = ','

/**
 * Splits [input] on commas, trims each tag, drops empty ones and drops later duplicates ignoring
 * case, keeping the first spelling. Tags keep the order they were typed in.
 */
fun parseTags(input: String): List<String> {
    val tags = mutableListOf<String>()
    for (raw in input.split(SEPARATOR)) {
        val tag = raw.trim()
        if (tag.isNotEmpty() && tags.none { it.equals(tag, ignoreCase = true) }) tags += tag
    }
    return tags
}

/** Whether normalised [tags] fit [MAX_TAGS] and [MAX_TAG_LENGTH]. */
fun tagsWithinLimits(tags: List<String>): Boolean =
    tags.size <= MAX_TAGS && tags.all { it.length <= MAX_TAG_LENGTH }

/** Display form, also used to prefill the Tags field. */
fun formatTags(tags: List<String>): String = tags.joinToString(", ")

/** Storage form for the `source.tags` column. Tags never contain the separator. */
fun encodeTags(tags: List<String>): String = tags.joinToString(SEPARATOR.toString())

fun decodeTags(column: String): List<String> =
    if (column.isEmpty()) emptyList() else column.split(SEPARATOR)

/** Whether [tags] contain [tag], ignoring case. */
fun hasTag(tags: List<String>, tag: String): Boolean = tags.any { it.equals(tag, ignoreCase = true) }

/** The reserved tag that lets a source download ZIP assets as well as APKs. */
const val DRIVERS_TAG = "Drivers"

/** Whether [tags] mark a drivers source, ignoring case. */
fun isDriversSource(tags: List<String>): Boolean = hasTag(tags, DRIVERS_TAG)
