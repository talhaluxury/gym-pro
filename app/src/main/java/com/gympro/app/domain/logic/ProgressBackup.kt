package com.gympro.app.domain.logic

import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.ProgressGoal
import com.gympro.app.domain.model.WeightEntry

/** A photo as the backup describes it: the file is referenced by its path RELATIVE to the app files dir, plus a checksum. */
data class BackupPhoto(
    val id: Long,
    val relativePath: String,
    val sha256: String?,
    val takenAt: Long,
    val createdAt: Long,
    val note: String?,
    val widthPx: Int,
    val heightPx: Int,
    val fileExists: Boolean
)

data class BackupComparison(val beforePhotoId: Long, val afterPhotoId: Long, val note: String?)

/**
 * Describes progress data in a stable, versioned JSON document so a future backup / restore feature can read it.
 * Nothing in the app uploads it: it is only produced on request, as text, on the device.
 *
 * Relationships are by id (comparisons -> photos, goals -> exercise). Photos are referenced by relative path + SHA-256,
 * never by absolute path or content URI, so they can be re-linked after a restore. Milestones are not exported because
 * they are derived from the data and are rebuilt automatically.
 */
object ProgressBackupManifest {
    const val FORMAT_VERSION = 1

    fun build(
        exportedAt: Long,
        databaseVersion: Int,
        targetWeightKg: Float?,
        weights: List<WeightEntry>,
        measurements: List<BodyMeasurement>,
        photos: List<BackupPhoto>,
        comparisons: List<BackupComparison>,
        goals: List<ProgressGoal>
    ): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"format\": \"gympro-progress-backup\",\n")
        sb.append("  \"formatVersion\": $FORMAT_VERSION,\n")
        sb.append("  \"databaseVersion\": $databaseVersion,\n")
        sb.append("  \"exportedAt\": $exportedAt,\n")
        sb.append("  \"targetWeightKg\": ${num(targetWeightKg)},\n")
        sb.append("  \"weights\": ").append(array(weights.sortedBy { it.measuredAt }) {
            "{\"id\": ${it.id}, \"measuredAt\": ${it.measuredAt}, \"weightKg\": ${num(it.weightKg)}, \"note\": ${q(it.note)}}"
        }).append(",\n")
        sb.append("  \"measurements\": ").append(array(measurements.sortedBy { it.measuredAt }) { m ->
            val values = MeasurementField.values().filter { m[it] != null }.joinToString(", ") { "\"${it.name}\": ${num(m[it])}" }
            "{\"id\": ${m.id}, \"measuredAt\": ${m.measuredAt}, \"valuesCm\": {$values}, \"note\": ${q(m.note)}}"
        }).append(",\n")
        sb.append("  \"photos\": ").append(array(photos.sortedBy { it.takenAt }) {
            "{\"id\": ${it.id}, \"file\": ${q(it.relativePath)}, \"sha256\": ${q(it.sha256)}, \"takenAt\": ${it.takenAt}, " +
                "\"createdAt\": ${it.createdAt}, \"width\": ${it.widthPx}, \"height\": ${it.heightPx}, \"note\": ${q(it.note)}, " +
                "\"fileMissing\": ${!it.fileExists}}"
        }).append(",\n")
        sb.append("  \"photoComparisons\": ").append(array(comparisons) {
            "{\"beforePhotoId\": ${it.beforePhotoId}, \"afterPhotoId\": ${it.afterPhotoId}, \"note\": ${q(it.note)}}"
        }).append(",\n")
        sb.append("  \"goals\": ").append(array(goals.sortedBy { it.id }) {
            "{\"id\": ${it.id}, \"type\": ${q(it.type.name)}, \"title\": ${q(it.title)}, \"startValue\": ${num(it.startValue)}, " +
                "\"targetValue\": ${num(it.targetValue)}, \"exerciseId\": ${it.exerciseId ?: "null"}, " +
                "\"targetEpochDay\": ${it.targetEpochDay ?: "null"}, \"note\": ${q(it.note)}, \"isCompleted\": ${it.isCompleted}, " +
                "\"completedAt\": ${it.completedAt ?: "null"}, \"createdAt\": ${it.createdAt}}"
        }).append("\n")
        sb.append("}\n")
        return sb.toString()
    }

    /** Photos whose database row exists but whose file is gone (e.g. app data restored without the photo folder). */
    fun missingPhotos(photos: List<BackupPhoto>): List<BackupPhoto> = photos.filter { !it.fileExists }

    private fun <T> array(items: List<T>, render: (T) -> String): String =
        if (items.isEmpty()) "[]" else items.joinToString(",\n    ", "[\n    ", "\n  ]") { render(it) }

    private fun num(v: Float?): String = if (v == null || v.isNaN() || v.isInfinite()) "null" else v.toString()

    /** JSON string literal (or null). */
    internal fun q(s: String?): String {
        if (s == null) return "null"
        val sb = StringBuilder("\"")
        for (c in s) {
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c)
            }
        }
        return sb.append('"').toString()
    }
}
