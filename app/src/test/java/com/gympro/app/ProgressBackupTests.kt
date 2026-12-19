package com.gympro.app

import com.gympro.app.domain.logic.BackupComparison
import com.gympro.app.domain.logic.BackupPhoto
import com.gympro.app.domain.logic.ProgressBackupManifest
import com.gympro.app.domain.logic.ProgressValidation
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.GoalType
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.WeightEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressBackupTests {

    /** Minimal strict JSON parser, enough to prove the hand-written manifest is valid JSON. */
    private class Json(private val s: String) {
        var i = 0
        fun parse(): Any? { ws(); val v = value(); ws(); require(i == s.length) { "trailing data at $i" }; return v }
        private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        private fun value(): Any? {
            ws()
            return when (s[i]) {
                '{' -> obj(); '[' -> arr(); '"' -> str()
                't' -> lit("true", true); 'f' -> lit("false", false); 'n' -> lit("null", null)
                else -> num()
            }
        }
        private fun lit(t: String, v: Any?): Any? { require(s.startsWith(t, i)); i += t.length; return v }
        private fun num(): Double { val st = i; while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++; return s.substring(st, i).toDouble() }
        private fun str(): String {
            val sb = StringBuilder(); i++
            while (s[i] != '"') {
                if (s[i] == '\\') {
                    i++
                    when (s[i]) {
                        'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r'); 'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C'); '"' -> sb.append('"'); '\\' -> sb.append('\\'); '/' -> sb.append('/')
                        'u' -> { sb.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                        else -> error("bad escape")
                    }
                } else { require(s[i] >= ' ') { "raw control char" }; sb.append(s[i]) }
                i++
            }
            i++; return sb.toString()
        }
        private fun arr(): List<Any?> {
            val out = mutableListOf<Any?>(); i++; ws()
            if (s[i] == ']') { i++; return out }
            while (true) { out += value(); ws(); if (s[i] == ',') { i++; continue }; require(s[i] == ']'); i++; return out }
        }
        private fun obj(): Map<String, Any?> {
            val out = linkedMapOf<String, Any?>(); i++; ws()
            if (s[i] == '}') { i++; return out }
            while (true) {
                ws(); val k = str(); ws(); require(s[i] == ':'); i++
                out[k] = value(); ws()
                if (s[i] == ',') { i++; continue }; require(s[i] == '}'); i++; return out
            }
        }
    }

    private fun photo(id: Long, exists: Boolean = true, note: String? = null) =
        BackupPhoto(id, "progress_photos/p$id.jpg", "abc$id", 1_000L * id, 1_000L * id, note, 1080, 1440, exists)

    @Test fun emptyManifestIsValidJson() {
        val json = ProgressBackupManifest.build(1L, 4, null, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        @Suppress("UNCHECKED_CAST") val m = Json(json).parse() as Map<String, Any?>
        assertEquals("gympro-progress-backup", m["format"])
        assertNull(m["targetWeightKg"])
        assertEquals(emptyList<Any?>(), m["weights"])
    }

    @Test fun fullManifestIsValidJsonAndEscapesText() {
        val nasty = "He said \"hi\"\nline2\\ tab\t and unicode \u0627\u0631\u062f\u0648 \u0001"
        val json = ProgressBackupManifest.build(
            exportedAt = 5L, databaseVersion = 4, targetWeightKg = 72.5f,
            weights = listOf(WeightEntry(1, 100, 2000L, 80.25f, nasty), WeightEntry(2, 99, 1000L, 81f)),
            measurements = listOf(BodyMeasurement(1, 100, 2000L, mapOf(MeasurementField.WAIST to 90f, MeasurementField.CHEST to 101.5f), nasty)),
            photos = listOf(photo(2, note = nasty), photo(1, exists = false)),
            comparisons = listOf(BackupComparison(1, 2, nasty)),
            goals = listOf(ProgressGoal(1, GoalType.GENERAL, nasty, null, null, null, null, null, false, null, 1L))
        )
        @Suppress("UNCHECKED_CAST") val m = Json(json).parse() as Map<String, Any?>
        @Suppress("UNCHECKED_CAST") val weights = m["weights"] as List<Map<String, Any?>>
        assertEquals(2, weights.size)
        assertEquals(1000.0, weights[0]["measuredAt"]) // sorted by time
        assertEquals(nasty, weights[1]["note"])        // round-trips exactly
        @Suppress("UNCHECKED_CAST") val photos = m["photos"] as List<Map<String, Any?>>
        assertEquals("progress_photos/p1.jpg", photos[0]["file"])
        assertEquals(true, photos[0]["fileMissing"])
        assertEquals(false, photos[1]["fileMissing"])
    }

    @Test fun photosAreReferencedRelativelyNeverByAbsolutePathOrUri() {
        val json = ProgressBackupManifest.build(1L, 4, null, emptyList(), emptyList(), listOf(photo(1)), emptyList(), emptyList())
        assertFalse(json.contains("content://"))
        assertFalse(json.contains("/data/"))
        assertTrue(json.contains("progress_photos/p1.jpg"))
    }

    @Test fun nonFiniteNumbersBecomeNullNotInvalidJson() {
        val json = ProgressBackupManifest.build(1L, 4, Float.NaN, listOf(WeightEntry(1, 100, 1L, Float.POSITIVE_INFINITY)), emptyList(), emptyList(), emptyList(), emptyList())
        @Suppress("UNCHECKED_CAST") val m = Json(json).parse() as Map<String, Any?>
        assertNull(m["targetWeightKg"])
    }

    @Test fun missingPhotosAreFound() {
        val list = listOf(photo(1), photo(2, exists = false))
        assertEquals(listOf(2L), ProgressBackupManifest.missingPhotos(list).map { it.id })
    }

    @Test fun validDayRejectsFutureAndAncientDates() {
        assertTrue(ProgressValidation.isValidDay(20_000, 20_000))
        assertFalse(ProgressValidation.isValidDay(20_001, 20_000))
        assertFalse(ProgressValidation.isValidDay(ProgressValidation.MIN_EPOCH_DAY - 1, 20_000))
    }

    @Test fun noteCleaning() {
        assertNull(ProgressValidation.cleanNote("   "))
        assertNull(ProgressValidation.cleanNote(null))
        assertEquals("a b", ProgressValidation.cleanNote("  a b \n"))
        assertTrue(ProgressValidation.noteOk("x".repeat(ProgressValidation.MAX_NOTE_LENGTH)))
        assertFalse(ProgressValidation.noteOk("x".repeat(ProgressValidation.MAX_NOTE_LENGTH + 1)))
    }
}
