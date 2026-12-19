package com.gympro.app.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import androidx.core.content.FileProvider
import com.gympro.app.R
import com.gympro.app.data.storage.ProgressPhotoStore
import com.gympro.app.domain.logic.AxisScale
import com.gympro.app.domain.logic.ChartBuilder
import com.gympro.app.domain.logic.NumberFormats
import com.gympro.app.domain.logic.UnitConverter
import com.gympro.app.domain.model.ChartPoint
import com.gympro.app.domain.model.ChartRange
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.MeasurementChartGroup
import com.gympro.app.domain.model.MeasurementField
import com.gympro.app.domain.model.ReportSection
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.domain.usecase.ReportData
import com.gympro.app.presentation.screens.progress.labelRes
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * Builds the progress PDF with the framework's android.graphics.pdf.PdfDocument (free, offline, no library).
 * The file is written to the app's private cache; only the user's explicit Share / Save action moves it anywhere.
 * Photos are drawn only when [ReportData.photos] contains them, and that list is filled solely from the user's explicit choice.
 */
@Singleton
class ProgressReportGenerator @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val photoStore: ProgressPhotoStore
) {
    private val reportsDir: File get() = File(appContext.cacheDir, REPORTS_DIR).apply { mkdirs() }

    /** [context] supplies the localized strings (pass the Activity context so the app language is used). */
    suspend fun generate(context: Context, data: ReportData): File? = withContext(Dispatchers.IO) {
        runCatching {
            reportsDir.listFiles()?.forEach { it.delete() } // a previous report (with its private data) is never left behind
            val file = File(reportsDir, "gympro-progress-${data.toEpochDay}.pdf")
            val doc = PdfDocument()
            try {
                ReportPainter(context, doc, data, photoStore).paint()
                FileOutputStream(file).use { doc.writeTo(it) }
            } finally {
                doc.close()
            }
            file
        }.getOrNull()
    }

    fun uriFor(file: File): Uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)

    suspend fun copyTo(file: File, destination: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            appContext.contentResolver.openOutputStream(destination)?.use { out -> file.inputStream().use { it.copyTo(out) } } != null
        }.getOrDefault(false)
    }

    /** Renders up to [maxPages] pages of a generated report as bitmaps for the in-app preview. */
    suspend fun renderPages(file: File, widthPx: Int, maxPages: Int = 12): List<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    (0 until minOf(renderer.pageCount, maxPages)).map { index ->
                        renderer.openPage(index).use { page ->
                            val scale = widthPx.toFloat() / page.width
                            val bmp = Bitmap.createBitmap(widthPx, (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object { const val REPORTS_DIR = "reports" }
}

private class ReportPainter(
    private val context: Context,
    private val doc: PdfDocument,
    private val data: ReportData,
    private val photoStore: ProgressPhotoStore
) {
    private val locale: Locale = context.resources.configuration.locales[0]
    private val rtl = TextUtils.getLayoutDirectionFromLocale(locale) == View.LAYOUT_DIRECTION_RTL
    private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    private val units = data.units

    private val pageW = 595
    private val pageH = 842
    private val margin = 40f
    private val contentW = pageW - 2 * margin
    private val bottomLimit = pageH - 46f

    private var page: PdfDocument.Page? = null
    private var canvas: Canvas = Canvas()
    private var y = margin
    private var pageNumber = 0

    private val ink = Color.parseColor("#1B1F3B")
    private val muted = Color.parseColor("#666C80")
    private val purple = Color.parseColor("#7547F5")
    private val orange = Color.parseColor("#FF8B42")
    private val grid = Color.parseColor("#E3E6EF")

    private fun text(size: Float, color: Int = ink, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        isFakeBoldText = bold
    }

    private val titlePaint = text(22f, ink, true)
    private val headingPaint = text(14f, purple, true)
    private val bodyPaint = text(10.5f)
    private val boldPaint = text(10.5f, ink, true)
    private val mutedPaint = text(9f, muted)

    private fun s(id: Int, vararg args: Any) = context.getString(id, *args)
    private fun date(epochDay: Long) = dateFormat.format(LocalDate.ofEpochDay(epochDay))
    private fun weight(kg: Float) = NumberFormats.weight(kg, units.weight) + " " + s(if (units.weight == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb)
    private fun length(cm: Float) = NumberFormats.length(cm, units.length)
    private fun lengthUnit() = s(if (units.length == LengthUnit.CM) R.string.unit_cm else R.string.unit_in)
    private fun signedWeight(kg: Float) =
        NumberFormats.signed1(UnitConverter.kgToDisplay(kg, units.weight)) + " " + s(if (units.weight == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb)

    // ---- page handling ----

    private fun newPage() {
        finishPage()
        pageNumber++
        val p = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
        page = p
        canvas = p.canvas
        y = margin
    }

    private fun finishPage() {
        val p = page ?: return
        val footer = layout("${s(R.string.report_footer)}  ·  ${s(R.string.report_page, pageNumber)}", mutedPaint, contentW.toInt())
        draw(footer, margin, pageH - 34f)
        doc.finishPage(p)
        page = null
    }

    private fun ensure(h: Float) { if (y + h > bottomLimit) newPage() }

    // ---- text ----

    private fun layout(t: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(t, 0, t.length, paint, width.coerceAtLeast(1))
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.1f)
            .build()

    private fun draw(l: StaticLayout, x: Float, top: Float) {
        canvas.save()
        canvas.translate(x, top)
        l.draw(canvas)
        canvas.restore()
    }

    private fun paragraph(t: String, paint: TextPaint = bodyPaint, after: Float = 6f) {
        val l = layout(t, paint, contentW.toInt())
        ensure(l.height + after)
        draw(l, margin, y)
        y += l.height + after
    }

    private fun heading(t: String) {
        y += 8f
        val l = layout(t, headingPaint, contentW.toInt())
        ensure(l.height + 30f) // never leave a heading alone at the bottom of a page
        draw(l, margin, y)
        y += l.height + 3f
        val line = Paint().apply { color = purple; strokeWidth = 1.2f }
        canvas.drawLine(margin, y, margin + contentW, y, line)
        y += 8f
    }

    /** Label / value row (label on the leading edge). */
    private fun row(label: String, value: String) {
        val labelW = (contentW * 0.55f).toInt()
        val valueW = (contentW * 0.45f).toInt()
        val l = layout(label, bodyPaint, labelW - 6)
        val v = layout(value, boldPaint, valueW)
        val h = max(l.height, v.height).toFloat()
        ensure(h + 4f)
        if (rtl) {
            draw(l, margin + valueW + 6f, y)
            draw(v, margin, y)
        } else {
            draw(l, margin, y)
            draw(v, margin + labelW, y)
        }
        y += h + 4f
    }

    private fun table(headers: List<String>, rows: List<List<String>>, weights: List<Float>) {
        val total = weights.sum()
        val widths = weights.map { contentW * it / total }
        fun xFor(col: Int): Float {
            val before = widths.take(col).sum()
            return if (rtl) margin + contentW - before - widths[col] else margin + before
        }
        fun drawRow(cells: List<String>, paint: TextPaint, background: Int?) {
            val layouts = cells.mapIndexed { i, c -> layout(c, paint, (widths[i] - 8f).toInt()) }
            val h = (layouts.maxOfOrNull { it.height } ?: 0) + 8f
            ensure(h)
            if (background != null) {
                canvas.drawRect(RectF(margin, y, margin + contentW, y + h), Paint().apply { color = background })
            }
            layouts.forEachIndexed { i, l -> draw(l, xFor(i) + 4f, y + 4f) }
            canvas.drawLine(margin, y + h, margin + contentW, y + h, Paint().apply { color = grid; strokeWidth = 0.6f })
            y += h
        }
        drawRow(headers, boldPaint, Color.parseColor("#F0EDFE"))
        rows.forEach { drawRow(it, bodyPaint, null) }
        y += 6f
    }

    // ---- charts (always drawn left-to-right: time runs left to right) ----

    private fun lineChart(series: List<Pair<String, List<ChartPoint>>>, valueOf: (Float) -> Float, color: (Int) -> Int, height: Float = 130f) {
        val all = series.flatMap { it.second }
        if (all.size < 2) return
        val legendH = if (series.size > 1) 14f else 0f
        ensure(height + legendH + 6f)
        val left = margin + 34f
        val right = margin + contentW - 6f
        val top = y + 6f
        val bottom = y + height - 18f
        val minDay = all.minOf { it.epochDay }
        val maxDay = all.maxOf { it.epochDay }
        val spanDays = (maxDay - minDay).coerceAtLeast(1L)
        val scale = AxisScale.nice(all.minOf { valueOf(it.value) }, all.maxOf { valueOf(it.value) })
        val gridPaint = Paint().apply { this.color = grid; strokeWidth = 0.6f }
        val axisText = text(8f, muted)
        scale.ticks.forEach { t ->
            val yy = bottom - (t - scale.min) / (scale.max - scale.min) * (bottom - top)
            canvas.drawLine(left, yy, right, yy, gridPaint)
            canvas.drawText(NumberFormats.decimal1(t), margin, yy + 3f, axisText)
        }
        fun px(day: Long) = left + (day - minDay).toFloat() / spanDays * (right - left)
        fun py(v: Float) = bottom - (valueOf(v) - scale.min) / (scale.max - scale.min) * (bottom - top)
        series.forEachIndexed { i, (_, points) ->
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color(i); strokeWidth = 1.6f; style = Paint.Style.STROKE }
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color(i) }
            val path = Path()
            points.forEachIndexed { j, p -> if (j == 0) path.moveTo(px(p.epochDay), py(p.value)) else path.lineTo(px(p.epochDay), py(p.value)) }
            canvas.drawPath(path, stroke)
            points.forEach { canvas.drawCircle(px(it.epochDay), py(it.value), 2f, dot) }
        }
        canvas.drawText(date(minDay), left, y + height - 4f, axisText)
        val endLabel = date(maxDay)
        canvas.drawText(endLabel, right - axisText.measureText(endLabel), y + height - 4f, axisText)
        y += height
        if (series.size > 1) {
            var x = left
            series.forEachIndexed { i, (name, _) ->
                canvas.drawRect(RectF(x, y + 2f, x + 8f, y + 10f), Paint().apply { this.color = color(i) })
                canvas.drawText(name, x + 11f, y + 10f, axisText)
                x += 11f + axisText.measureText(name) + 14f
            }
            y += legendH
        }
        y += 6f
    }

    private fun barChart(values: List<Float?>, firstLabel: String, lastLabel: String, barColor: Int, target: Float? = null, height: Float = 100f) {
        if (values.all { it == null }) return
        ensure(height + 8f)
        val left = margin + 4f
        val right = margin + contentW - 4f
        val top = y + 4f
        val bottom = y + height - 16f
        val maxV = max((values.filterNotNull().maxOrNull() ?: 0f), target ?: 0f).coerceAtLeast(1f) * 1.1f
        val slot = (right - left) / values.size
        val barW = (slot * 0.62f).coerceAtLeast(1.5f)
        val bar = Paint().apply { color = barColor }
        val stub = Paint().apply { color = grid }
        values.forEachIndexed { i, v ->
            val x = left + i * slot + (slot - barW) / 2f
            if (v == null || v <= 0f) canvas.drawRect(RectF(x, bottom - 2f, x + barW, bottom), stub)
            else canvas.drawRect(RectF(x, bottom - v / maxV * (bottom - top), x + barW, bottom), bar)
        }
        if (target != null && target > 0f) {
            val yy = bottom - target / maxV * (bottom - top)
            canvas.drawLine(left, yy, right, yy, Paint().apply { color = orange; strokeWidth = 1f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(4f, 3f), 0f) })
        }
        val axisText = text(8f, muted)
        canvas.drawText(firstLabel, left, y + height - 3f, axisText)
        canvas.drawText(lastLabel, right - axisText.measureText(lastLabel), y + height - 3f, axisText)
        y += height + 6f
    }

    private fun chartTitle(t: String) {
        val l = layout(t, boldPaint, contentW.toInt())
        ensure(l.height + 60f)
        draw(l, margin, y)
        y += l.height + 2f
    }

    // ---- content ----

    fun paint() {
        newPage()
        paragraph(s(R.string.report_title), titlePaint, 4f)
        paragraph(s(R.string.report_period, date(data.fromEpochDay), date(data.toEpochDay)), bodyPaint, 2f)
        paragraph(s(R.string.report_generated, dateFormat.format(java.time.Instant.ofEpochMilli(data.generatedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate())), mutedPaint, 2f)
        paragraph(s(R.string.report_private_note), mutedPaint, 4f)

        val sections = data.request.sections
        if (ReportSection.PROFILE in sections) profileSection()
        if (ReportSection.WEIGHT in sections) weightSection()
        if (ReportSection.MEASUREMENTS in sections) measurementSection()
        if (ReportSection.CHARTS in sections) chartsSection()
        if (ReportSection.WORKOUTS in sections) workoutSection()
        if (ReportSection.NUTRITION in sections) nutritionSection()
        if (ReportSection.PHOTOS in sections) photoSection()

        heading(s(R.string.report_notes_heading))
        paragraph(s(R.string.report_disclaimer), mutedPaint)
        finishPage()
    }

    private fun profileSection() {
        val p = data.profile ?: return
        heading(s(R.string.report_sec_profile))
        p.name?.let { row(s(R.string.report_name), it) }
        p.gender?.let { g ->
            val label = when (g) { "MALE" -> s(R.string.gender_male); "FEMALE" -> s(R.string.gender_female); else -> null }
            if (label != null) row(s(R.string.report_gender), label)
        }
        p.ageYears?.let { row(s(R.string.report_age), it.toString()) }
        p.heightCm?.let { row(s(R.string.report_height), "${length(it)} ${lengthUnit()}") }
        if (p.name == null && p.gender == null && p.ageYears == null && p.heightCm == null) paragraph(s(R.string.report_no_data), mutedPaint)
    }

    private fun weightSection() {
        heading(s(R.string.report_sec_weight))
        val sum = data.weightSummary
        if (sum.count == 0) { paragraph(s(R.string.report_no_data_period), mutedPaint); return }
        data.allTimeStartWeight?.let { row(s(R.string.report_start_all), "${weight(it.weightKg)} (${date(it.epochDay)})") }
        sum.first?.let { row(s(R.string.report_start_period), "${weight(it.weightKg)} (${date(it.epochDay)})") }
        sum.last?.let { row(s(R.string.report_end_period), "${weight(it.weightKg)} (${date(it.epochDay)})") }
        sum.changeKg?.let { row(s(R.string.report_change), signedWeight(it)) }
        data.targetWeightKg?.let { row(s(R.string.report_target), weight(it)) }
        y += 4f
        val shown = data.weights.takeLast(MAX_WEIGHT_ROWS)
        table(
            listOf(s(R.string.report_col_date), s(R.string.report_col_weight)),
            shown.map { listOf(date(it.epochDay), weight(it.weightKg)) },
            listOf(1f, 1f)
        )
        if (data.weights.size > shown.size) paragraph(s(R.string.report_more_entries, data.weights.size - shown.size), mutedPaint)
    }

    private fun measurementSection() {
        heading(s(R.string.report_sec_measurements))
        val list = data.measurements
        if (list.isEmpty()) { paragraph(s(R.string.report_no_data_period), mutedPaint); return }
        val columns = list.takeLast(MAX_MEASUREMENT_COLUMNS)
        val fields = MeasurementField.values().filter { f -> list.any { it[f] != null } }
        val headers = listOf(s(R.string.report_col_measurement)) + columns.map { date(it.epochDay) } + s(R.string.report_col_change)
        val rows = fields.map { f ->
            val series = list.filter { it[f] != null }
            val change = if (series.size >= 2) series.last()[f]!! - series.first()[f]!! else null
            listOf(s(f.labelRes())) +
                columns.map { m -> m[f]?.let { length(it) } ?: "—" } +
                (change?.let { NumberFormats.signed1(UnitConverter.cmToDisplay(it, units.length)) } ?: "—")
        }
        table(headers, rows, listOf(1.6f) + columns.map { 1.1f } + 1f)
        paragraph(s(R.string.report_meas_unit, lengthUnit()), mutedPaint)
    }

    private fun chartsSection() {
        heading(s(R.string.report_sec_charts))
        var drawn = false
        val weightPoints = ChartBuilder.weightPoints(data.weights, ChartRange.ALL, data.toEpochDay)
        if (weightPoints.size >= 2) {
            chartTitle(s(R.string.report_chart_weight))
            lineChart(listOf("" to weightPoints), { UnitConverter.kgToDisplay(it, units.weight) }, { purple })
            drawn = true
        }
        val palette = listOf(purple, orange, Color.parseColor("#35D49A"), Color.parseColor("#5B8DEF"))
        MeasurementChartGroup.values().forEach { group ->
            val series = ChartBuilder.measurementSeries(data.measurements, group, ChartRange.ALL, data.toEpochDay)
            if (series.any { it.points.size >= 2 }) {
                chartTitle(s(R.string.report_chart_measure, s(group.labelRes()), lengthUnit()))
                lineChart(
                    series.map { s(MeasurementField.valueOf(it.key).labelRes()) to it.points },
                    { UnitConverter.cmToDisplay(it, units.length) }, { palette[it % palette.size] }
                )
                drawn = true
            }
        }
        if (ReportSection.WORKOUTS in data.request.sections && data.weeklySessions.any { it > 0 }) {
            chartTitle(s(R.string.report_chart_weekly))
            barChart(data.weeklySessions.map { it.toFloat() }, s(R.string.report_week_first), s(R.string.report_week_last), purple)
            drawn = true
        }
        if (ReportSection.NUTRITION in data.request.sections && data.nutritionDays.any { it.calories != null }) {
            chartTitle(s(R.string.report_chart_calories))
            barChart(data.nutritionDays.map { it.calories }, date(data.nutritionDays.first().epochDay), date(data.nutritionDays.last().epochDay), orange, data.calorieTarget?.toFloat())
            drawn = true
        }
        if (!drawn) paragraph(s(R.string.report_no_chart_data), mutedPaint)
    }

    private fun workoutSection() {
        heading(s(R.string.report_sec_workouts))
        val w = data.workoutSummary
        if (w.sessions == 0) { paragraph(s(R.string.report_no_data_period), mutedPaint); return }
        row(s(R.string.report_sessions), w.sessions.toString())
        row(s(R.string.report_time), s(R.string.report_minutes, w.totalMinutes))
        if (w.totalVolumeKg > 0f) row(s(R.string.report_volume), weight(w.totalVolumeKg))
        w.averagePerWeek?.let { row(s(R.string.report_avg_week), NumberFormats.decimal1(it)) }
    }

    private fun nutritionSection() {
        heading(s(R.string.report_sec_nutrition))
        val n = data.nutritionSummary
        if (n.loggedDays == 0) { paragraph(s(R.string.report_no_data_period), mutedPaint); return }
        row(s(R.string.report_logged_days), s(R.string.report_days_of, n.loggedDays, n.totalDays))
        n.averageCalories?.let { row(s(R.string.report_avg_kcal), s(R.string.unit_value_kcal, NumberFormats.decimal1(it))) }
        n.averageProteinG?.let { row(s(R.string.report_avg_protein), s(R.string.unit_value_g, NumberFormats.decimal1(it))) }
        data.calorieTarget?.let { row(s(R.string.report_kcal_target), s(R.string.unit_value_kcal, it.toString())) }
        data.proteinTarget?.let { row(s(R.string.report_protein_target), s(R.string.unit_value_g, it.toString())) }
        paragraph(s(R.string.report_nutrition_note, n.totalDays), mutedPaint)
    }

    private fun photoSection() {
        heading(s(R.string.report_sec_photos))
        if (data.photos.isEmpty()) { paragraph(s(R.string.report_no_photos), mutedPaint); return }
        val cellW = (contentW - 12f) / 2f
        val cellH = cellW * 1.25f
        data.photos.sortedBy { it.takenAt }.chunked(2).forEach { pair ->
            val captions = pair.map { p -> layout(listOfNotNull(date(p.epochDay), p.note).joinToString("\n"), mutedPaint, cellW.toInt()) }
            val h = cellH + 4f + (captions.maxOfOrNull { it.height } ?: 0) + 10f
            ensure(h)
            pair.forEachIndexed { i, photo ->
                val x = if (rtl) margin + contentW - cellW - i * (cellW + 12f) else margin + i * (cellW + 12f)
                val bmp = decode(photo.filePath, 900)
                if (bmp != null) {
                    // Drawn as they are: scaled to fit, never cropped, filtered or retouched.
                    val scale = minOf(cellW / bmp.width, cellH / bmp.height)
                    val w = bmp.width * scale
                    val hh = bmp.height * scale
                    val dst = RectF(x + (cellW - w) / 2f, y + (cellH - hh) / 2f, x + (cellW + w) / 2f, y + (cellH + hh) / 2f)
                    canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                    bmp.recycle()
                }
                draw(captions[i], x, y + cellH + 4f)
            }
            y += h
        }
    }

    private fun decode(path: String, maxEdge: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxEdge || bounds.outHeight / (sample * 2) >= maxEdge) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    private companion object {
        const val MAX_WEIGHT_ROWS = 40
        const val MAX_MEASUREMENT_COLUMNS = 5
    }
}
