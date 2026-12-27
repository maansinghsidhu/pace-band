package com.northfield.paceband.platform

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.northfield.paceband.domain.ComputedFuelEvent
import com.northfield.paceband.domain.ComputedSplitCheckpoint
import com.northfield.paceband.domain.SplitPlanSummary
import com.northfield.paceband.domain.UnitFormatters
import com.northfield.paceband.domain.VdotEngine
import java.io.FileOutputStream
import kotlin.math.abs

object WristBandPrintHelper {
    fun printWristBandPdf(
        activity: Activity,
        planName: String,
        targetTimeSeconds: Long,
        vdot: Double,
        useMetric: Boolean,
        splitSummary: SplitPlanSummary,
        fuelEvents: List<ComputedFuelEvent>,
        isCoachBriefing: Boolean = false,
    ): Boolean {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = if (isCoachBriefing) {
            "PaceBand Coach Sheet - $planName"
        } else {
            "PaceBand 1-1 Wrist Strip - $planName"
        }

        val adapter = PaceBandPdfAdapter(
            context = activity,
            planName = planName,
            targetTimeSeconds = targetTimeSeconds,
            vdot = vdot,
            useMetric = useMetric,
            splitSummary = splitSummary,
            fuelEvents = fuelEvents,
            isCoachBriefing = isCoachBriefing,
        )
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        return true
    }

    private class PaceBandPdfAdapter(
        private val context: Context,
        private val planName: String,
        private val targetTimeSeconds: Long,
        private val vdot: Double,
        private val useMetric: Boolean,
        private val splitSummary: SplitPlanSummary,
        private val fuelEvents: List<ComputedFuelEvent>,
        private val isCoachBriefing: Boolean,
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            pdfDocument = PrintedPdfDocument(context, newAttributes)
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("paceband_wrist_strip.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val doc = pdfDocument ?: return
            val page = doc.startPage(0)
            drawDocument(page.canvas)
            doc.finishPage(page)

            runCatching {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
            }.onSuccess {
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            }.onFailure { err ->
                callback.onWriteFailed(err.message)
            }
        }

        override fun onFinish() {
            pdfDocument?.close()
            pdfDocument = null
        }

        private fun drawDocument(canvas: Canvas) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 14f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.DKGRAY
                textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(232, 93, 4)
                textSize = 9.5f
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
            val cutLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(27, 73, 101)
                strokeWidth = 1.2f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 1f
                style = Paint.Style.STROKE
            }

            val margin = 32f
            val stripWidth = if (isCoachBriefing) canvas.width - margin * 2 else 195f
            val unitLabel = if (useMetric) "KM" else "MI"

            canvas.drawText(
                if (isCoachBriefing) "PACEBAND COACH BRIEFING // $planName" else "PACEBAND 1:1 WRIST STRIP",
                margin,
                margin,
                titlePaint,
            )
            canvas.drawText(
                "GOAL ${UnitFormatters.formatDuration(targetTimeSeconds)} | VDOT ${UnitFormatters.formatDecimal(vdot, 1)} | " +
                    "DELTA ${UnitFormatters.formatSignedDuration(splitSummary.negativeSplitDeltaSeconds)}",
                margin,
                margin + 16f,
                bodyPaint,
            )

            val boxTop = margin + 26f
            val rowHeight = 14f
            val maxRows = ((canvas.height - boxTop - 40f) / rowHeight).toInt().coerceAtLeast(8)
            val rows = splitSummary.checkpoints.take(maxRows)
            val boxBottom = boxTop + (rows.size + 1) * rowHeight + 8f

            // Tyvek cut-line around 1:1 wrist strip
            canvas.drawRect(margin - 6f, boxTop - 6f, margin + stripWidth + 6f, boxBottom + 6f, cutLinePaint)
            canvas.drawRect(margin, boxTop, margin + stripWidth, boxBottom, borderPaint)

            var y = boxTop + 13f
            canvas.drawText("$unitLabel  PACE   ELAPSED   FUEL", margin + 6f, y, titlePaint.apply { textSize = 9f })
            y += rowHeight

            rows.forEach { cp ->
                val marker = if (useMetric) {
                    UnitFormatters.formatDecimal(cp.cumulativeDistanceMeters / 1000.0, 1)
                } else {
                    UnitFormatters.formatDecimal(cp.cumulativeDistanceMeters / VdotEngine.METERS_PER_MILE, 1)
                }
                val fuelCue = findFuelCue(cp, fuelEvents, useMetric)
                val line = "%-4s %-6s %-8s %s".format(
                    marker,
                    UnitFormatters.formatPaceShort(cp.targetPaceSecPerKm, useMetric),
                    UnitFormatters.formatDuration(cp.cumulativeSeconds),
                    fuelCue,
                )
                canvas.drawText(line, margin + 6f, y, if (fuelCue.isNotEmpty()) accentPaint else bodyPaint)
                y += rowHeight
            }
        }

        private fun findFuelCue(
            cp: ComputedSplitCheckpoint,
            fuelEvents: List<ComputedFuelEvent>,
            useMetric: Boolean,
        ): String {
            val tol = if (useMetric) 500.0 else 805.0
            val hit = fuelEvents.firstOrNull { abs(it.distanceMarkerMeters - cp.cumulativeDistanceMeters) <= tol }
                ?: return ""
            return if (hit.caffeineMg > 0) "GEL+CAF" else "GEL ${hit.carbsGrams}g"
        }
    }
}
