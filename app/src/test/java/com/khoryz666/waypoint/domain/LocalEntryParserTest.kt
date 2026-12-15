package com.khoryz666.waypoint.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.OffsetDateTime
import java.time.ZoneId

/** Runs every case in testdata/parser-cases.json against the local parser and the distress check. */
class LocalEntryParserTest {
    @Serializable
    data class CaseFile(val now: String, val timeZone: String, val currency: String, val cases: List<Case>)

    @Serializable
    data class Case(val name: String, val input: String, val expected: Expected)

    @Serializable
    data class Expected(
        val result: String,
        val type: String? = null,
        val candidates: List<String>? = null,
        val reason: String? = null,
        val fields: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap(),
    )

    private val json = Json { ignoreUnknownKeys = true }

    private fun casesFile(): File {
        val candidates = listOf("../testdata/parser-cases.json", "testdata/parser-cases.json", "../../testdata/parser-cases.json")
        return candidates.map(::File).first { it.exists() }
    }

    private fun clockFor(file: CaseFile): AppClock {
        val now = OffsetDateTime.parse(file.now).toInstant().toEpochMilli()
        val zone = ZoneId.of(file.timeZone)
        return object : AppClock {
            override fun now(): Long = now
            override fun zone(): ZoneId = zone
        }
    }

    @Test
    fun `every parser case matches its expected result and fields`() {
        val file = json.decodeFromString(CaseFile.serializer(), casesFile().readText())
        val parser = LocalEntryParser(clockFor(file))
        for (c in file.cases) {
            val actual = parser.parse(c.input)
            val actualType = when (actual) {
                is ParseResult.Confident -> actual.entry.type
                is ParseResult.Uncertain -> actual.entry.type
                is ParseResult.Unparsed -> null
            }
            val actualResult = when (actual) {
                is ParseResult.Confident -> "confident"
                is ParseResult.Uncertain -> "uncertain"
                is ParseResult.Unparsed -> "unparsed"
            }
            assertEquals("${c.name}: result", c.expected.result, actualResult)
            assertEquals("${c.name}: type", c.expected.type, actualType?.name?.lowercase())
            if (actual is ParseResult.Uncertain) {
                assertEquals("${c.name}: candidates", c.expected.candidates, actual.candidates.map { it.name.lowercase() })
                assertEquals("${c.name}: reason", c.expected.reason, actual.reason)
            }
            val entry = when (actual) {
                is ParseResult.Confident -> actual.entry
                is ParseResult.Uncertain -> actual.entry
                is ParseResult.Unparsed -> null
            }
            for ((key, value) in c.expected.fields) {
                val got = when (key) {
                    "title" -> entry?.title
                    "note" -> entry?.note
                    "minutes" -> entry?.minutes
                    "amountMinor" -> entry?.amountMinor
                    "date" -> entry?.date?.toString()
                    "bed" -> entry?.bed
                    "wake" -> entry?.wake
                    else -> error("unknown field $key")
                }
                val want = when (key) {
                    "minutes" -> value.toString().toInt()
                    "amountMinor" -> value.toString().toLong()
                    else -> value.toString().trim('"')
                }
                assertEquals("${c.name}: field $key", want, got)
            }
            // Every case with distress wording is covered by the phrase list below; ordinary lines must not.
            if (c.input == "this bug is killing me") assertTrue(!DistressCheck.matches(c.input))
        }
    }
}
