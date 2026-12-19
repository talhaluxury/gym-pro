package com.gympro.app.presentation.screens.progress

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gympro.app.R
import com.gympro.app.domain.logic.AxisScale
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.ChartPoint
import com.gympro.app.domain.model.LengthUnit
import com.gympro.app.domain.model.WeightUnit
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymTopBar
import com.gympro.app.presentation.theme.GymColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

// ---------------------------------------------------------------------------------------------------------------------
// Dates
// ---------------------------------------------------------------------------------------------------------------------

/** Formats an epoch day with the app language's medium date style. */
@Composable
fun rememberDateFormatter(style: FormatStyle = FormatStyle.MEDIUM): (Long) -> String {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return remember(locale, style) {
        val f = DateTimeFormatter.ofLocalizedDate(style).withLocale(locale)
        val fn: (Long) -> String = { day -> f.format(LocalDate.ofEpochDay(day)) }
        fn
    }
}

private const val DAY_MILLIS = 86_400_000L

/**
 * Material date picker working on epoch days. The picker itself speaks UTC midnight milliseconds, so the conversion is exact
 * in every time zone. Days after today are clamped to today (entries are never dated in the future).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymDatePickerDialog(initialEpochDay: Long, onConfirm: (Long) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay * DAY_MILLIS)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val picked = state.selectedDateMillis?.let { Math.floorDiv(it, DAY_MILLIS) } ?: initialEpochDay
                onConfirm(picked.coerceAtMost(NutritionDates.today()))
            }) { Text(stringResource(R.string.action_ok), color = GymColors.Orange) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = GymColors.TextSecondary) } }
    ) { DatePicker(state = state) }
}

/** Tappable date row that opens [GymDatePickerDialog]. */
@Composable
fun DateField(label: String, epochDay: Long, onChange: (Long) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val format = rememberDateFormatter()
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = GymColors.PurpleLight)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            Text(format(epochDay), style = MaterialTheme.typography.titleMedium)
        }
    }
    if (open) GymDatePickerDialog(epochDay, { onChange(it); open = false }, { open = false })
}

// ---------------------------------------------------------------------------------------------------------------------
// Units
// ---------------------------------------------------------------------------------------------------------------------

@Composable
fun WeightUnitToggle(selected: WeightUnit, onSelect: (WeightUnit) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoicePill(stringResource(R.string.unit_kg), selected == WeightUnit.KG, { onSelect(WeightUnit.KG) }, Modifier.weight(1f))
        ChoicePill(stringResource(R.string.unit_lb), selected == WeightUnit.LB, { onSelect(WeightUnit.LB) }, Modifier.weight(1f))
    }
}

@Composable
fun LengthUnitToggle(selected: LengthUnit, onSelect: (LengthUnit) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoicePill(stringResource(R.string.unit_cm), selected == LengthUnit.CM, { onSelect(LengthUnit.CM) }, Modifier.weight(1f))
        ChoicePill(stringResource(R.string.unit_in), selected == LengthUnit.IN, { onSelect(LengthUnit.IN) }, Modifier.weight(1f))
    }
}

@Composable
fun weightUnitLabel(unit: WeightUnit): String = stringResource(if (unit == WeightUnit.KG) R.string.unit_kg else R.string.unit_lb)

@Composable
fun lengthUnitLabel(unit: LengthUnit): String = stringResource(if (unit == LengthUnit.CM) R.string.unit_cm else R.string.unit_in)

// ---------------------------------------------------------------------------------------------------------------------
// Layout helper
// ---------------------------------------------------------------------------------------------------------------------

/** Title bar with back arrow + a scrolling column with the app's standard 20dp gutters. */
@Composable
fun ProgressPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        GymTopBar(title, onBack = onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun ErrorText(text: String?, modifier: Modifier = Modifier) {
    if (text != null) Text(text, style = MaterialTheme.typography.bodySmall, color = GymColors.Error, modifier = modifier)
}

// ---------------------------------------------------------------------------------------------------------------------
// Private photos
// ---------------------------------------------------------------------------------------------------------------------

private object PhotoBitmapCache {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt().coerceAtLeast(4 * 1024)) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
}

private fun decodeSampled(path: String, maxEdge: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxEdge && bounds.outHeight / (sample * 2) >= maxEdge) sample *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()

/** Loads a private progress photo off the main thread, down-sampled to about [maxEdge] px. No image library, no network. */
@Composable
fun PrivatePhoto(
    path: String,
    exists: Boolean,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    contentScale: ContentScale = ContentScale.Crop,
    maxEdge: Int = 600
) {
    val bitmap by produceState<Bitmap?>(initialValue = PhotoBitmapCache.get("$path@$maxEdge"), path, exists, maxEdge) {
        if (!exists) { value = null; return@produceState }
        val key = "$path@$maxEdge"
        value = PhotoBitmapCache.get(key) ?: withContext(Dispatchers.IO) { decodeSampled(path, maxEdge) }?.also { PhotoBitmapCache.put(key, it) }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(bmp.asImageBitmap(), contentDescription = contentDescription, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(Color.White.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            if (!exists) Icon(Icons.Filled.BrokenImage, contentDescription = stringResource(R.string.photo_file_missing), tint = GymColors.TextSecondary)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Date-scaled line chart
// ---------------------------------------------------------------------------------------------------------------------

data class LineSeries(val label: String, val color: Color, val points: List<ChartPoint>)

/**
 * Line chart whose x axis is the REAL calendar date: a gap of three weeks without data is a gap on the axis, nothing is
 * interpolated or invented. Needs at least one series with two points to draw a line (callers show an empty state otherwise).
 * Time always runs left to right, also in Urdu. Tap or drag to read a value.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
@Composable
fun DateLineChart(
    series: List<LineSeries>,
    formatValue: (Float) -> String,
    formatDate: (Long) -> String,
    modifier: Modifier = Modifier,
    chartHeight: androidx.compose.ui.unit.Dp = 200.dp
) {
    val all = series.flatMap { it.points }
    if (all.isEmpty()) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        val measurer = rememberTextMeasurer()
        val axisStyle = TextStyle(color = GymColors.TextSecondary, fontSize = 10.sp)
        val minDay = all.minOf { it.epochDay }
        val maxDay = all.maxOf { it.epochDay }
        val span = (maxDay - minDay).coerceAtLeast(1L)
        val scale = remember(all) { AxisScale.nice(all.minOf { it.value }, all.maxOf { it.value }) }
        val days = remember(all) { all.map { it.epochDay }.distinct().sorted() }
        var selected by remember(series) { mutableStateOf<Long?>(null) }
        val gridColor = Color.White.copy(alpha = 0.08f)

        Column(modifier.fillMaxWidth()) {
            // Reading of the selected day (or a hint).
            val sel = selected
            Column(Modifier.fillMaxWidth().height(44.dp), verticalArrangement = Arrangement.Center) {
                if (sel == null) {
                    Text(stringResource(R.string.chart_tap_hint), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
                } else {
                    Text(formatDate(sel), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        series.forEach { s ->
                            val p = s.points.firstOrNull { it.epochDay == sel }
                            if (p != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(s.color))
                                    Text(
                                        if (s.label.isEmpty()) formatValue(p.value) else "${s.label}: ${formatValue(p.value)}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
            val labelWidthPx = remember(scale) {
                scale.ticks.maxOf { measurer.measure(formatValue(it), axisStyle).size.width }.toFloat()
            }
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
                    .pointerInput(days) {
                        detectTapGestures { offset -> selected = nearestDay(offset.x, size.width.toFloat(), labelWidthPx, minDay, span, days) }
                    }
                    .pointerInput(days) {
                        detectHorizontalDragGestures { change, _ -> selected = nearestDay(change.position.x, size.width.toFloat(), labelWidthPx, minDay, span, days) }
                    }
            ) {
                val left = labelWidthPx + 8.dp.toPx()
                val right = size.width - 6.dp.toPx()
                val top = 8.dp.toPx()
                val bottom = size.height - 6.dp.toPx()
                fun px(day: Long) = left + (day - minDay).toFloat() / span * (right - left)
                fun py(v: Float) = bottom - (v - scale.min) / (scale.max - scale.min) * (bottom - top)

                scale.ticks.forEach { t ->
                    val yy = py(t)
                    drawLine(gridColor, Offset(left, yy), Offset(right, yy), strokeWidth = 1.dp.toPx())
                    val layout = measurer.measure(formatValue(t), axisStyle)
                    drawText(measurer, formatValue(t), Offset(0f, yy - layout.size.height / 2f), axisStyle)
                }
                series.forEach { s ->
                    if (s.points.size >= 2) {
                        val path = Path()
                        s.points.forEachIndexed { i, p -> if (i == 0) path.moveTo(px(p.epochDay), py(p.value)) else path.lineTo(px(p.epochDay), py(p.value)) }
                        drawPath(path, s.color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    s.points.forEach { p -> drawCircle(s.color, radius = if (p.epochDay == selected) 6.dp.toPx() else 3.dp.toPx(), center = Offset(px(p.epochDay), py(p.value))) }
                }
                selected?.let { day -> drawLine(Color.White.copy(alpha = 0.25f), Offset(px(day), top), Offset(px(day), bottom), strokeWidth = 1.dp.toPx()) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDate(minDay), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                if (maxDay != minDay) Text(formatDate(maxDay), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            }
            if (series.size > 1) {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    series.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(s.color))
                            Text(s.label, style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

private fun nearestDay(x: Float, width: Float, labelWidthPx: Float, minDay: Long, span: Long, days: List<Long>): Long? {
    if (days.isEmpty()) return null
    val left = labelWidthPx + 24f
    val right = width - 12f
    val day = minDay + ((x - left) / (right - left).coerceAtLeast(1f) * span)
    return days.minByOrNull { kotlin.math.abs(it - day) }
}

/** A simple "tile" used for statistics: big value + small caption. */
@Composable
fun StatTile(value: String, caption: String, modifier: Modifier = Modifier, valueColor: Color = GymColors.TextPrimary) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor, maxLines = 1)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
    }
}

@Composable
fun FullScreenBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
