package com.pratha.vehiwallet.core.export

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.pratha.vehiwallet.R
import com.pratha.vehiwallet.domain.model.FuelLog
import java.io.File
import java.io.OutputStream
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ReportFormat(val extension: String, val mimeType: String) {
    PDF("pdf", "application/pdf"),
    CSV("csv", "text/csv"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
}

/** A temporary, app-owned cache file. Copy it elsewhere if durable storage is needed. */
data class ExportedReport internal constructor(
    val file: File,
    val uri: Uri,
    val mimeType: String,
    val title: String
)

/** Native, offline export. Input order and stored mileage are preserved; no repository access. */
class ReportExporter(context: Context) {
    private val appContext = context.applicationContext

    suspend fun generateFuelReceipt(log: FuelLog, interval: com.pratha.vehiwallet.domain.model.FuelInterval, pdf: Boolean = false): ExportedReport =
        withContext(Dispatchers.IO) {
            writeExport("VehiWallet fuel record", if(pdf) "pdf" else "png", if(pdf) "application/pdf" else "image/png") { output ->
                if(pdf) FuelReceiptWriter.pdf(output, log, interval) else FuelReceiptWriter.png(output, log, interval)
            }
        }

    /** Call from any coroutine. Scope is a display label; callers supply already-filtered logs. */
    suspend fun generateFuelReport(
        logs: List<FuelLog>,
        title: String,
        scope: String,
        format: ReportFormat,
        timeZone: TimeZone = TimeZone.getDefault()
    ): ExportedReport {
        val snapshot = logs.toList()
        val zone = timeZone.clone() as TimeZone
        return withContext(Dispatchers.IO) {
            FuelReportSerializer.validateNumbers(snapshot)
            writeExport(title, format.extension, format.mimeType) { output ->
                when (format) {
                    ReportFormat.CSV -> FuelReportSerializer.writeCsv(output, snapshot, title, scope, zone)
                    ReportFormat.XLSX -> FuelReportSerializer.writeXlsx(output, snapshot, title, scope, zone)
                    ReportFormat.PDF -> FuelReportPdf.write(output, snapshot, title, scope, zone)
                }
            }
        }
    }

    /** Horizontal bar chart in caller order. Supports empty, zero, positive and negative data.
     * At most 200 points; reject larger inputs instead of silently dropping observations.
     */
    suspend fun generateChartPng(title: String, points: List<Pair<String, Double>>): ExportedReport {
        val snapshot = points.toList()
        return withContext(Dispatchers.IO) {
            writeExport(title, "png", "image/png") { ChartPngWriter.write(it, title, snapshot) }
        }
    }

    /** ACTION_SEND with a content URI and a temporary read grant. No storage permission needed. */
    fun createShareIntent(report: ExportedReport): Intent {
        require(report.file.isFile) { "The export is no longer cached. Generate it again." }
        val verifiedUri = FileProvider.getUriForFile(appContext, authority, report.file)
        return Intent(Intent.ACTION_SEND).apply {
            type = report.mimeType
            putExtra(Intent.EXTRA_STREAM, verifiedUri)
            putExtra(Intent.EXTRA_SUBJECT, report.title)
            clipData = ClipData.newUri(appContext.contentResolver, report.title, verifiedUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Call on the main thread. Pass the current Activity when available. */
    fun share(context: Context, report: ExportedReport) {
        val chooser = Intent.createChooser(createShareIntent(report), context.getString(R.string.export_share_title))
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private val authority: String get() = "${appContext.packageName}.export.fileprovider"

    private fun writeExport(title: String, extension: String, mimeType: String, write: (OutputStream) -> Unit): ExportedReport {
        val directory = File(appContext.cacheDir, "exports")
        check(directory.isDirectory || directory.mkdirs()) { "Could not create the export directory." }
        val prefix = title.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').take(48).ifEmpty { "report" }
        val file = File.createTempFile("${prefix}_", ".$extension", directory)
        try {
            file.outputStream().buffered().use(write)
            return ExportedReport(file, FileProvider.getUriForFile(appContext, authority, file), mimeType, title)
        } catch (error: Throwable) {
            file.delete() // Only this invocation's incomplete cache file.
            throw error
        }
    }
}
