@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.domain.model.*
import com.pratha.vehiwallet.core.export.*
import kotlinx.coroutines.*

@Composable internal fun FuelRecordDetails(log: FuelLog, all: List<FuelLog>, dismiss: () -> Unit, edit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val interval = remember(log, all) { FuelAnalytics.throughRecord(all, log.id) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<ExportedReport?>(null) }
    val download = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val report = pending
        pending = null
        if(uri != null && report != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output -> report.file.inputStream().use { it.copyTo(output) } }
                            ?: error("Unable to open the selected destination.")
                    }
                    message = "Image downloaded."
                } catch(e: Exception) { if(e is CancellationException) throw e; message = "Couldn't save image. Please retry." }
                finally { busy = false }
            }
        } else { busy = false; message = "Download cancelled." }
    }
    fun export(action: String) {
        if(busy) return
        busy = true; message = null
        scope.launch {
            try {
                val exporter = ReportExporter(context)
                val report = exporter.generateFuelReceipt(log, interval, pdf = action == "pdf")
                if(action == "download") {
                    pending = report
                    download.launch("VehiWallet_Fuel_" + log.dateMillis + ".png")
                } else exporter.share(context, report)
            } catch(e: Exception) { if(e is CancellationException) throw e; message = "Couldn't generate receipt. " + e.message.orEmpty() }
            finally { if(pending == null) busy = false }
        }
    }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Text("Fuel Record Details", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                IconButton(dismiss) { Icon(Icons.Outlined.Close, "Close fuel record") }
            }
            Caption("Read-only record · " + interval.distance.label)
            FuelRecordPresentation.rows(log, interval).forEach { (label, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if(log.notes.isNotBlank()) { Caption("Notes"); Text(log.notes, style = MaterialTheme.typography.bodyMedium) }
            Caption("Cost/km estimates fuel purchase cost since the previous fill and excludes this fill's purchase.")
            HorizontalDivider()
            OutlinedButton(edit, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.Edit, null); Spacer(Modifier.width(8.dp)); Text("Edit record") }
            OutlinedButton({ export("download") }, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.Download, null); Spacer(Modifier.width(8.dp)); Text("Download Image") }
            OutlinedButton({ export("share") }, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.Share, null); Spacer(Modifier.width(8.dp)); Text("Share Image") }
            OutlinedButton({ export("pdf") }, Modifier.fillMaxWidth(), enabled = !busy) { Icon(Icons.Outlined.PictureAsPdf, null); Spacer(Modifier.width(8.dp)); Text("Export PDF") }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
