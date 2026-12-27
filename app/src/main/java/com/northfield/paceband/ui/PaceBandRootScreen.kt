package com.northfield.paceband.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.paceband.R
import com.northfield.paceband.platform.WristBandPrintHelper
import com.northfield.paceband.platform.WristBandPrintRequest
import com.northfield.paceband.ui.components.SplitCurveRibbonCard
import com.northfield.paceband.ui.panes.AiCoursePane
import com.northfield.paceband.ui.panes.FuelPane
import com.northfield.paceband.ui.panes.SplitsPane
import com.northfield.paceband.ui.panes.VdotPane
import com.northfield.paceband.ui.sheets.ExportPrintSheet
import com.northfield.paceband.ui.sheets.NewPlanDialog
import com.northfield.paceband.ui.sheets.PaywallSheet
import com.northfield.paceband.ui.sheets.SettingsSyncSheet

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun PaceBandRootScreen(
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val activeMessage = state.statusMessage ?: state.entitlement.statusMessage ?: state.cloudSync.statusMessage
    LaunchedEffect(activeMessage) {
        if (!activeMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(activeMessage)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .semantics { testTagsAsResourceId = true },
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            if (state.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else {
                WorkspaceBody(
                    state = state,
                    viewModel = viewModel,
                    onCopyCsv = {
                        val csv = viewModel.exportCsvString()
                        copyToClipboard(context, "PaceBand CSV", csv)
                        viewModel.postMessage(context.getString(R.string.msg_copied_csv))
                    },
                    onRequestDeletePlan = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
            }
        }

        ActiveDialogsAndSheets(state, viewModel, context, activity)

        if (showDeleteConfirm && state.activePlan != null) {
            DeletePlanConfirmDialog(
                planName = state.activePlan.name,
                onConfirm = {
                    showDeleteConfirm = false
                    viewModel.deleteActivePlan()
                },
                onDismiss = { showDeleteConfirm = false },
            )
        }
    }
}

@Composable
private fun WorkspaceBody(
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
    onCopyCsv: () -> Unit,
    onRequestDeletePlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SwissTopHeaderRail(
            useMetric = state.preferences.useMetric,
            isPro = state.entitlement.isPro,
            onToggleUnit = viewModel::toggleMetricUnit,
            onOpenPaywall = { viewModel.setShowPaywallSheet(true) },
            onOpenExport = { viewModel.setShowExportSheet(true) },
            onOpenSettings = { viewModel.setShowSettingsSheet(true) },
        )

        PlanSelectorStrip(
            plans = state.plans,
            activePlanId = state.activePlan?.id,
            onSelectPlan = viewModel::selectPlan,
            onNewPlan = { viewModel.setShowNewPlanDialog(true) },
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            if (maxWidth >= 600.dp) {
                ExpandedSplitWorkspace(state, viewModel, onCopyCsv, onRequestDeletePlan)
            } else {
                CompactTimelineWorkspace(state, viewModel, onCopyCsv, onRequestDeletePlan)
            }
        }
    }
}

@Composable
private fun ExpandedSplitWorkspace(
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
    onCopyCsv: () -> Unit,
    onRequestDeletePlan: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SplitCurveRibbonCard(
                elevationProfile = state.elevationProfile,
                earlyDeltaSecPerKm = state.activePlan?.earlyDeltaSecPerKm ?: 0.0,
                midDeltaSecPerKm = state.activePlan?.midDeltaSecPerKm ?: 0.0,
                lateDeltaSecPerKm = state.activePlan?.lateDeltaSecPerKm ?: 0.0,
                splitSummary = state.splitSummary,
                useMetric = state.preferences.useMetric,
                onHandlesChanged = viewModel::updateSplitHandles,
            )
        }
        Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PaneSwitcherBar(
                activePane = state.activePane,
                panes = WorkspacePane.entries,
                onSelectPane = viewModel::selectPane,
            )
            ActivePaneContent(
                pane = state.activePane,
                state = state,
                viewModel = viewModel,
                onCopyCsv = onCopyCsv,
                onRequestDeletePlan = onRequestDeletePlan,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CompactTimelineWorkspace(
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
    onCopyCsv: () -> Unit,
    onRequestDeletePlan: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaneSwitcherBar(
            activePane = state.activePane,
            panes = WorkspacePane.entries,
            onSelectPane = viewModel::selectPane,
        )
        if (state.activePane == WorkspacePane.SPLITS || state.activePane == WorkspacePane.FUEL) {
            SplitCurveRibbonCard(
                elevationProfile = state.elevationProfile,
                earlyDeltaSecPerKm = state.activePlan?.earlyDeltaSecPerKm ?: 0.0,
                midDeltaSecPerKm = state.activePlan?.midDeltaSecPerKm ?: 0.0,
                lateDeltaSecPerKm = state.activePlan?.lateDeltaSecPerKm ?: 0.0,
                splitSummary = state.splitSummary,
                useMetric = state.preferences.useMetric,
                onHandlesChanged = viewModel::updateSplitHandles,
            )
        }
        ActivePaneContent(
            pane = state.activePane,
            state = state,
            viewModel = viewModel,
            onCopyCsv = onCopyCsv,
            onRequestDeletePlan = onRequestDeletePlan,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ActivePaneContent(
    pane: WorkspacePane,
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
    onCopyCsv: () -> Unit,
    onRequestDeletePlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (pane) {
        WorkspacePane.SPLITS -> SplitsPane(
            plan = state.activePlan,
            canDelete = state.plans.size > 1,
            splitSummary = state.splitSummary,
            fuelSummary = state.fuelSummary,
            useMetric = state.preferences.useMetric,
            onSelectPreset = viewModel::applyDistancePreset,
            onSelectStrategy = viewModel::applySplitStrategyPreset,
            onAdjustTargetTime = viewModel::updateTargetTime,
            onDeletePlan = onRequestDeletePlan,
            modifier = modifier,
        )
        WorkspacePane.FUEL -> FuelPane(
            plan = state.activePlan,
            fuelSummary = state.fuelSummary,
            useMetric = state.preferences.useMetric,
            onUpdateFuelTargets = viewModel::updateFuelTargets,
            onCopyCsv = onCopyCsv,
            modifier = modifier,
        )
        WorkspacePane.VDOT -> VdotPane(
            computedVdot = state.computedVdot,
            zones = state.trainingZones,
            benchmarks = state.benchmarks,
            activePlan = state.activePlan,
            deratedPace = state.deratedPaceResult,
            useMetric = state.preferences.useMetric,
            isPro = state.entitlement.isPro,
            onComputeVdot = viewModel::calculateVdot,
            onLogBenchmark = viewModel::logVdotBenchmark,
            onUpdateEnvironment = viewModel::updateEnvironment,
            onOpenPaywall = { viewModel.setShowPaywallSheet(true) },
            modifier = modifier,
        )
        WorkspacePane.AI -> AiCoursePane(
            aiAnalysis = state.aiAnalysis,
            isBusy = state.aiBusy,
            isPro = state.entitlement.isPro,
            useMetric = state.preferences.useMetric,
            onRunAiScan = viewModel::runAiCourseScan,
            onApplyAnalysis = viewModel::applyAiAnalysisToActivePlan,
            onOpenPaywall = { viewModel.setShowPaywallSheet(true) },
            modifier = modifier,
        )
    }
}

@Composable
private fun SwissTopHeaderRail(
    useMetric: Boolean,
    isPro: Boolean,
    onToggleUnit: () -> Unit,
    onOpenPaywall: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.brand_header_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = onToggleUnit,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("unit_toggle_button"),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(
                text = stringResource(if (useMetric) R.string.unit_km else R.string.unit_mi),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
        FilledTonalButton(
            onClick = onOpenPaywall,
            modifier = Modifier.sizeIn(minWidth = 54.dp, minHeight = 48.dp).testTag("tier_badge_button"),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Text(
                text = stringResource(if (isPro) R.string.tier_pro else R.string.tier_free),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                color = if (isPro) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(
            onClick = onOpenExport,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("header_export_button"),
        ) {
            Icon(Icons.Outlined.Print, contentDescription = stringResource(R.string.action_export))
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("header_settings_button"),
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.action_settings))
        }
    }
}

@Composable
private fun PlanSelectorStrip(
    plans: List<com.northfield.paceband.data.local.RacePlanEntity>,
    activePlanId: String?,
    onSelectPlan: (String) -> Unit,
    onNewPlan: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        plans.forEach { plan ->
            FilterChip(
                selected = plan.id == activePlanId,
                onClick = { onSelectPlan(plan.id) },
                label = { Text(plan.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("plan_chip_${plan.id}"),
            )
        }
        FilledTonalButton(
            onClick = onNewPlan,
            modifier = Modifier.sizeIn(minHeight = 48.dp).testTag("new_plan_button"),
            contentPadding = PaddingValues(horizontal = 10.dp),
        ) {
            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.action_new_plan))
            Text(stringResource(R.string.action_plan_short), style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun PaneSwitcherBar(
    activePane: WorkspacePane,
    panes: List<WorkspacePane>,
    onSelectPane: (WorkspacePane) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        panes.forEach { pane ->
            FilterChip(
                selected = activePane == pane,
                onClick = { onSelectPane(pane) },
                label = { Text(stringResource(pane.labelRes()), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.testTag("pane_tab_${pane.name.lowercase()}"),
            )
        }
    }
}

@StringRes
private fun WorkspacePane.labelRes(): Int = when (this) {
    WorkspacePane.SPLITS -> R.string.pane_splits
    WorkspacePane.FUEL -> R.string.pane_fuel
    WorkspacePane.VDOT -> R.string.pane_vdot
    WorkspacePane.AI -> R.string.pane_ai
}

@Composable
private fun DeletePlanConfirmDialog(
    planName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_plan_title)) },
        text = { Text(stringResource(R.string.dialog_delete_plan_body, planName)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("confirm_delete_plan_button")) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ActiveDialogsAndSheets(
    state: PaceBandUiState,
    viewModel: PaceBandViewModel,
    context: Context,
    activity: Activity?,
) {
    if (state.showNewPlanDialog) {
        NewPlanDialog(
            onCreate = viewModel::createNewPlan,
            onDismiss = { viewModel.setShowNewPlanDialog(false) },
        )
    }

    if (state.showPaywallSheet) {
        PaywallSheet(
            entitlement = state.entitlement,
            activity = activity,
            onPurchase = viewModel::purchasePro,
            onRestore = viewModel::restorePurchases,
            onToggleProPreview = viewModel::setProPreviewEnabled,
            onDismiss = { viewModel.setShowPaywallSheet(false) },
        )
    }

    if (state.showExportSheet) {
        ExportPrintSheet(
            isPro = state.entitlement.isPro,
            onCopyCsv = {
                copyToClipboard(context, "PaceBand CSV", viewModel.exportCsvString())
                viewModel.setShowExportSheet(false)
                viewModel.postMessage(context.getString(R.string.msg_copied_csv))
            },
            onShareSummary = {
                val summary = viewModel.exportShareText()
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, summary)
                }
                context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_strategy_chooser)))
                viewModel.setShowExportSheet(false)
            },
            onPrintWristBand = {
                triggerWristBandPrint(activity, state, isCoach = false)
                viewModel.setShowExportSheet(false)
            },
            onPrintCoachBriefing = {
                triggerWristBandPrint(activity, state, isCoach = true)
                viewModel.setShowExportSheet(false)
            },
            onOpenPaywall = {
                viewModel.setShowExportSheet(false)
                viewModel.setShowPaywallSheet(true)
            },
            onDismiss = { viewModel.setShowExportSheet(false) },
        )
    }

    if (state.showSettingsSheet) {
        SettingsSyncSheet(
            themeMode = state.preferences.themeMode,
            dynamicColor = state.preferences.dynamicColorEnabled,
            isPro = state.entitlement.isPro,
            cloudSync = state.cloudSync,
            activity = activity,
            onSelectTheme = viewModel::setThemeMode,
            onToggleDynamicColor = viewModel::setDynamicColor,
            onSignInGoogle = viewModel::signInWithGoogle,
            onSyncNow = viewModel::syncCloudNow,
            onSignOut = viewModel::signOutCloud,
            onExportJson = viewModel::exportBackupJson,
            onImportJson = viewModel::importBackupJson,
            onToggleProPreview = viewModel::setProPreviewEnabled,
            isProPreviewEnabled = state.entitlement.isProPreviewEnabled,
            onReportMessage = viewModel::postMessage,
            onDismiss = { viewModel.setShowSettingsSheet(false) },
        )
    }
}

private fun triggerWristBandPrint(
    activity: Activity?,
    state: PaceBandUiState,
    isCoach: Boolean,
) {
    val plan = state.activePlan
    val splits = state.splitSummary
    if (activity != null && plan != null && splits != null) {
        WristBandPrintHelper.printWristBandPdf(
            activity = activity,
            request = WristBandPrintRequest(
                planName = plan.name,
                targetTimeSeconds = plan.targetTimeSeconds,
                vdot = plan.vdot,
                useMetric = state.preferences.useMetric,
                splitSummary = splits,
                fuelEvents = state.fuelSummary?.events.orEmpty(),
                isCoachBriefing = isCoach,
            ),
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
