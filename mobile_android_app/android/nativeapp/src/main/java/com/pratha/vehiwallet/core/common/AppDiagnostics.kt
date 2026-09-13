package com.pratha.vehiwallet.core.common

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

data class DiagnosticLogEntry(
    val level: String,
    val message: String,
    val page: String,
    val atIso: String
)

object AppDiagnostics {
    private const val MAX_LOGS = 80
    private val logs = CopyOnWriteArrayList<DiagnosticLogEntry>()
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)

    fun info(message: String, page: String = "app") = add("info", message, page)
    fun warn(message: String, page: String = "app") = add("warn", message, page)
    fun error(message: String, page: String = "app") = add("error", message, page)

    fun snapshot(limit: Int = 40): List<Map<String, Any>> {
        return logs.takeLast(limit).map {
            mapOf(
                "level" to it.level,
                "message" to it.message,
                "page" to it.page,
                "at" to it.atIso
            )
        }
    }

    private fun add(level: String, message: String, page: String) {
        logs.add(
            DiagnosticLogEntry(
                level = level,
                message = message.take(1200),
                page = page.take(64),
                atIso = isoFormat.format(Date())
            )
        )
        while (logs.size > MAX_LOGS) {
            logs.removeAt(0)
        }
    }
}

