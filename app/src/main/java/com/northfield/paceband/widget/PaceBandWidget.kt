package com.northfield.paceband.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.northfield.paceband.MainActivity
import com.northfield.paceband.R
import com.northfield.paceband.data.local.PaceBandDatabase
import com.northfield.paceband.data.local.PreferencesRepository
import com.northfield.paceband.domain.TrainingZoneType
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.domain.VdotEngine
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WidgetSnapshot(
    val planName: String,
    val daysToRace: Long,
    val vdot: Double,
    val goalDuration: String,
    val easyPace: String,
    val thresholdPace: String,
    val intervalPace: String,
)

class PaceBandGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            PaceBandWidgetContent(context, snapshot)
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot = withContext(Dispatchers.IO) {
        val db = PaceBandDatabase.getInstance(context)
        val prefs = PreferencesRepository(context).getSnapshot()
        val plans = db.paceBandDao().getAllRacePlans()
        val plan = plans.find { it.id == prefs.activePlanId } ?: plans.firstOrNull()

        val vdot = plan?.vdot ?: prefs.lastVdot
        val useMetric = plan?.useMetric ?: prefs.useMetric
        val zones = VdotEngine.trainingZones(vdot)
        val easy = zones.first { it.type == TrainingZoneType.EASY }
        val threshold = zones.first { it.type == TrainingZoneType.THRESHOLD }
        val interval = zones.first { it.type == TrainingZoneType.INTERVAL }
        val daysRemaining = if (plan != null) {
            (plan.raceDateEpochDays - LocalDate.now().toEpochDay()).coerceAtLeast(0L)
        } else {
            42L
        }

        WidgetSnapshot(
            planName = plan?.name ?: context.getString(R.string.dialog_new_plan_default_name),
            daysToRace = daysRemaining,
            vdot = vdot,
            goalDuration = UnitFormatters.formatDuration(plan?.targetTimeSeconds ?: 11_700L),
            easyPace = UnitFormatters.formatPace(easy.fastPaceSecPerKm, useMetric),
            thresholdPace = UnitFormatters.formatPace(threshold.fastPaceSecPerKm, useMetric),
            intervalPace = UnitFormatters.formatPace(interval.fastPaceSecPerKm, useMetric),
        )
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val ids = manager.getGlanceIds(PaceBandGlanceWidget::class.java)
                val widget = PaceBandGlanceWidget()
                ids.forEach { glanceId ->
                    widget.update(context, glanceId)
                }
            }
        }
    }
}

@Composable
private fun PaceBandWidgetContent(context: Context, snapshot: WidgetSnapshot) {
    val bg = ColorProvider(Color(0xFF0E1217))
    val cardBg = ColorProvider(Color(0xFF1A222C))
    val textPrimary = ColorProvider(Color(0xFFF7F5F0))
    val textMuted = ColorProvider(Color(0xFFA8B2BD))
    val orange = ColorProvider(Color(0xFFFF8133))
    val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bg)
            .padding(12.dp)
            .clickable(actionStartActivity(launchIntent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = snapshot.planName,
                    style = TextStyle(color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1,
                )
                Text(
                    text = context.getString(
                        R.string.widget_goal_vdot_fmt,
                        snapshot.goalDuration,
                        UnitFormatters.formatDecimal(snapshot.vdot, 1),
                    ),
                    style = TextStyle(color = textMuted, fontSize = 11.sp),
                    maxLines = 1,
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "T-${snapshot.daysToRace}d",
                style = TextStyle(color = orange, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(cardBg)
                .padding(8.dp),
        ) {
            WidgetZoneCell(
                context.getString(R.string.widget_zone_easy),
                snapshot.easyPace,
                textMuted,
                textPrimary,
                GlanceModifier.defaultWeight(),
            )
            WidgetZoneCell(
                context.getString(R.string.widget_zone_thresh),
                snapshot.thresholdPace,
                textMuted,
                orange,
                GlanceModifier.defaultWeight(),
            )
            WidgetZoneCell(
                context.getString(R.string.widget_zone_intvl),
                snapshot.intervalPace,
                textMuted,
                textPrimary,
                GlanceModifier.defaultWeight(),
            )
        }
    }
}

@Composable
private fun WidgetZoneCell(
    label: String,
    pace: String,
    labelColor: ColorProvider,
    valueColor: ColorProvider,
    modifier: GlanceModifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = label, style = TextStyle(color = labelColor, fontSize = 10.sp, fontWeight = FontWeight.Bold))
        Text(text = pace, style = TextStyle(color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.Bold))
    }
}

class PaceBandWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PaceBandGlanceWidget()
}
