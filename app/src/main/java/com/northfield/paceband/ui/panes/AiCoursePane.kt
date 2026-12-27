package com.northfield.paceband.ui.panes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.platform.AiAidStationMarker
import com.northfield.paceband.platform.AiCourseFuelAnalysis

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCoursePane(
    aiAnalysis: AiCourseFuelAnalysis?,
    isBusy: Boolean,
    isPro: Boolean,
    useMetric: Boolean,
    onRunAiScan: (bytes: ByteArray?, mimeType: String?, notes: String) -> Unit,
    onApplyAnalysis: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var runnerNotes by remember { mutableStateOf("Mountain 50K course with late climb and 30g isotonic gels") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = readBoundedBytes(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            onRunAiScan(bytes, mime, runnerNotes)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = readBoundedBytes(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            onRunAiScan(bytes, mime, runnerNotes)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("ai_course_pane"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "GEMINI 2.5 FLASH COURSE PARSER",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    if (!isPro) {
                        FilledTonalButton(onClick = onOpenPaywall, modifier = Modifier.sizeIn(minHeight = 40.dp)) {
                            Text("PRO")
                        }
                    }
                }
                Text(
                    text = "Import an elevation profile photo/PDF or gel nutrition label (zero-permission picker) to build aid-station splits and carb targets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = runnerNotes,
                    onValueChange = { runnerNotes = it.take(280) },
                    label = { Text("Course / Gel Notes") },
                    modifier = Modifier.fillMaxWidth().testTag("ai_notes_input"),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = {
                            if (!isPro) {
                                onOpenPaywall()
                            } else {
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        },
                        modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("ai_pick_image_button"),
                    ) {
                        Text("Pick Photo")
                    }
                    FilledTonalButton(
                        onClick = {
                            if (!isPro) {
                                onOpenPaywall()
                            } else {
                                pdfPicker.launch(arrayOf("application/pdf", "image/*"))
                            }
                        },
                        modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("ai_pick_pdf_button"),
                    ) {
                        Text("Pick PDF")
                    }
                    Button(
                        onClick = {
                            if (!isPro) onOpenPaywall() else onRunAiScan(null, null, runnerNotes)
                        },
                        enabled = !isBusy,
                        modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("ai_analyze_sample_button"),
                    ) {
                        Text("Analyze Sample 50K")
                    }
                }
                if (isBusy) {
                    CircularProgressIndicator(modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        if (aiAnalysis != null) {
            item {
                AiResultSummaryCard(
                    analysis = aiAnalysis,
                    useMetric = useMetric,
                    onApplyAnalysis = onApplyAnalysis,
                )
            }
            items(aiAnalysis.aidStations, key = { it.kmMarker }) { marker ->
                AiAidStationRow(marker = marker)
            }
        }
    }
}

@Composable
private fun AiResultSummaryCard(
    analysis: AiCourseFuelAnalysis,
    useMetric: Boolean,
    onApplyAnalysis: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.medium)
            .border(1.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = analysis.courseTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "${UnitFormatters.formatDistance(analysis.distanceMeters, useMetric)} · " +
                "Fuel ${analysis.carbGramsPerHour}g/hr · ${analysis.fluidMlPerHour}mL/hr · ${analysis.sodiumMgPerHour}mg/hr",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = analysis.gelProductSummary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Button(
            onClick = onApplyAnalysis,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("ai_apply_plan_button"),
        ) {
            Text("Apply to Active Race Plan")
        }
    }
}

@Composable
private fun AiAidStationRow(marker: AiAidStationMarker) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "KM ${UnitFormatters.formatDecimal(marker.kmMarker, 1)} · ${marker.name}",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = marker.recommendedPaceNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = UnitFormatters.formatSignedPercent(marker.gradePercent),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun readBoundedBytes(context: android.content.Context, uri: Uri): ByteArray? = runCatching {
    val maxBytes = 8 * 1024 * 1024
    context.contentResolver.openInputStream(uri)?.use { stream ->
        val buffer = stream.readBytes()
        if (buffer.size <= maxBytes) buffer else buffer.copyOf(maxBytes)
    }
}.getOrNull()
