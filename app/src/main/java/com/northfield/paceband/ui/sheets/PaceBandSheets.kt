package com.northfield.paceband.ui.sheets

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.northfield.paceband.BuildConfig
import com.northfield.paceband.data.local.ThemeMode
import com.northfield.paceband.domain.ExportSanitizer
import com.northfield.paceband.domain.RacePreset
import com.northfield.paceband.platform.BillingSku
import com.northfield.paceband.platform.CloudSyncState
import com.northfield.paceband.platform.EntitlementState
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlinx.coroutines.launch

@Composable
private fun SwissBottomSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

@Composable
fun ExportPrintSheet(
    isPro: Boolean,
    onCopyCsv: () -> Unit,
    onShareSummary: () -> Unit,
    onPrintWristBand: () -> Unit,
    onPrintCoachBriefing: () -> Unit,
    onOpenPaywall: () -> Unit,
    onDismiss: () -> Unit,
) {
    SwissBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Export & Printable Wrist Band", style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("export_close_button"),
            ) { Text("Done") }
        }
        Text(
            text = "Free tier includes sanitized CSV & clipboard sharing. " +
                "Pro unlocks 1:1 waterproof wrist pace-band PDFs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(
            onClick = onCopyCsv,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_copy_csv_button"),
        ) { Text("Copy Race Splits CSV (Formula-Safe)") }
        FilledTonalButton(
            onClick = onShareSummary,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_share_summary_button"),
        ) { Text("Share Pace & Fuel Strategy") }
        HorizontalDivider()
        Button(
            onClick = { if (isPro) onPrintWristBand() else onOpenPaywall() },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_print_wrist_band_button"),
        ) {
            Text(if (isPro) "Print 1:1 Wrist Pace-Band PDF" else "Unlock Pro for 1:1 Wrist Pace-Band PDF")
        }
        OutlinedButton(
            onClick = { if (isPro) onPrintCoachBriefing() else onOpenPaywall() },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_print_coach_button"),
        ) { Text("Print Coach Briefing PDF (Pro)") }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
fun PaywallSheet(
    entitlement: EntitlementState,
    activity: Activity?,
    onPurchase: (Activity, BillingSku) -> Unit,
    onRestore: () -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    SwissBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("PaceBand Pro", style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("sheet_close_button"),
            ) { Text("Done") }
        }
        Text(
            text = "Waterproof 1:1 wrist pace-band PDFs, Gemini 2.5 Flash course & gel scanner, " +
                "multi-season VDOT, heat/altitude derating, unlimited plans, and Firestore sync.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BillingSku.entries.forEach { sku ->
            SkuCardRow(
                sku = sku,
                price = entitlement.skuPrices[sku] ?: sku.fallbackPrice,
                enabled = activity != null,
                onClick = { activity?.let { onPurchase(it, sku) } },
            )
        }
        OutlinedButton(
            onClick = onRestore,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("restore_purchases_button"),
        ) { Text("Restore Google Play Purchases") }
        if (BuildConfig.DEBUG) {
            HorizontalDivider()
            ProPreviewSwitchRow(
                checked = entitlement.isProPreviewEnabled,
                onCheckedChange = onToggleProPreview,
                testTag = "pro_preview_switch",
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Composable
private fun SkuCardRow(
    sku: BillingSku,
    price: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cardBorder = if (sku == BillingSku.YEARLY) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .border(1.dp, cardBorder, MaterialTheme.shapes.medium)
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(sku.title, style = MaterialTheme.typography.titleSmall)
            Text(price, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("buy_${sku.productId}"),
        ) {
            Text("Select")
        }
    }
}

@Composable
private fun ProPreviewSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Debug / QA Pro Preview Mode", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Preview Pro features offline without Play Store billing",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
fun SettingsSyncSheet(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    isPro: Boolean,
    cloudSync: CloudSyncState,
    activity: Activity?,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSignInGoogle: (Activity) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onToggleProPreview: (Boolean) -> Unit,
    isProPreviewEnabled: Boolean,
    onReportMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    SwissBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Settings & Cloud Sync", style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_close_button"),
            ) { Text("Done") }
        }
        SettingsAppearanceSection(themeMode, dynamicColor, onSelectTheme, onToggleDynamicColor)
        if (BuildConfig.DEBUG) {
            ProPreviewSwitchRow(
                checked = isProPreviewEnabled,
                onCheckedChange = onToggleProPreview,
                testTag = "settings_pro_preview_switch",
            )
        }
        HorizontalDivider()
        SettingsCloudSection(isPro, cloudSync, activity, onSignInGoogle, onSyncNow, onSignOut)
        HorizontalDivider()
        SettingsBackupSection(onExportJson, onImportJson, onReportMessage)
        TextButton(
            onClick = {
                val url = "https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#pace-band"
                runCatching { uriHandler.openUri(url) }
            },
            modifier = Modifier.sizeIn(minHeight = 48.dp),
        ) {
            Text("Privacy Policy (Northfield Software LTD)")
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsAppearanceSection(
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
) {
    Text("Appearance", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeMode.entries.forEach { mode ->
            FilterChip(
                selected = themeMode == mode,
                onClick = { onSelectTheme(mode) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyLarge)
        Switch(checked = dynamicColor, onCheckedChange = onToggleDynamicColor)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCloudSection(
    isPro: Boolean,
    cloudSync: CloudSyncState,
    activity: Activity?,
    onSignInGoogle: (Activity) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    Text(
        text = "Multi-Device Cloud Sync (Pro)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    Text(
        text = cloudSync.signedInEmail?.let { "Signed in: $it" } ?: "Not signed in (100% offline-first)",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (cloudSync.signedInEmail == null) {
            FilledTonalButton(
                onClick = { activity?.let(onSignInGoogle) },
                enabled = activity != null && !cloudSync.isBusy,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_google_signin_button"),
            ) {
                Text("Sign in with Google")
            }
        } else {
            Button(
                onClick = onSyncNow,
                enabled = !cloudSync.isBusy && isPro,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_sync_now_button"),
            ) {
                Text("Sync Cloud Now")
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text("Sign Out")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsBackupSection(
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onReportMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val payload = onExportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open output destination.")
                }.onSuccess {
                    onReportMessage("Exported JSON backup.")
                }.onFailure { err ->
                    onReportMessage("Backup export failed: ${err.message ?: "I/O error"}")
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    readUtf8Bounded(stream, ExportSanitizer.MAX_IMPORT_BYTES)
                }
            }.getOrNull()
            if (raw == null) {
                onReportMessage("Import rejected: file exceeds 1 MB limit or could not be read.")
            } else if (raw.isNotBlank()) {
                onImportJson(raw)
            }
        }
    }

    Text("Local JSON Backup", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { exportLauncher.launch("paceband-backup.json") },
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_export_json_button"),
        ) {
            Text("Export JSON")
        }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json")) },
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_import_json_button"),
        ) {
            Text("Import JSON")
        }
    }
}

private fun readUtf8Bounded(stream: InputStream, maxBytes: Int): String? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    var total = 0
    while (true) {
        val read = stream.read(buf)
        if (read == -1) break
        total += read
        if (total > maxBytes) return null
        out.write(buf, 0, read)
    }
    return out.toByteArray().toString(Charsets.UTF_8)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewPlanDialog(
    onCreate: (name: String, preset: RacePreset) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("Autumn Marathon 42.2K") }
    var selectedPresetName by rememberSaveable { mutableStateOf(RacePreset.MARATHON.name) }
    val selectedPreset = RacePreset.entries.find { it.name == selectedPresetName } ?: RacePreset.MARATHON

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Race Plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Race Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_plan_name_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RacePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPresetName = preset.name
                                name = "${preset.label} Strategy"
                            },
                            label = { Text(preset.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, selectedPreset) },
                modifier = Modifier.testTag("confirm_new_plan_button"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
