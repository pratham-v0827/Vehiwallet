package com.pratha.vehiwallet.data.repository

import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FirestoreValuesTest {

    @Test
    fun doubleReadsNumbersAndNumericStringsAndRejectsTheRest() {
        assertEquals(500.0, firestoreDouble(500L)!!, 0.0)
        assertEquals(1234.5, firestoreDouble("1,234.5")!!, 0.0)
        assertNull(firestoreDouble("abc"))
        assertNull(firestoreDouble(null))
        assertNull(firestoreDouble(true))
    }

    @Test
    fun millisAcceptsTimestampDateEpochAndLegacyText() {
        val date = Date(1_772_323_200_000L)
        assertEquals(date.time, firestoreMillis(Timestamp(date)))
        assertEquals(date.time, firestoreMillis(date))
        assertEquals(date.time, firestoreMillis(1_772_323_200_000L))
        assertEquals(date.time, firestoreMillis("1772323200000"))
        assertNotNull(firestoreMillis("2026-03-01"))
        assertNull(firestoreMillis("not a date"))
        assertNull(firestoreMillis(0L))
        assertNull(firestoreMillis(null))
    }

    @Test
    fun serviceLogWithLegacyTypesStillParses() {
        // getDouble/getTimestamp used to throw on these, failing the whole Home load.
        val log = serviceLogFromFields(
            "s1",
            mapOf("uid" to "alice", "amount" to "1500", "odometer" to "12,000", "date" to "2026-03-01", "notes" to 42)
        )!!
        assertEquals(1500.0, log.amount, 0.0)
        assertEquals(12000.0, log.odometer, 0.0)
        assertTrue(log.dateMillis > 0)
        assertEquals("42", log.notes)
    }

    @Test
    fun otherChargeFallsBackToCreatedAtAndToleratesGarbage() {
        val created = Timestamp(Date(1_772_323_200_000L))
        val charge = otherChargeFromFields(
            "o1",
            mapOf("uid" to "alice", "amount" to mapOf("bad" to true), "date" to listOf(1), "createdAt" to created, "category_name" to "Parking")
        )!!
        assertEquals(0.0, charge.amount, 0.0)
        assertEquals(created.toDate().time, charge.dateMillis)
        assertEquals("Parking", charge.categoryName)
    }

    @Test
    fun documentsWithoutAnOwnerAreSkipped() {
        assertNull(serviceLogFromFields("s2", mapOf("amount" to 10)))
        assertNull(otherChargeFromFields("o2", mapOf("uid" to "  ", "amount" to 10)))
    }

    @Test
    fun previewAccountMatchesFlagOrEmail() {
        val preview = "preview@example.com"
        assertTrue(isPreviewAccount(true, "someone@example.com", preview))
        assertTrue(isPreviewAccount(null, "Preview@Example.com ", preview))
        assertFalse(isPreviewAccount(false, "alice@example.com", preview))
        assertFalse(isPreviewAccount(null, null, preview))
        assertFalse(isPreviewAccount(null, "", ""))
    }
}
