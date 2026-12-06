@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.pratha.vehiwallet.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pratha.vehiwallet.core.designsystem.component.*
import com.pratha.vehiwallet.core.designsystem.theme.Spacing
import com.pratha.vehiwallet.core.export.*
import com.pratha.vehiwallet.domain.model.*
import kotlinx.coroutines.*

/** Read-only record. Editing is an explicit action; receipts can be saved, shared or exported as PDF. */
@Composable internal fun FuelRecordDetails(log: FuelLog, all: List<FuelLog>, dismiss: () -> Unit, edit: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val interval = remember(log, all) { FuelAnalytics.throughRecord(all, log.id) }
    val station = remember(log) { FuelRecordPresentation.station(log) }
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
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xxl).padding(bottom = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fuel Record Details", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                IconButton(dismiss) { Icon(Icons.Outlined.Close, "Close fuel record") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                IconBadge(Icons.Outlined.LocalGasStation, size = 48.dp)
                Column(Modifier.weight(1f)) {
                    Text(station.name, style = MaterialTheme.typography.titleLarge)
                    if (station.address.isNotBlank()) SupportingText(station.address)
                }
            }
            Text(money(log.fuelTotalCost), style = MaterialTheme.typography.headlineLarge)
            SupportingText(dateTimeLabel(log.dateMillis) + if (log.fullTank) " · Full tank" else " · Partial refill")
            AppCard(spacing = 0.dp, contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.sm)) {
                FuelRecordPresentation.rows(log, interval)
                    .filterNot { it.first in setOf("Date / time", "Station", "Address", "Total amount") } // shown in the header
                    .forEachIndexed { index, (label, value) ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        KeyValueRow(label, value, Modifier.padding(vertical = Spacing.xs))
                    }
            }
            if (log.notes.isNotBlank()) AppCard(spacing = Spacing.xs) { FieldGroupLabel("Notes"); Text(log.notes, style = MaterialTheme.typography.bodyMedium) }
            SupportingText(interval.distance.label + ". Cost/km uses the fuel bought since the previous fill and excludes this purchase.")
            PrimaryButton("Edit record", edit, enabled = !busy, icon = Icons.Outlined.Edit)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                ReceiptAction("Share", "Share receipt image", Icons.Outlined.Share, Modifier.weight(1f), !busy) { export("share") }
                ReceiptAction("Download", "Download receipt image", Icons.Outlined.Download, Modifier.weight(1f), !busy) { export("download") }
                ReceiptAction("PDF", "Export receipt as PDF", Icons.Outlined.PictureAsPdf, Modifier.weight(1f), !busy) { export("pdf") }
            }
            if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            message?.let { Banner(it, kind = if (it.startsWith("Couldn't")) BannerKind.Error else BannerKind.Success) }
        }
    }
}

@Composable private fun ReceiptAction(label: String, description: String, icon: ImageVector, modifier: Modifier, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = 64.dp).semantics(mergeDescendants = true) { contentDescription = description },
        enabled = enabled, contentPadding = PaddingValues(Spacing.xs)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(icon, null, Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
