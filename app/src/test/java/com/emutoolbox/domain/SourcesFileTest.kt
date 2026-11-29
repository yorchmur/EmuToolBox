package com.emutoolbox.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class SourcesFileTest {
    private val exportedAt = Instant.parse("2026-11-29T10:15:30Z")

    private fun encodedEntries(vararg entries: SourceEntryDto): List<JsonObject> =
        Json.parseToJsonElement(encodeSourcesFile(entries.toList(), exportedAt))
            .jsonObject.getValue("sources").jsonArray.map { it.jsonObject }

    private fun file(sources: String, version: String = "1", format: String = "\"$SOURCES_FILE_FORMAT\"") =
        """{"format": $format, "version": $version, "exportedAt": "2026-11-29T10:15:30Z", "sources": $sources}"""

    private fun entries(text: String): List<RawEntry> = (parseSourcesFile(text) as SourcesFileParse.Ok).entries

    private fun singleEntry(entry: String): RawEntry = entries(file("[$entry]")).single()

    @Test
    fun `entry holds exactly the spec fields`() {
        val entry = encodedEntries(SourceEntryDto("PPSSPP", "https://github.com/hrydgard/ppsspp", listOf("Sony", "PSP"), true)).single()

        assertEquals(
            Json.parseToJsonElement(
                """{"name":"PPSSPP","source":"https://github.com/hrydgard/ppsspp","tags":["Sony","PSP"],"includePrereleases":true}""",
            ),
            entry,
        )
    }

    @Test
    fun `top level holds format, version, exportedAt and sources`() {
        val root = Json.parseToJsonElement(encodeSourcesFile(emptyList(), exportedAt)).jsonObject

        assertEquals(setOf("format", "version", "exportedAt", "sources"), root.keys)
        assertEquals("\"emutoolbox-sources\"", root.getValue("format").toString())
        assertEquals("1", root.getValue("version").toString())
        assertEquals("\"2026-11-29T10:15:30Z\"", root.getValue("exportedAt").toString())
    }

    @Test
    fun `no tags is written as an empty array`() {
        val entry = encodedEntries(SourceEntryDto("Dolphin", "https://github.com/dolphin-emu/dolphin", emptyList(), false)).single()

        assertEquals("[]", entry.getValue("tags").toString())
        assertEquals("false", entry.getValue("includePrereleases").toString())
    }

    @Test
    fun `round trip keeps entries and order`() {
        val sources = listOf(
            SourceEntryDto("Azahar", "https://github.com/azahar-emu/azahar", listOf("Nintendo"), false),
            SourceEntryDto("PPSSPP", "https://github.com/hrydgard/ppsspp", listOf("Sony", "PSP"), true),
        )

        assertEquals(
            sources.map { RawEntry.Valid(it.name, it.source, it.tags, it.includePrereleases) },
            entries(encodeSourcesFile(sources, exportedAt)),
        )
    }

    @Test
    fun `not JSON is not a sources file`() {
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("PPSSPP https://github.com/hrydgard/ppsspp"))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(""))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("""{"format": "emutoolbox-sources", """))
    }

    @Test
    fun `top-level array is not a sources file`() {
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("[${file("[]")}]"))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("\"emutoolbox-sources\""))
    }

    @Test
    fun `wrong or missing format is not a sources file`() {
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", format = "\"other-app\"")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", format = "1")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("""{"version": 1, "sources": []}"""))
    }

    @Test
    fun `missing or non-numeric version is not a sources file`() {
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile("""{"format": "emutoolbox-sources", "sources": []}"""))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", version = "\"1\"")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", version = "\"one\"")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", version = "null")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", version = "1.5")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("[]", version = "0")))
    }

    @Test
    fun `newer version is reported`() {
        assertEquals(SourcesFileParse.NewerVersion, parseSourcesFile(file("[]", version = "2")))
    }

    @Test
    fun `missing or non-array sources is not a sources file`() {
        assertEquals(
            SourcesFileParse.NotSourcesFile,
            parseSourcesFile("""{"format": "emutoolbox-sources", "version": 1, "exportedAt": "x"}"""),
        )
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("{}")))
        assertEquals(SourcesFileParse.NotSourcesFile, parseSourcesFile(file("\"PPSSPP\"")))
    }

    @Test
    fun `more than the entry limit is rejected and the limit itself is not`() {
        val entry = """{"name":"A","source":"https://github.com/a/b","tags":[],"includePrereleases":false}"""

        val atLimit = parseSourcesFile(file(List(MAX_IMPORT_SOURCES) { entry }.joinToString(",", "[", "]")))
        assertEquals(MAX_IMPORT_SOURCES, (atLimit as SourcesFileParse.Ok).entries.size)
        assertEquals(
            SourcesFileParse.TooManyEntries,
            parseSourcesFile(file(List(MAX_IMPORT_SOURCES + 1) { entry }.joinToString(",", "[", "]"))),
        )
        assertEquals(
            SourcesFileParse.TooManyEntries,
            parseSourcesFile(file(List(MAX_IMPORT_SOURCES + 1) { "0" }.joinToString(",", "[", "]"))),
        )
    }

    @Test
    fun `unknown keys are ignored`() {
        val entry = singleEntry(
            """{"id": 7, "previousTag": "v1.19", "color": "red", "name": "PPSSPP",
                "source": "https://github.com/hrydgard/ppsspp", "tags": ["Sony"], "includePrereleases": false}""",
        )

        assertEquals(RawEntry.Valid("PPSSPP", "https://github.com/hrydgard/ppsspp", listOf("Sony"), false), entry)
        assertEquals(
            SourcesFileParse.Ok(emptyList()),
            parseSourcesFile("""{"format": "emutoolbox-sources", "version": 1, "sources": [], "extra": {"a": 1}}"""),
        )
    }

    @Test
    fun `wrong field types make only that entry invalid`() {
        val valid = """{"name":"A","source":"https://github.com/a/b","tags":[],"includePrereleases":false}"""
        val bad = listOf(
            """{"name":"A","source":"https://github.com/a/b","tags":[],"includePrereleases":"yes"}""",
            """{"name":"A","source":"https://github.com/a/b","tags":[],"includePrereleases":"true"}""",
            """{"name":"A","source":"https://github.com/a/b","tags":[]}""",
            """{"name":"A","source":"https://github.com/a/b","includePrereleases":false}""",
            """{"name":"A","source":"https://github.com/a/b","tags":["Sony", 7],"includePrereleases":false}""",
            """{"name":"A","source":"https://github.com/a/b","tags":"Sony","includePrereleases":false}""",
            """{"name":7,"source":"https://github.com/a/b","tags":[],"includePrereleases":false}""",
            """{"name":"A","tags":[],"includePrereleases":false}""",
            """{"name":null,"source":"https://github.com/a/b","tags":[],"includePrereleases":false}""",
            """"PPSSPP"""",
            """["A"]""",
        )

        val parsed = entries(file((bad + valid).joinToString(",", "[", "]")))

        assertEquals(List(bad.size) { RawEntry.Invalid } + RawEntry.Valid("A", "https://github.com/a/b", emptyList(), false), parsed)
    }

    /** The example in README.md's "Export and import sources" section; keep the two in step. */
    @Test
    fun `README example parses`() {
        val readme = """
            {
              "format": "emutoolbox-sources",
              "version": 1,
              "exportedAt": "2026-11-29T10:15:30.123Z",
              "sources": [
                {
                  "name": "Azahar",
                  "source": "https://github.com/azahar-emu/azahar",
                  "tags": [],
                  "includePrereleases": false
                },
                {
                  "name": "PPSSPP",
                  "source": "https://github.com/hrydgard/ppsspp",
                  "tags": ["Sony", "PSP"],
                  "includePrereleases": true
                }
              ]
            }
        """.trimIndent()

        assertEquals(
            listOf(
                RawEntry.Valid("Azahar", "https://github.com/azahar-emu/azahar", emptyList(), false),
                RawEntry.Valid("PPSSPP", "https://github.com/hrydgard/ppsspp", listOf("Sony", "PSP"), true),
            ),
            entries(readme),
        )
    }
}
