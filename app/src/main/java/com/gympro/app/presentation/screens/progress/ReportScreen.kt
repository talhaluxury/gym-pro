package com.gympro.app.presentation.screens.progress

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gympro.app.R
import com.gympro.app.domain.logic.NutritionDates
import com.gympro.app.domain.model.ReportSection
import com.gympro.app.presentation.components.ChoicePill
import com.gympro.app.presentation.components.GymSurfaceCard
import com.gympro.app.presentation.components.PrimaryButton
import com.gympro.app.presentation.components.SecondaryButton
import com.gympro.app.presentation.components.SectionHeader
import com.gympro.app.presentation.theme.GymColors

@Composable
fun ReportGeneratorScreen(onBack: () -> Unit, vm: ReportViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val screenWidthPx = with(density) { (LocalConfiguration.current.screenWidthDp.dp - 40.dp).roundToPx() }
    val f = s.form
    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri -> if (uri != null) vm.saveTo(uri) }
    val savedMsg = stringResource(R.string.report_saved)
    val saveFailedMsg = stringResource(R.string.report_save_failed)
    val shareFailedMsg = stringResource(R.string.report_share_failed)
    var toast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(s.message) {
        toast = when (s.message) {
            ReportMessage.SAVED -> savedMsg
            ReportMessage.SAVE_FAILED -> saveFailedMsg
            ReportMessage.SHARE_FAILED -> shareFailedMsg
            null -> null
        }
        if (s.message != null) vm.clearMessage()
    }

    ProgressPage(stringResource(R.string.report_title), onBack) {
        Text(stringResource(R.string.report_intro), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)

        SectionHeader(stringResource(R.string.report_period_title))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ReportPeriod.values().toList()) { p -> ChoicePill(stringResource(p.labelRes()), f.period == p, { vm.setPeriod(p) }) }
        }
        if (f.period == ReportPeriod.CUSTOM) {
            val today = NutritionDates.today()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField(stringResource(R.string.report_start_period), f.customFrom ?: today, { vm.setCustomFrom(it) }, Modifier.weight(1f))
                DateField(stringResource(R.string.report_end_period), f.customTo ?: today, { vm.setCustomTo(it) }, Modifier.weight(1f))
            }
        }

        SectionHeader(stringResource(R.string.report_sections))
        GymSurfaceCard {
            Column {
                ReportSection.values().forEach { sec ->
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.toggleSection(sec) }.heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(sec in f.sections, { vm.toggleSection(sec) }, colors = CheckboxDefaults.colors(checkedColor = GymColors.Purple))
                        Text(stringResource(sec.labelRes()), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        if (ReportSection.PHOTOS in f.sections) {
            SectionHeader(stringResource(R.string.report_pick_photos))
            Text(stringResource(R.string.report_photos_warning), style = MaterialTheme.typography.bodySmall, color = GymColors.Orange)
            if (s.photos.isEmpty()) {
                Text(stringResource(R.string.report_no_photos_saved), style = MaterialTheme.typography.bodyMedium, color = GymColors.TextSecondary)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(s.photos, key = { it.id }) { p ->
                        val on = p.id in f.selectedPhotoIds
                        Box(
                            Modifier.size(width = 90.dp, height = 120.dp).clip(RoundedCornerShape(12.dp))
                                .then(if (on) Modifier.border(3.dp, GymColors.Orange, RoundedCornerShape(12.dp)) else Modifier)
                                .clickable { vm.togglePhoto(p.id) }
                        ) {
                            PrivatePhoto(p.filePath, p.fileExists, Modifier.size(width = 90.dp, height = 120.dp), maxEdge = 300)
                            if (on) Icon(Icons.Filled.CheckCircle, null, tint = GymColors.Orange, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp))
                        }
                    }
                }
                Text(stringResource(R.string.report_photos_selected, f.selectedPhotoIds.size), style = MaterialTheme.typography.labelMedium, color = GymColors.TextSecondary)
            }
        }

        PrimaryButton(
            stringResource(R.string.report_generate), enabled = f.sections.isNotEmpty(), loading = s.generating,
            onClick = { vm.generate(context, screenWidthPx) }, leadingIcon = Icons.Filled.PictureAsPdf
        )
        if (f.sections.isEmpty()) Text(stringResource(R.string.report_pick_section), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        if (s.failed) ErrorText(stringResource(R.string.report_failed))
        toast?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = GymColors.Orange) }

        val file = s.file
        if (file != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PrimaryButton(stringResource(R.string.report_share), onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, vm.shareUri(file))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try { context.startActivity(Intent.createChooser(send, null)) } catch (e: ActivityNotFoundException) { vm.shareFailed() }
                }, leadingIcon = Icons.Filled.Share, modifier = Modifier.weight(1f))
                SecondaryButton(stringResource(R.string.report_save), onClick = { saveLauncher.launch(file.name) }, leadingIcon = Icons.Filled.Save, modifier = Modifier.weight(1f))
            }
            SectionHeader(stringResource(R.string.report_preview))
            s.pages.forEachIndexed { i, page ->
                Image(
                    page.asImageBitmap(), contentDescription = stringResource(R.string.report_page, i + 1),
                    modifier = Modifier.fillMaxWidth().aspectRatio(page.width.toFloat() / page.height).background(androidx.compose.ui.graphics.Color.White),
                    contentScale = ContentScale.FillWidth
                )
            }
            Text(stringResource(R.string.report_private_note), style = MaterialTheme.typography.bodySmall, color = GymColors.TextSecondary)
        }
    }
}

private fun ReportPeriod.labelRes(): Int = when (this) {
    ReportPeriod.D30 -> R.string.range_30d
    ReportPeriod.D90 -> R.string.range_90d
    ReportPeriod.D180 -> R.string.range_180d
    ReportPeriod.Y1 -> R.string.range_1y
    ReportPeriod.ALL -> R.string.range_all
    ReportPeriod.CUSTOM -> R.string.report_custom
}
