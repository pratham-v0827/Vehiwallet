package com.pratha.vehiwallet.core.export

import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import com.pratha.vehiwallet.domain.model.*
import java.io.OutputStream

/** Purpose-built receipt renderer; never captures application chrome or controls. */
internal object FuelReceiptWriter {
    private fun layout(text: String, width: Int, size: Float, bold: Boolean = false): StaticLayout {
        require(text.length <= 8000) { "Record text is too long for a receipt." }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 49, 54); textSize = size
            typeface = if(bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setIncludePad(false).build()
    }
    private fun lines(log: FuelLog, interval: FuelInterval, width: Int, scale: Float) =
        listOf(layout("VehiWallet", width, 24f*scale, true), layout("FUEL RECORD", width, 14f*scale, true)) +
            FuelRecordPresentation.rows(log, interval).map { (label, value) -> layout("$label\n$value", width, 12f*scale, label == "Total amount") } +
            layout("Cost/km is a purchase-cost estimate for the previous fuel interval; the latest purchase is excluded.", width, 10f*scale)

    fun png(output: OutputStream, log: FuelLog, interval: FuelInterval) {
        val lines = lines(log, interval, 872, 2f)
        val height = lines.sumOf { it.height + 24 } + 100
        require(height <= 16000) { "Record is too long for an image. Export PDF instead." }
        val bitmap = Bitmap.createBitmap(1000, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap); canvas.drawColor(Color.WHITE)
            val accent = Paint().apply { color = Color.rgb(14,110,106) }
            canvas.drawRect(0f,0f,1000f,12f,accent)
            var y = 50f
            lines.forEach { text ->
                canvas.save(); canvas.translate(64f,y); text.draw(canvas); canvas.restore()
                y += text.height + 24
            }
            check(bitmap.compress(Bitmap.CompressFormat.PNG,100,output)) { "Could not generate receipt image." }
        } finally { bitmap.recycle() }
    }

    fun pdf(output: OutputStream, log: FuelLog, interval: FuelInterval) {
        val document = PdfDocument()
        var page: PdfDocument.Page? = null
        var number = 0
        var y = 40
        fun nextPage() {
            page?.let { document.finishPage(it) }
            page = document.startPage(PdfDocument.PageInfo.Builder(595,842,++number).create())
            page!!.canvas.drawColor(Color.WHITE); y = 40
        }
        try {
            nextPage()
            lines(log, interval, 515, 1f).forEach { text ->
                for(line in 0 until text.lineCount) {
                    val top = text.getLineTop(line); val height = text.getLineBottom(line)-top
                    if(y+height > 790) nextPage()
                    val canvas = page!!.canvas
                    canvas.save(); canvas.clipRect(40f,y.toFloat(),555f,(y+height).toFloat())
                    canvas.translate(40f,(y-top).toFloat()); text.draw(canvas); canvas.restore()
                    y += height
                }
                y += 12
            }
            page?.let { document.finishPage(it) }; page = null
            document.writeTo(output)
        } finally {
            page?.let { document.finishPage(it) }
            document.close()
        }
    }
}
