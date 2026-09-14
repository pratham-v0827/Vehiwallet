package com.pratha.vehiwallet.core.export

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.pratha.vehiwallet.domain.model.FuelLog
import java.io.OutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.TimeZone

internal object FuelReportPdf {
    fun write(output: OutputStream, logs: List<FuelLog>, title: String, scope: String, zone: TimeZone) {
        val document = PdfDocument()
        try {
            val pages = Pages(document)
            val numbers = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.US))
            fun number(value: Double) = numbers.format(value)
            try {
                pages.paragraph(title, size = 20f, bold = true)
                pages.paragraph("Scope: $scope")
                pages.paragraph("${logs.size} fuel entries | Time zone: ${zone.id}", size = 10f)
                if (logs.isEmpty()) pages.paragraph("No fuel entries in this scope.")
                logs.forEachIndexed { index, log ->
                    pages.ensureSpace(70)
                    pages.paragraph("${index + 1}. ${FuelReportSerializer.dateText(log.dateMillis, zone)}", bold = true)
                    pages.paragraph("Station: ${log.stationName}")
                    pages.paragraph("Fuel: ${log.fuelType} | Volume: ${number(log.fuelVolume)} L | Full tank: ${if (log.fullTank) "Yes" else "No"}")
                    pages.paragraph("Odometer: ${number(log.odometerReading)} km | Mileage: ${log.mileageValue?.let { "${number(it)} km/L" } ?: "Not available"}")
                    pages.paragraph("Price per L: ${number(log.fuelPrice)} | Total cost: ${number(log.fuelTotalCost)}")
                    pages.paragraph("Location: ${log.location}")
                    pages.paragraph("Notes: ${log.notes}")
                    pages.paragraph("Meter before / after: ${log.meterLevel ?: "—"} / ${log.meterLevelAfter ?: "—"} | Mileage method: ${log.mileageMethod}", size = 9f)
                    pages.paragraph("Gauge trigger: ${log.gaugeTriggerLevel ?: "Default"} | Enabled: ${log.gaugeTriggerEnabled?.toString() ?: "Default"}", size = 9f)
                    pages.paragraph("User: ${log.userName} | ${log.userEmail}", size = 9f)
                    pages.paragraph("Log ID: ${log.id} | User ID: ${log.uid} | Timestamp UTC (ms): ${log.dateMillis}", size = 9f)
                    pages.separator()
                }
            } finally {
                pages.finish()
            }
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    private class Pages(private val document: PdfDocument) {
        private val margin = 40f
        private val top = 64
        private val bottom = 786
        private val width = 515
        private var pageNumber = 0
        private var page: PdfDocument.Page? = null
        private var y = top

        fun ensureSpace(height: Int) {
            if (page == null || bottom - y < height) newPage()
        }

        fun paragraph(text: String, size: Float = 11f, bold: Boolean = false) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(28, 40, 50)
                textSize = size
                typeface = if (bold) Typeface.create("sans-serif", Typeface.BOLD) else Typeface.create("sans-serif", Typeface.NORMAL)
            }
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setLineSpacing(3f, 1f)
                .build()
            val lineBottoms = IntArray(layout.lineCount) { layout.getLineBottom(it) }
            var startLine = 0
            while (startLine < layout.lineCount) {
                ensureSpace(layout.getLineBottom(startLine) - layout.getLineTop(startLine))
                val endLine = lineEndForPage(lineBottoms, startLine, bottom - y)
                check(endLine > startLine) { "A PDF text line exceeds the page height." }
                val sourceTop = layout.getLineTop(startLine)
                val height = layout.getLineBottom(endLine - 1) - sourceTop
                val canvas = checkNotNull(page).canvas
                canvas.save()
                canvas.clipRect(margin, y.toFloat(), margin + width, (y + height).toFloat())
                canvas.translate(margin, (y - sourceTop).toFloat())
                layout.draw(canvas)
                canvas.restore()
                y += height
                startLine = endLine
                if (startLine < layout.lineCount) newPage()
            }
            y += 6
        }

        fun separator() {
            // A full page needs no extra separator or empty trailing page.
            if (page != null && y + 12 <= bottom) {
                val paint = Paint().apply { color = Color.rgb(210, 219, 222); strokeWidth = 0.7f }
                checkNotNull(page).canvas.drawLine(margin, (y + 2).toFloat(), margin + width, (y + 2).toFloat(), paint)
                y += 12
            }
        }

        fun finish() {
            page?.let(document::finishPage)
            page = null
        }

        private fun newPage() {
            finish()
            pageNumber++
            page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            y = top
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(28, 95, 92)
                textSize = 9f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
            val canvas = checkNotNull(page).canvas
            canvas.drawColor(Color.WHITE)
            canvas.drawText("VEHIWALLET  |  FUEL REPORT", margin, 35f, paint)
            paint.typeface = Typeface.DEFAULT
            paint.color = Color.DKGRAY
            canvas.drawText("Page $pageNumber", margin, 815f, paint)
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("Fuel: L  |  Distance: km  |  Costs: stored currency", 555f, 815f, paint)
        }
    }
}
