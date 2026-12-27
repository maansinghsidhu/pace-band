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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.northfield.paceband.BuildConfig
import com.northfield.paceband.R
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
            Text(stringResource(R.string.action_export), style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("export_close_button"),
            ) { Text(stringResource(R.string.action_done)) }
        }
        Text(
            text = stringResource(R.string.export_sheet_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(
            onClick = onCopyCsv,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_copy_csv_button"),
        ) { Text(stringResource(R.string.export_copy_csv_full)) }
        FilledTonalButton(
            onClick = onShareSummary,
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_share_summary_button"),
        ) { Text(stringResource(R.string.export_share_strategy_full)) }
        HorizontalDivider()
        Button(
            onClick = { if (isPro) onPrintWristBand() else onOpenPaywall() },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_print_wrist_band_button"),
        ) {
            val labelRes = if (isPro) R.string.action_print_wrist_band else R.string.export_unlock_wrist_band
            Text(stringResource(labelRes))
        }
        OutlinedButton(
            onClick = { if (isPro) onPrintCoachBriefing() else onOpenPaywall() },
            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = 48.dp).testTag("export_print_coach_button"),
        ) { Text(stringResource(R.string.action_print_coach_sheet)) }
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
            Text(stringResource(R.string.pro_title), style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("sheet_close_button"),
            ) { Text(stringResource(R.string.action_done)) }
        }
        Text(
            text = stringResource(R.string.pro_subtitle),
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
        ) { Text(stringResource(R.string.action_restore_purchases)) }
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
            Text(stringResource(R.string.action_select))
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
            Text(stringResource(R.string.pro_preview_toggle), style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.pro_preview_subtitle),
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
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_close_button"),
            ) { Text(stringResource(R.string.action_done)) }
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
            Text(stringResource(R.string.settings_privacy_policy))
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
    Text(
        text = stringResource(R.string.settings_theme_mode),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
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
        Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyLarge)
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
        text = stringResource(R.string.settings_cloud_sync_header),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    Text(
        text = cloudSync.signedInEmail?.let { stringResource(R.string.settings_signed_in_fmt, it) }
            ?: stringResource(R.string.settings_not_signed_in),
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
                Text(stringResource(R.string.action_sign_in_google))
            }
        } else {
            Button(
                onClick = onSyncNow,
                enabled = !cloudSync.isBusy && isPro,
                modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_sync_now_button"),
            ) {
                Text(stringResource(R.string.action_sync_now))
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Text(stringResource(R.string.action_sign_out))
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
                    onReportMessage(context.getString(R.string.msg_backup_exported))
                }.onFailure { err ->
                    onReportMessage(
                        context.getString(R.string.msg_backup_export_failed_fmt, err.message ?: "I/O error"),
                    )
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
                onReportMessage(context.getString(R.string.msg_backup_import_rejected))
            } else if (raw.isNotBlank()) {
                onImportJson(raw)
            }
        }
    }

    Text(
        text = stringResource(R.string.settings_backup_header),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { exportLauncher.launch("paceband-backup.json") },
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_export_json_button"),
        ) {
            Text(stringResource(R.string.settings_backup_export))
        }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json")) },
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("settings_import_json_button"),
        ) {
            Text(stringResource(R.string.settings_backup_import))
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
    val defaultName = stringResource(R.string.dialog_new_plan_default_name)
    var name by rememberSaveable { mutableStateOf(defaultName) }
    var selectedPresetName by rememberSaveable { mutableStateOf(RacePreset.MARATHON.name) }
    val selectedPreset = RacePreset.entries.find { it.name == selectedPresetName } ?: RacePreset.MARATHON
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_new_plan)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text(stringResource(R.string.dialog_race_name_label)) },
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
                                name = context.getString(R.string.dialog_strategy_name_fmt, preset.label)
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
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
