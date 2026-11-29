package com.emutoolbox.domain

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/** The `format` value that marks an EmuToolBox sources file. */
const val SOURCES_FILE_FORMAT = "emutoolbox-sources"

/** The highest sources file version this app writes and reads. */
const val SOURCES_FILE_VERSION = 1

/** Files over this size are rejected before they are parsed. */
const val MAX_IMPORT_BYTES = 1 * 1024 * 1024

/** Files with more entries than this in `sources` are rejected before any entry is read. */
const val MAX_IMPORT_SOURCES = 1000

/** One exported source. These four fields are everything the file holds about a source. */
@Serializable
data class SourceEntryDto(
    val name: String,
    val source: String,
    val tags: List<String>,
    val includePrereleases: Boolean,
)

@Serializable
data class SourcesFileDto(
    val format: String,
    val version: Int,
    val exportedAt: String,
    val sources: List<SourceEntryDto>,
)

private val exportJson = Json {
    prettyPrint = true
    encodeDefaults = true
}

/** Encodes [entries], in the order given, as a version [SOURCES_FILE_VERSION] sources file. */
fun encodeSourcesFile(entries: List<SourceEntryDto>, exportedAt: Instant): String =
    exportJson.encodeToString(
        SourcesFileDto.serializer(),
        SourcesFileDto(SOURCES_FILE_FORMAT, SOURCES_FILE_VERSION, exportedAt.toString(), entries),
    )

/** One element of a file's `sources` array, read but not yet validated against the add rules. */
sealed interface RawEntry {
    data class Valid(
        val name: String,
        val source: String,
        val tags: List<String>,
        val includePrereleases: Boolean,
    ) : RawEntry

    /** Not an object, or a field is missing or has the wrong JSON type. */
    data object Invalid : RawEntry
}

sealed interface SourcesFileParse {
    data class Ok(val entries: List<RawEntry>) : SourcesFileParse

    /** Not JSON, not an object, wrong `format`, missing or non-integer `version`, or no `sources` array. */
    data object NotSourcesFile : SourcesFileParse

    /** `version` is higher than [SOURCES_FILE_VERSION]. */
    data object NewerVersion : SourcesFileParse

    /** `sources` has more than [MAX_IMPORT_SOURCES] elements. */
    data object TooManyEntries : SourcesFileParse
}

/**
 * Reads a sources file leniently: the top level must be right or the whole file is rejected, but a
 * bad entry only becomes [RawEntry.Invalid]. Only the named keys are read, so unknown keys (ids,
 * timestamps, release information) are ignored.
 */
fun parseSourcesFile(text: String): SourcesFileParse {
    val root = try {
        Json.parseToJsonElement(text)
    } catch (_: SerializationException) {
        return SourcesFileParse.NotSourcesFile
    } catch (_: IllegalArgumentException) {
        return SourcesFileParse.NotSourcesFile
    }
    if (root !is JsonObject) return SourcesFileParse.NotSourcesFile
    if (root.string("format") != SOURCES_FILE_FORMAT) return SourcesFileParse.NotSourcesFile
    val version = (root["version"] as? JsonPrimitive)
        ?.takeIf { !it.isString }
        ?.longOrNull
        ?: return SourcesFileParse.NotSourcesFile
    if (version < 1) return SourcesFileParse.NotSourcesFile
    if (version > SOURCES_FILE_VERSION) return SourcesFileParse.NewerVersion
    val sources = root["sources"] as? JsonArray ?: return SourcesFileParse.NotSourcesFile
    if (sources.size > MAX_IMPORT_SOURCES) return SourcesFileParse.TooManyEntries
    return SourcesFileParse.Ok(sources.map(::readEntry))
}

private fun readEntry(element: JsonElement): RawEntry {
    if (element !is JsonObject) return RawEntry.Invalid
    val name = element.string("name") ?: return RawEntry.Invalid
    val source = element.string("source") ?: return RawEntry.Invalid
    val tagsArray = element["tags"] as? JsonArray ?: return RawEntry.Invalid
    val tags = tagsArray.map { tag ->
        (tag as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return RawEntry.Invalid
    }
    val includePrereleases = (element["includePrereleases"] as? JsonPrimitive)
        ?.takeIf { !it.isString }
        ?.booleanOrNull
        ?: return RawEntry.Invalid
    return RawEntry.Valid(name, source, tags, includePrereleases)
}

/** The value of [key] when it is a JSON string; null for any other type or when absent. */
private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
