package com.gympro.app.domain.logic

import com.gympro.app.domain.model.BmiCategory
import com.gympro.app.domain.model.BmiResult
import com.gympro.app.domain.model.BmiStatus
import com.gympro.app.domain.model.BodyMeasurement
import com.gympro.app.domain.model.ChartPoint
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.ChartSeries
import com.gympro.app.domain.model.DailyNutritionPoint
import com.gympro.app.domain.model.FieldDelta
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MealEntry
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.WeightEntry
import com.gympro.app.domain.model.WeightStats
import com.gympro.app.domain.model.WeightUnit
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------------------------------------------------
// Units
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Weights are ALWAYS stored in kg and lengths in cm. Conversion only happens at the screen edge, in double precision and
 * without rounding, so switching the unit back and forth never changes what is stored.
 */
object UnitConverter {
    const val KG_PER_LB = 0.45359237
    const val CM_PER_IN = 2.54

    fun kgToDisplay(kg: Float, unit: WeightUnit): Float = when (unit) {
        WeightUnit.KG -> kg
        WeightUnit.LB -> (kg / KG_PER_LB).toFloat()
    }

    fun displayToKg(value: Float, unit: WeightUnit): Float = when (unit) {
        WeightUnit.KG -> value
        WeightUnit.LB -> (value * KG_PER_LB).toFloat()
    }

    fun cmToDisplay(cm: Float, unit: LengthUnit): Float = when (unit) {
        LengthUnit.CM -> cm
        LengthUnit.IN -> (cm / CM_PER_IN).toFloat()
    }

    fun displayToCm(value: Float, unit: LengthUnit): Float = when (unit) {
        LengthUnit.CM -> value
        LengthUnit.IN -> (value * CM_PER_IN).toFloat()
    }
}

/** Number formatting with a fixed locale so digits are identical in English and Urdu. */
object NumberFormats {
    /** One decimal, trailing ".0" dropped ("78", "78.5"); never "-0". */
    fun decimal1(value: Float): String {
        val rounded = (value * 10f).roundToInt() / 10f
        if (rounded == 0f) return "0"
        val s = String.format(Locale.US, "%.1f", rounded)
        return if (s.endsWith(".0")) s.dropLast(2) else s
    }

    /** Like [decimal1] but always with a leading sign for non-zero values ("+0.5", "-2"). */
    fun signed1(value: Float): String {
        val s = decimal1(value)
        return if (s == "0" || s.startsWith("-")) s else "+$s"
    }

    fun weight(kg: Float, unit: WeightUnit): String = decimal1(UnitConverter.kgToDisplay(kg, unit))
    fun length(cm: Float, unit: LengthUnit): String = decimal1(UnitConverter.cmToDisplay(cm, unit))
}

// ---------------------------------------------------------------------------------------------------------------------
// Input parsing + validation
// ---------------------------------------------------------------------------------------------------------------------

object NumberInput {
    /**
     * Parses what a user typed into a decimal field. Accepts "," or the Arabic decimal separator as the decimal mark and
     * any Unicode decimal digits (an Urdu keyboard can type Arabic-Indic digits). Returns null for anything else.
     */
    fun parse(text: String): Float? {
        val sb = StringBuilder()
        var dots = 0
        for (ch in text.trim()) {
            when {
                Character.isDigit(ch) -> sb.append(Character.digit(ch, 10))
                ch == '.' || ch == ',' || ch == '\u066B' -> { sb.append('.'); dots++ }
                ch == ' ' || ch == '\u066C' || ch == '\u00A0' -> Unit
                else -> return null
            }
        }
        if (dots > 1) return null
        val s = sb.toString()
        if (s.isEmpty() || s == ".") return null
        val v = s.toFloatOrNull() ?: return null
        return if (v.isNaN() || v.isInfinite()) null else v
    }
}

object ProgressValidation {
    const val MIN_WEIGHT_KG = 20f
    const val MAX_WEIGHT_KG = 500f
    const val MIN_MEASUREMENT_CM = 5f
    const val MAX_MEASUREMENT_CM = 300f
    const val MIN_HEIGHT_CM = 50f
    const val MAX_HEIGHT_CM = 272f
    const val MAX_NOTE_LENGTH = 500
    const val MAX_TITLE_LENGTH = 80
    /** 2000-01-01. Earlier dates are certainly typing mistakes. */
    const val MIN_EPOCH_DAY = 10_957L
    const val MAX_STRENGTH_KG = 1000f
    const val MAX_SESSIONS_PER_WEEK = 14

    private fun finite(v: Float) = !v.isNaN() && !v.isInfinite()

    fun isValidWeightKg(kg: Float) = finite(kg) && kg in MIN_WEIGHT_KG..MAX_WEIGHT_KG
    fun isValidMeasurementCm(cm: Float) = finite(cm) && cm in MIN_MEASUREMENT_CM..MAX_MEASUREMENT_CM
    fun isValidHeightCm(cm: Float) = finite(cm) && cm in MIN_HEIGHT_CM..MAX_HEIGHT_CM

    /** Entries may be back-dated but never lie in the future. */
    fun isValidDay(epochDay: Long, today: Long) = epochDay in MIN_EPOCH_DAY..today

    /** Trims; blank becomes null; null when longer than [MAX_NOTE_LENGTH]'s limit is handled by the caller via [noteOk]. */
    fun cleanNote(note: String?): String? = note?.trim()?.takeIf { it.isNotEmpty() }
    fun noteOk(note: String?) = (note?.length ?: 0) <= MAX_NOTE_LENGTH
}

// ---------------------------------------------------------------------------------------------------------------------
// BMI
// ---------------------------------------------------------------------------------------------------------------------

/**
 * BMI = kg / m^2. It is a rough population screening number, not a measure of body fat or fitness.
 * Adult categories (WHO cut-offs) are only returned for adults: when the age is unknown they are still returned
 * (the UI labels them "adult categories"), but for age <= 18 (a birth year can be off by one) no category is given.
 */
object BmiCalculator {
    fun compute(weightKg: Float?, heightCm: Float?, ageYears: Int?): BmiResult {
        val hasW = weightKg != null
        val hasH = heightCm != null
        if (!hasW && !hasH) return BmiResult(BmiStatus.MISSING_BOTH)
        if (!hasH) return BmiResult(BmiStatus.MISSING_HEIGHT)
        if (!hasW) return BmiResult(BmiStatus.MISSING_WEIGHT)
        if (!ProgressValidation.isValidWeightKg(weightKg!!) || !ProgressValidation.isValidHeightCm(heightCm!!)) {
            return BmiResult(BmiStatus.INVALID_INPUT)
        }
        val m = heightCm / 100f
        val bmi = weightKg / (m * m)
        if (ageYears != null && ageYears <= 18) return BmiResult(BmiStatus.NOT_FOR_MINORS, bmi, null)
        return BmiResult(BmiStatus.OK, bmi, category(bmi))
    }

    fun category(bmi: Float): BmiCategory = when {
        bmi < 18.5f -> BmiCategory.UNDERWEIGHT
        bmi < 25f -> BmiCategory.NORMAL
        bmi < 30f -> BmiCategory.OVERWEIGHT
        else -> BmiCategory.OBESE
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Weight statistics + charts
// ---------------------------------------------------------------------------------------------------------------------

object WeightStatsCalculator {
    fun compute(entries: List<WeightEntry>): WeightStats {
        if (entries.isEmpty()) return WeightStats(null, null, null, 0)
        val ordered = entries.sortedWith(compareBy({ it.measuredAt }, { it.id }))
        val start = ordered.first()
        val current = ordered.last()
        val change = if (ordered.size >= 2) current.weightKg - start.weightKg else null
        return WeightStats(start, current, change, ordered.size)
    }
}

object ChartBuilder {
    /** First calendar day shown for [range] when today is [today]; null = all time. A 7 day range covers today and the 6 days before. */
    fun firstDay(range: ChartRange, today: Long): Long? = range.days?.let { today - it + 1 }

    private fun inWindow(epochDay: Long, range: ChartRange, today: Long): Boolean {
        val first = firstDay(range, today)
        return epochDay <= today && (first == null || epochDay >= first)
    }

    /**
     * One real point per day that has data (the day's last weigh-in). Days without a weigh-in produce NO point:
     * nothing is interpolated or invented. Sorted by date, oldest first.
     */
    fun weightPoints(entries: List<WeightEntry>, range: ChartRange, today: Long): List<ChartPoint> =
        entries
            .filter { inWindow(it.epochDay, range, today) }
            .sortedWith(compareBy({ it.measuredAt }, { it.id }))
            .groupBy { it.epochDay }
            .map { (day, list) -> ChartPoint(day, list.last().weightKg) }
            .sortedBy { it.epochDay }

    /** Series (in cm) for one chart group; fields never measured inside the window are left out. */
    fun measurementSeries(
        measurements: List<BodyMeasurement>,
        group: MeasurementChartGroup,
        range: ChartRange,
        today: Long
    ): List<ChartSeries> {
        val inRange = measurements
            .filter { inWindow(it.epochDay, range, today) }
            .sortedWith(compareBy({ it.measuredAt }, { it.id }))
        return group.fields.mapNotNull { field ->
            val points = inRange
                .filter { it[field] != null }
                .groupBy { it.epochDay }
                .map { (day, list) -> ChartPoint(day, list.last()[field]!!) }
                .sortedBy { it.epochDay }
            if (points.isEmpty()) null else ChartSeries(field.name, points)
        }
    }

    /** Daily intake over [fromDay]..[toDay]. Days with no meal entries are null, never zero. */
    fun nutritionDaily(entries: List<MealEntry>, fromDay: Long, toDay: Long, zone: ZoneId = ZoneId.systemDefault()): List<DailyNutritionPoint> {
        if (toDay < fromDay) return emptyList()
        val byDay = entries.groupBy { NutritionDates.epochDayOf(it.loggedAt, zone) }
        return (fromDay..toDay).map { day ->
            val list = byDay[day]
            if (list.isNullOrEmpty()) DailyNutritionPoint(day, null, null)
            else DailyNutritionPoint(day, list.sumOf { it.nutrients.kcal.toDouble() }.toFloat(), list.sumOf { it.nutrients.protein.toDouble() }.toFloat())
        }
    }
}

/** "Nice" axis bounds so grid lines land on round numbers. */
data class AxisScale(val min: Float, val max: Float, val step: Float) {
    val ticks: List<Float>
        get() {
            if (step <= 0f) return listOf(min, max)
            val n = ((max - min) / step).roundToInt()
            return (0..n).map { min + it * step }
        }

    companion object {
        fun nice(dataMin: Float, dataMax: Float, targetTicks: Int = 4): AxisScale {
            var lo = dataMin
            var hi = dataMax
            if (hi - lo < 1e-6f) {
                val pad = maxOf(abs(lo) * 0.02f, 1f)
                lo -= pad; hi += pad
            }
            val rawStep = (hi - lo) / targetTicks.coerceAtLeast(1)
            val magnitude = 10.0.pow(floor(log10(rawStep.toDouble())))
            val residual = rawStep / magnitude
            val niceResidual = when {
                residual <= 1.0 -> 1.0
                residual <= 2.0 -> 2.0
                residual <= 2.5 -> 2.5
                residual <= 5.0 -> 5.0
                else -> 10.0
            }
            val step = (niceResidual * magnitude).toFloat()
            val min = floor(lo / step) * step
            var max = ceil(hi / step) * step
            if (max - min < step) max = min + step
            return AxisScale(min, max, step)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Comparisons
// ---------------------------------------------------------------------------------------------------------------------

object MeasurementComparison {
    /** One row per field measured in at least one of the two entries. Fields measured in neither are left out. */
    fun compare(before: BodyMeasurement, after: BodyMeasurement): List<FieldDelta> =
        MeasurementField.values().mapNotNull { f ->
            val b = before[f]
            val a = after[f]
            if (b == null && a == null) null else FieldDelta(f, b, a)
        }
}

/** Finds the recorded value closest to a date (e.g. a photo date), but only when it is really close. */
object NearestRecord {
    const val DEFAULT_MAX_GAP_DAYS = 14L

    fun weight(entries: List<WeightEntry>, epochDay: Long, maxGapDays: Long = DEFAULT_MAX_GAP_DAYS): WeightEntry? =
        entries
            .filter { abs(it.epochDay - epochDay) <= maxGapDays }
            .minWithOrNull(compareBy({ abs(it.epochDay - epochDay) }, { -it.measuredAt }))

    /** The closest recorded value of [field] and the day it was recorded, within [maxGapDays]. */
    fun measurement(
        measurements: List<BodyMeasurement>,
        field: MeasurementField,
        epochDay: Long,
        maxGapDays: Long = DEFAULT_MAX_GAP_DAYS
    ): Pair<Long, Float>? =
        measurements
            .filter { it[field] != null && abs(it.epochDay - epochDay) <= maxGapDays }
            .minWithOrNull(compareBy({ abs(it.epochDay - epochDay) }, { -it.measuredAt }))
            ?.let { it.epochDay to it[field]!! }
}
