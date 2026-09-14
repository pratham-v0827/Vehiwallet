package com.pratha.vehiwallet.core.export

import com.pratha.vehiwallet.domain.model.FuelLog
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Document
import org.w3c.dom.Element

class FuelReportSerializerTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test fun csvRoundTripsCommasQuotesNewlinesAndUnicode() {
        val log = log().copy(stationName = "Fuel, \"Central\"", notes = "First line\r\nSecond line\n₹ தமிழ் 🚙")
        val bytes = csv(listOf(log), title = "September, report", scope = "Personal\nAll vehicles")
        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), bytes.take(3).toByteArray())
        val rows = parseCsv(bytes.toString(Charsets.UTF_8))
        assertEquals(5, rows.size)
        assertTrue(rows.all { it.size == 21 })
        assertEquals("September, report", rows[0][1])
        assertEquals("Personal\nAll vehicles", rows[1][1])
        assertEquals(log.stationName, rows[4][1])
        assertEquals(log.notes, rows[4][8])
        assertTrue(bytes.toString(Charsets.UTF_8).endsWith("\r\n"))
    }

    @Test fun csvNeutralizesFormulaPrefixesEvenAfterWhitespaceOrControls() {
        listOf("=1+1", "+SUM(A1)", "-2+3", "@SUM(A1)", "  =HYPERLINK(\"x\")",
            "\tplain", "\rplain", "\nplain", "\u0000=1", "\uFEFF=1", "\u200B=1", "\u00A0+1").forEach { input ->
            val rows = parseCsv(csv(listOf(log().copy(notes = input)), title = input, scope = input).toString(Charsets.UTF_8))
            assertEquals("'$input", rows[0][1])
            assertEquals("'$input", rows[1][1])
            assertEquals("'$input", rows[4][8])
        }
        assertEquals("plain = text", FuelReportSerializer.safeCsvText("plain = text"))
        assertEquals("'already literal", FuelReportSerializer.safeCsvText("'already literal"))
    }

    @Test fun csvKeepsNumbersNumericAndPreservesNullFalseAndZero() {
        val rows = parseCsv(csv(listOf(log().copy(fuelPrice = -1.5, mileageValue = 0.0, meterLevel = null,
            gaugeTriggerEnabled = false))).toString(Charsets.UTF_8))
        assertEquals("-1.5", rows[4][4])
        assertEquals("", rows[4][10])
        assertEquals("false", rows[4][14])
        assertEquals("0.0", rows[4][15])
    }

    @Test fun serializersPreserveInputOrderAndEveryModelField() {
        val first = log().copy(id = "later", dateMillis = 1_704_153_600_000)
        val second = log().copy(id = "earlier")
        val logs = listOf(first, second)
        val rows = parseCsv(csv(logs).toString(Charsets.UTF_8))
        assertEquals(listOf("2024-01-02 00:00:00 Z", "Station", "1234.5", "12.25", "101.125", "1238.78125",
            "Petrol", "Chennai", "Notes", "true", "1", "8", "gauge", "2", "true", "17.2",
            "later", "uid", "Driver", "driver@example.com", "1704153600000"), rows[4])
        val sheet = xml(xlsx(logs).getValue("xl/worksheets/sheet1.xml"))
        assertEquals("later", cell(sheet, "Q5").textContent)
        assertEquals("earlier", cell(sheet, "Q6").textContent)
        assertEquals(first, logs[0])
        assertEquals(second, logs[1])
    }

    @Test fun xlsxIsWellFormedOoxmlWithRealNumericDateAndBooleanCells() {
        val parts = xlsx(listOf(log()))
        assertEquals(setOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml",
            "xl/_rels/workbook.xml.rels", "xl/styles.xml", "xl/worksheets/sheet1.xml"), parts.keys)
        parts.values.forEach { xml(it) }
        val sheet = xml(parts.getValue("xl/worksheets/sheet1.xml"))
        assertEquals("n", cell(sheet, "A5").getAttribute("t"))
        assertEquals("1", cell(sheet, "A5").getAttribute("s"))
        assertEquals(45292.0, cell(sheet, "A5").textContent.toDouble(), 0.0000001)
        assertEquals("n", cell(sheet, "C5").getAttribute("t"))
        assertEquals(1234.5, cell(sheet, "C5").textContent.toDouble(), 0.0)
        assertEquals("n", cell(sheet, "U5").getAttribute("t"))
        assertEquals("1704067200000", cell(sheet, "U5").textContent)
        assertEquals("b", cell(sheet, "J5").getAttribute("t"))
        assertEquals("1", cell(sheet, "J5").textContent)
        assertEquals("A4:U5", sheet.getElementsByTagName("autoFilter").item(0).attributes.getNamedItem("ref").nodeValue)
        val styles = xml(parts.getValue("xl/styles.xml"))
        assertEquals("yyyy-mm-dd hh:mm:ss", styles.getElementsByTagName("numFmt").item(0).attributes.getNamedItem("formatCode").nodeValue)
    }

    @Test fun xlsxStringsNeverBecomeFormulasAndXmlEscapesRoundTrip() {
        val notes = "=HYPERLINK(\"https://example.com\") & <tag>\n₹ 🚙"
        val sheet = xml(xlsx(listOf(log().copy(notes = notes)), title = "<Title & report>").getValue("xl/worksheets/sheet1.xml"))
        assertEquals("inlineStr", cell(sheet, "I5").getAttribute("t"))
        assertEquals(notes, cell(sheet, "I5").textContent)
        assertEquals("<Title & report>", cell(sheet, "B1").textContent)
        assertEquals(0, sheet.getElementsByTagName("f").length)
    }

    @Test fun xlsxPreservesXmlIllegalControlsAndEscapeLookingText() {
        val sheet = xml(xlsx(listOf(log().copy(notes = "_x0001_\u0001\r\n\uFFFF"))).getValue("xl/worksheets/sheet1.xml"))
        assertEquals("_x005F_x0001__x0001__x000D_\n_xFFFF_", cell(sheet, "I5").textContent)
    }

    @Test fun xlsxEmptyOptionalCellsAreDistinctFromZeroAndFalse() {
        val sheet = xml(xlsx(listOf(log().copy(meterLevel = null, meterLevelAfter = 0, gaugeTriggerLevel = null,
            gaugeTriggerEnabled = false, mileageValue = null))).getValue("xl/worksheets/sheet1.xml"))
        for (ref in listOf("K5", "N5", "P5")) assertEquals(0, cell(sheet, ref).childNodes.length)
        assertEquals("0", cell(sheet, "L5").textContent)
        assertEquals("b", cell(sheet, "O5").getAttribute("t"))
        assertEquals("0", cell(sheet, "O5").textContent)
    }

    @Test fun emptyReportsHaveMetadataAndHeaders() {
        assertEquals(4, parseCsv(csv(emptyList()).toString(Charsets.UTF_8)).size)
        val sheet = xml(xlsx(emptyList()).getValue("xl/worksheets/sheet1.xml"))
        assertEquals(4, sheet.getElementsByTagName("row").length)
        assertEquals("Date", cell(sheet, "A4").textContent)
    }

    @Test fun datesUseTheSelectedTimeZoneIncludingDstAndExcelLeapBug() {
        assertEquals(25569.0, FuelReportSerializer.excelDate(0, utc), 0.0)
        assertEquals(1.0, FuelReportSerializer.excelDate(timestamp("1900-01-01 00:00:00"), utc), 0.0)
        assertEquals(59.0, FuelReportSerializer.excelDate(timestamp("1900-02-28 00:00:00"), utc), 0.0)
        assertEquals(61.0, FuelReportSerializer.excelDate(timestamp("1900-03-01 00:00:00"), utc), 0.0)
        val india = TimeZone.getTimeZone("Asia/Kolkata")
        assertEquals(25569.0 + 5.5 / 24, FuelReportSerializer.excelDate(0, india), 0.0000001)
        val ny = TimeZone.getTimeZone("America/New_York")
        val before = timestamp("2024-03-10 06:30:00")
        val after = timestamp("2024-03-10 07:30:00")
        assertEquals(2.0 / 24, FuelReportSerializer.excelDate(after, ny) - FuelReportSerializer.excelDate(before, ny), 0.0000001)
        assertEquals("2024-03-10 01:30:00 -05:00", FuelReportSerializer.dateText(before, ny))
        assertEquals("2024-03-10 03:30:00 -04:00", FuelReportSerializer.dateText(after, ny))
    }

    @Test fun numericSerializationDoesNotDependOnDeviceLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals("101.125", parseCsv(csv(listOf(log())).toString(Charsets.UTF_8))[4][4])
            assertEquals("101.125", cell(xml(xlsx(listOf(log())).getValue("xl/worksheets/sheet1.xml")), "E5").textContent)
        } finally { Locale.setDefault(previous) }
    }

    @Test fun nonFiniteNumbersAreRejectedBeforeSerializing() {
        for (value in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            val logs = listOf(log().copy(fuelVolume = value))
            assertThrows(IllegalArgumentException::class.java) { csv(logs) }
            assertThrows(IllegalArgumentException::class.java) { xlsx(logs) }
        }
        assertThrows(IllegalArgumentException::class.java) { xlsx(listOf(log().copy(mileageValue = Double.NaN))) }
    }

    @Test fun xlsxRejectsUnsupportedDatesAndOversizedTextWithoutTruncating() {
        assertThrows(IllegalArgumentException::class.java) { xlsx(listOf(log().copy(dateMillis = Long.MIN_VALUE))) }
        assertThrows(IllegalArgumentException::class.java) { xlsx(listOf(log().copy(dateMillis = Long.MAX_VALUE))) }
        val longNote = "n".repeat(32_768)
        assertThrows(IllegalArgumentException::class.java) { xlsx(listOf(log().copy(notes = longNote))) }
        assertEquals(longNote, parseCsv(csv(listOf(log().copy(notes = longNote))).toString(Charsets.UTF_8))[4][8])
        assertEquals(32_767, cell(xml(xlsx(listOf(log().copy(notes = longNote.dropLast(1)))).getValue("xl/worksheets/sheet1.xml")), "I5").textContent.length)
    }

    @Test fun writersLeaveCallerOwnedStreamsOpen() {
        class TrackingStream : ByteArrayOutputStream() {
            var closed = false
            override fun close() { closed = true; super.close() }
        }
        val csv = TrackingStream()
        FuelReportSerializer.writeCsv(csv, listOf(log()), "Title", "Scope", utc)
        assertFalse(csv.closed)
        val xlsx = TrackingStream()
        FuelReportSerializer.writeXlsx(xlsx, listOf(log()), "Title", "Scope", utc)
        assertFalse(xlsx.closed)
        assertTrue(xlsx.size() > 0)
    }

    private fun csv(logs: List<FuelLog>, title: String = "Title", scope: String = "Scope"): ByteArray =
        ByteArrayOutputStream().also { FuelReportSerializer.writeCsv(it, logs, title, scope, utc) }.toByteArray()

    private fun xlsx(logs: List<FuelLog>, title: String = "Title"): Map<String, ByteArray> {
        val output = ByteArrayOutputStream()
        FuelReportSerializer.writeXlsx(output, logs, title, "Scope", utc)
        return buildMap {
            ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    put(entry.name, zip.readBytes())
                }
            }
        }
    }

    private fun xml(bytes: ByteArray): Document = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }.newDocumentBuilder().parse(ByteArrayInputStream(bytes))

    private fun cell(document: Document, ref: String): Element {
        val cells = document.getElementsByTagName("c")
        return (0 until cells.length).map { cells.item(it) as Element }.first { it.getAttribute("r") == ref }
    }

    private fun timestamp(text: String): Long = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
        timeZone = utc
    }.parse(text)!!.time

    /** Independent record parser checks that embedded newlines remain inside their quoted cell. */
    private fun parseCsv(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val value = StringBuilder()
        val input = csv.removePrefix("\uFEFF")
        var quoted = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c == '"' && quoted && i + 1 < input.length && input[i + 1] == '"' -> { value.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { row.add(value.toString()); value.clear() }
                c == '\r' && !quoted -> {
                    check(input.getOrNull(i + 1) == '\n')
                    row.add(value.toString()); value.clear(); rows.add(row); row = mutableListOf(); i++
                }
                else -> value.append(c)
            }
            i++
        }
        check(!quoted && row.isEmpty() && value.isEmpty())
        return rows
    }

    private fun log() = FuelLog(
        id = "id", uid = "uid", userName = "Driver", userEmail = "driver@example.com", stationName = "Station",
        odometerReading = 1234.5, fuelVolume = 12.25, fuelPrice = 101.125, fuelTotalCost = 1238.78125,
        fuelType = "Petrol", location = "Chennai", notes = "Notes", fullTank = true,
        meterLevel = 1, meterLevelAfter = 8, mileageMethod = "gauge", gaugeTriggerLevel = 2,
        gaugeTriggerEnabled = true, mileageValue = 17.2, dateMillis = 1_704_067_200_000
    )
}
