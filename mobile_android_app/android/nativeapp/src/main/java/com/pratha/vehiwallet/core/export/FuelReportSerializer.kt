package com.pratha.vehiwallet.core.export

import com.pratha.vehiwallet.domain.model.FuelLog
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Pure JVM serializers. Caller owns [OutputStream]; neither writer closes it. */
object FuelReportSerializer {
    private val headers = listOf(
        "Date", "Station", "Odometer (km)", "Fuel volume (L)", "Price per L", "Total cost",
        "Fuel type", "Location", "Notes", "Full tank", "Meter before", "Meter after",
        "Mileage method", "Gauge trigger level", "Gauge trigger enabled", "Mileage (km/L)",
        "Log ID", "User ID", "User name", "User email", "Timestamp (milliseconds UTC)"
    )

    /** UTF-8 with BOM, CRLF records, RFC 4180 quoting and formula-safe text cells. */
    fun writeCsv(
        output: OutputStream,
        logs: List<FuelLog>,
        title: String,
        scope: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        validateNumbers(logs)
        val zone = timeZone.clone() as TimeZone
        val writer = OutputStreamWriter(output, Charsets.UTF_8)
        fun row(values: List<Cell>) {
            writer.write(values.joinToString(",") { cell ->
                val value = when (cell) {
                    is Cell.Text -> safeCsvText(cell.value)
                    is Cell.Number -> cell.value
                    is Cell.Timestamp -> dateText(cell.value, zone)
                    is Cell.BooleanValue -> cell.value.toString()
                    Cell.Empty -> ""
                }
                "\"${value.replace("\"", "\"\"")}\""
            })
            writer.write("\r\n")
        }
        writer.write("\uFEFF")
        // Metadata rows have the same width as data rows for ordinary CSV readers.
        for ((label, value) in listOf("Title" to title, "Scope" to scope, "Time zone" to zone.id)) {
            row(listOf(Cell.Text(label), Cell.Text(value)) + List(headers.size - 2) { Cell.Empty })
        }
        row(headers.map(Cell::Text))
        logs.forEach { row(cells(it)) }
        writer.flush()
    }

    /** A real OOXML workbook: numeric dates, numeric measures, booleans, and literal strings. */
    fun writeXlsx(
        output: OutputStream,
        logs: List<FuelLog>,
        title: String,
        scope: String,
        timeZone: TimeZone = TimeZone.getDefault()
    ) {
        require(logs.size <= 1_048_572) { "A worksheet supports at most 1,048,572 report entries." }
        validateNumbers(logs)
        val zone = timeZone.clone() as TimeZone
        // Validate before writing so an unsupported cell never produces a misleading workbook.
        (listOf(title, scope, zone.id) + headers).forEach(::validateExcelText)
        logs.forEach { log ->
            cells(log).forEach { if (it is Cell.Text) validateExcelText(it.value) }
            excelDate(log.dateMillis, zone)
        }
        val zip = ZipOutputStream(object : java.io.FilterOutputStream(output) {
            override fun write(bytes: ByteArray, offset: Int, length: Int) = output.write(bytes, offset, length)
            override fun close() = flush()
        })
        zip.use {
            fun entry(name: String, body: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(body.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8"?>
                <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
                  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
                  <Default Extension="xml" ContentType="application/xml"/>
                  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
                  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
                  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
                </Types>""".trimIndent())
            entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
                </Relationships>""".trimIndent())
            entry("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <workbookPr date1904="0"/><sheets><sheet name="Fuel report" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent())
            entry("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
                </Relationships>""".trimIndent())
            entry("xl/styles.xml", """<?xml version="1.0" encoding="UTF-8"?>
                <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <numFmts count="1"><numFmt numFmtId="164" formatCode="yyyy-mm-dd hh:mm:ss"/></numFmts>
                  <fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>
                  <fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
                  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
                  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
                  <cellXfs count="3">
                    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
                    <xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
                    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
                  </cellXfs>
                  <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
                </styleSheet>""".trimIndent())
            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            val writer = OutputStreamWriter(zip, Charsets.UTF_8)
            writer.write("""<?xml version="1.0" encoding="UTF-8"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"><pane ySplit="4" topLeftCell="A5" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols><col min="1" max="1" width="23" customWidth="1"/><col min="2" max="8" width="20" customWidth="1"/><col min="9" max="9" width="60" customWidth="1"/><col min="10" max="21" width="20" customWidth="1"/></cols><sheetData>""")
            fun row(index: Int, values: List<Cell>, bold: Boolean = false) {
                writer.write("<row r=\"$index\">")
                values.forEachIndexed { column, cell ->
                    val ref = "${columnName(column)}$index"
                    when (cell) {
                        is Cell.Text -> writer.write("<c r=\"$ref\" t=\"inlineStr\" s=\"${if (bold) 2 else 0}\"><is><t xml:space=\"preserve\">${xmlText(cell.value)}</t></is></c>")
                        is Cell.Number -> writer.write("<c r=\"$ref\" t=\"n\"><v>${cell.value}</v></c>")
                        is Cell.Timestamp -> writer.write("<c r=\"$ref\" t=\"n\" s=\"1\"><v>${excelDate(cell.value, zone)}</v></c>")
                        is Cell.BooleanValue -> writer.write("<c r=\"$ref\" t=\"b\"><v>${if (cell.value) 1 else 0}</v></c>")
                        Cell.Empty -> writer.write("<c r=\"$ref\"/>")
                    }
                }
                writer.write("</row>")
            }
            row(1, listOf(Cell.Text("Title"), Cell.Text(title)))
            row(2, listOf(Cell.Text("Scope"), Cell.Text(scope)))
            row(3, listOf(Cell.Text("Time zone"), Cell.Text(zone.id)))
            row(4, headers.map(Cell::Text), bold = true)
            logs.forEachIndexed { index, log -> row(index + 5, cells(log)) }
            writer.write("</sheetData><autoFilter ref=\"A4:U${logs.size + 4}\"/></worksheet>")
            writer.flush()
            zip.closeEntry()
        }
    }

    internal fun dateText(millis: Long, zone: TimeZone): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss XXX", Locale.US).apply { timeZone = zone }.format(Date(millis))

    internal fun validateNumbers(logs: List<FuelLog>) {
        logs.forEach { log ->
            require(listOfNotNull(log.odometerReading, log.fuelVolume, log.fuelPrice,
                log.fuelTotalCost, log.mileageValue).all { it.isFinite() }) {
                "Fuel report values must be finite numbers."
            }
        }
    }

    internal fun safeCsvText(value: String): String {
        // Spreadsheet importers may ignore leading spaces, controls, BOM or Unicode whitespace.
        val first = value.firstOrNull {
            !it.isWhitespace() && !it.isISOControl() && Character.getType(it) != Character.FORMAT.toInt()
        }
        return if (first in listOf('=', '+', '-', '@') || value.firstOrNull() in listOf('\t', '\r', '\n')) {
            "'$value"
        } else value
    }

    internal fun excelDate(millis: Long, zone: TimeZone): Double {
        val localMillis = millis.toDouble() + zone.getOffset(millis)
        // Excel's 1900 date system includes the fictitious 1900-02-29.
        val serial = localMillis / 86_400_000.0 + 25_569.0
        val result = if (serial < 61.0) serial - 1.0 else serial
        require(result >= 1.0 && result < 2_958_466.0) { "XLSX dates must be between 1900-01-01 and 9999-12-31." }
        return result
    }

    private fun validateExcelText(value: String) {
        require(value.length <= 32_767) { "XLSX text cells cannot exceed 32,767 characters; use CSV or PDF for longer notes." }
    }

    private fun columnName(index: Int): String {
        var n = index + 1
        var name = ""
        while (n > 0) { name = ('A' + (n - 1) % 26) + name; n = (n - 1) / 26 }
        return name
    }

    private fun xmlText(value: String): String {
        // OOXML escapes preserve XML-illegal controls and literal escape-looking user text.
        val escaped = value.replace(Regex("_x[0-9a-fA-F]{4}_")) { "_x005F_" + it.value.drop(1) }
        return buildString {
            escaped.forEachIndexed { index, c ->
                when {
                    c == '&' -> append("&amp;")
                    c == '<' -> append("&lt;")
                    c == '>' -> append("&gt;")
                    c == '\r' || (c < ' ' && c != '\n' && c != '\t') || c == '\uFFFE' || c == '\uFFFF' ||
                        (c.isHighSurrogate() && (index + 1 == escaped.length || !escaped[index + 1].isLowSurrogate())) ||
                        (c.isLowSurrogate() && (index == 0 || !escaped[index - 1].isHighSurrogate())) ->
                        append("_x%04X_".format(Locale.US, c.code))
                    else -> append(c)
                }
            }
        }
    }

    private sealed class Cell {
        data class Text(val value: String) : Cell()
        data class Number(val value: String) : Cell()
        data class Timestamp(val value: Long) : Cell()
        data class BooleanValue(val value: Boolean) : Cell()
        object Empty : Cell()
    }

    private fun cells(log: FuelLog): List<Cell> = with(log) {
        listOf(Cell.Timestamp(dateMillis), Cell.Text(stationName), Cell.Number(odometerReading.toString()),
            Cell.Number(fuelVolume.toString()), Cell.Number(fuelPrice.toString()), Cell.Number(fuelTotalCost.toString()),
            Cell.Text(fuelType), Cell.Text(location), Cell.Text(notes), Cell.BooleanValue(fullTank),
            meterLevel?.let { Cell.Number(it.toString()) } ?: Cell.Empty,
            meterLevelAfter?.let { Cell.Number(it.toString()) } ?: Cell.Empty,
            Cell.Text(mileageMethod), gaugeTriggerLevel?.let { Cell.Number(it.toString()) } ?: Cell.Empty,
            gaugeTriggerEnabled?.let(Cell::BooleanValue) ?: Cell.Empty,
            mileageValue?.let { Cell.Number(it.toString()) } ?: Cell.Empty,
            Cell.Text(id), Cell.Text(uid), Cell.Text(userName), Cell.Text(userEmail), Cell.Number(dateMillis.toString()))
    }
}
