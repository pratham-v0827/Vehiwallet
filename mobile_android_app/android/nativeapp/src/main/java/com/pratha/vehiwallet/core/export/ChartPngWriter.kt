package com.pratha.vehiwallet.core.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object ChartPngWriter {
    fun write(output: OutputStream, title: String, points: List<Pair<String, Double>>) {
        require(points.size <= 200) { "Chart PNG supports at most 200 points. Aggregate the series first." }
        val scale = ChartScale(points.map { it.second })
        val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; color = Color.rgb(30, 45, 55) }
        val titlePaint = TextPaint(labelPaint).apply { textSize = 32f; typeface = Typeface.DEFAULT_BOLD }
        fun layout(text: String, paint: TextPaint, width: Int): StaticLayout {
            require(text.length <= 4_000) { "Chart titles and labels cannot exceed 4,000 characters." }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width).setIncludePad(false).build()
        }
        val titleLayout = layout(title, titlePaint, 1104)
        val labels = points.map { layout(it.first, labelPaint, 290) }
        val rowHeights = labels.map { max(48, it.height + 20) }
        val plotTop = 48 + titleLayout.height + 64
        val height = max(300, plotTop + rowHeights.sum() + 64)
        require(height <= 12_000) { "Chart labels exceed the PNG size limit. Shorten labels or aggregate points." }
        val bitmap = Bitmap.createBitmap(1200, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            fun drawLayout(text: StaticLayout, x: Float, y: Float) {
                canvas.save()
                canvas.translate(x, y)
                text.draw(canvas)
                canvas.restore()
            }
            drawLayout(titleLayout, 48f, 40f)
            val plotLeft = 370f
            val plotWidth = 540f
            fun x(value: Double) = plotLeft + scale.fraction(value) * plotWidth
            val zeroX = x(0.0)
            val guide = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.LTGRAY; strokeWidth = 2f }
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val normal = DecimalFormat("#,##0.###", DecimalFormatSymbols(Locale.US))
            val scientific = DecimalFormat("0.###E0", DecimalFormatSymbols(Locale.US))
            fun number(value: Double) = if (abs(value) >= 1e9 || (value != 0.0 && abs(value) < 0.001)) scientific.format(value) else normal.format(value)
            if (points.isEmpty()) {
                canvas.drawText("No data to chart", 48f, (plotTop + 20).toFloat(), labelPaint)
            } else {
                labelPaint.textSize = 17f
                canvas.drawText(number(scale.minimum), plotLeft, (plotTop - 20).toFloat(), labelPaint)
                labelPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(number(scale.maximum), plotLeft + plotWidth, (plotTop - 20).toFloat(), labelPaint)
                canvas.drawText("Value", 1152f, (plotTop - 20).toFloat(), labelPaint)
                labelPaint.textAlign = Paint.Align.LEFT
                labelPaint.textSize = 20f
                canvas.drawLine(zeroX, plotTop.toFloat(), zeroX, (height - 48).toFloat(), guide)
                var y = plotTop
                points.forEachIndexed { index, (_, value) ->
                    val rowHeight = rowHeights[index]
                    drawLayout(labels[index], 48f, y + (rowHeight - labels[index].height) / 2f)
                    val center = y + rowHeight / 2f
                    val valueX = x(value)
                    barPaint.color = if (value < 0) Color.rgb(188, 75, 66) else Color.rgb(28, 120, 113)
                    if (value == 0.0) canvas.drawCircle(zeroX, center, 3f, barPaint)
                    else canvas.drawRect(min(zeroX, valueX), center - 12f, max(zeroX, valueX), center + 12f, barPaint)
                    labelPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(number(value), 1152f, center + 7f, labelPaint)
                    labelPaint.textAlign = Paint.Align.LEFT
                    y += rowHeight
                }
            }
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not encode chart PNG." }
        } finally {
            bitmap.recycle()
        }
    }
}
