package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Type-tolerant readers for raw Firestore field values.
 *
 * Documents written by the web app, older app versions or the admin tools can hold a field
 * in a different type (a number stored as a string, a date stored as text or epoch millis).
 * DocumentSnapshot.getDouble/getTimestamp throw on a type mismatch, which used to abort a
 * whole list load because of one legacy document. These readers return null instead.
 */

internal fun firestoreDouble(value: Any?): Double? = when (value) {
    is Number -> value.toDouble()
    is String -> value.replace(",", "").trim().toDoubleOrNull()
    else -> null
}

internal fun firestoreInt(value: Any?): Int? = when (value) {
    is Number -> value.toInt()
    is String -> value.trim().toIntOrNull()
    else -> null
}

internal fun firestoreString(value: Any?): String = when (value) {
    is String -> value
    is Number, is Boolean -> value.toString()
    else -> ""
}

internal fun firestoreMillis(value: Any?): Long? = when (value) {
    is Timestamp -> value.toDate().time
    is Date -> value.time
    is Number -> value.toLong()
    is String -> value.trim().toLongOrNull() ?: parseLegacyDate(value.trim())
    else -> null
}?.takeIf { it > 0 }

private fun parseLegacyDate(text: String): Long? =
    listOf("yyyy-MM-dd'T'HH:mm:ss.SSSX", "yyyy-MM-dd'T'HH:mm:ssX", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm", "yyyy-MM-dd")
        .firstNotNullOfOrNull { pattern ->
            runCatching { SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(text)?.time }.getOrNull()
        }
