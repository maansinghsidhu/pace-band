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

data class WristBandPrintRequest(
    val planName: String,
    val targetTimeSeconds: Long,
    val vdot: Double,
    val useMetric: Boolean,
    val splitSummary: SplitPlanSummary,
    val fuelEvents: List<ComputedFuelEvent>,
    val isCoachBriefing: Boolean = false,
)

object WristBandPrintHelper {
    fun printWristBandPdf(activity: Activity, request: WristBandPrintRequest): Boolean {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val jobName = if (request.isCoachBriefing) {
            "PaceBand Coach Sheet - ${request.planName}"
        } else {
            "PaceBand 1-1 Wrist Strip - ${request.planName}"
        }
        val adapter = PaceBandPdfAdapter(activity, request)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        return true
    }

    private class PaceBandPdfAdapter(
        private val context: Context,
        private val request: WristBandPrintRequest,
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null
        private var rowsPerPage = 36

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            val doc = PrintedPdfDocument(context, newAttributes)
            pdfDocument = doc
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val usableHeight = (doc.pageHeight - 108).coerceAtLeast(140)
            rowsPerPage = (usableHeight / 14).coerceAtLeast(8)
            val totalPages = ((request.splitSummary.checkpoints.size + rowsPerPage - 1) / rowsPerPage).coerceAtLeast(1)
            val info = PrintDocumentInfo.Builder("paceband_wrist_strip.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(totalPages)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val doc = pdfDocument
            if (doc == null) {
                callback.onWriteFailed("PDF document not initialized.")
                return
            }
            val chunks = request.splitSummary.checkpoints.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }
            chunks.forEachIndexed { pageIndex, chunk ->
                val page = doc.startPage(pageIndex)
                try {
                    drawDocumentPage(page.canvas, chunk, pageIndex + 1, chunks.size)
                } finally {
                    doc.finishPage(page)
                }
            }
            runCatching {
                FileOutputStream(destination.fileDescriptor).use { out -> doc.writeTo(out) }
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

        private fun drawDocumentPage(
            canvas: Canvas,
            rows: List<ComputedSplitCheckpoint>,
            pageNumber: Int,
            totalPages: Int,
        ) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 13f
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
            val stripWidth = if (request.isCoachBriefing) canvas.width - margin * 2 else 210f
            val unitLabel = if (request.useMetric) "KM" else "MI"
            val title = if (request.isCoachBriefing) {
                "PACEBAND COACH // ${request.planName} ($pageNumber/$totalPages)"
            } else {
                "PACEBAND 1:1 WRIST STRIP ($pageNumber/$totalPages)"
            }
            val goalTxt = UnitFormatters.formatDuration(request.targetTimeSeconds)
            val vdotTxt = UnitFormatters.formatDecimal(request.vdot, 1)
            val deltaTxt = UnitFormatters.formatSignedDuration(request.splitSummary.negativeSplitDeltaSeconds)

            canvas.drawText(title, margin, margin, titlePaint)
            canvas.drawText("GOAL $goalTxt | VDOT $vdotTxt | DELTA $deltaTxt", margin, margin + 16f, bodyPaint)

            val boxTop = margin + 26f
            val rowHeight = 14f
            val boxBottom = boxTop + (rows.size + 1) * rowHeight + 8f

            canvas.drawRect(margin - 6f, boxTop - 6f, margin + stripWidth + 6f, boxBottom + 6f, cutLinePaint)
            canvas.drawRect(margin, boxTop, margin + stripWidth, boxBottom, borderPaint)

            var y = boxTop + 13f
            canvas.drawText("$unitLabel  PACE   ELAPSED   FUEL", margin + 6f, y, titlePaint.apply { textSize = 9f })
            y += rowHeight

            rows.forEach { cp ->
                val marker = if (request.useMetric) {
                    UnitFormatters.formatDecimal(cp.cumulativeDistanceMeters / 1000.0, 1)
                } else {
                    UnitFormatters.formatDecimal(cp.cumulativeDistanceMeters / VdotEngine.METERS_PER_MILE, 1)
                }
                val fuelCue = findFuelCue(cp, request.fuelEvents, request.useMetric)
                val pace = UnitFormatters.formatPaceShort(cp.targetPaceSecPerKm, request.useMetric)
                val dur = UnitFormatters.formatDuration(cp.cumulativeSeconds)
                val line = "%-4s %-6s %-8s %s".format(marker, pace, dur, fuelCue)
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
            return when {
                hit == null -> ""
                hit.caffeineMg > 0 -> "GEL+CAF"
                else -> "GEL ${hit.carbsGrams}g"
            }
        }
    }
}
