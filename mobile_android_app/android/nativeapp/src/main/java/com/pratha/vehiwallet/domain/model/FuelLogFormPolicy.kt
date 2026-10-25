package com.pratha.vehiwallet.domain.model

/** A request belongs to one create form and one untouched station field. */
class FuelLocationRequestPolicy {
    private var generation = 0L
    private var pending: Long? = null
    private var manuallyEdited = false

    fun reset() {
        generation++
        pending = null
        manuallyEdited = false
    }

    fun onManualEdit() {
        generation++
        pending = null
        manuallyEdited = true
    }

    fun begin(isEditing: Boolean, station: String, isSaving: Boolean): Long? {
        if (isEditing || isSaving || manuallyEdited || station.isNotBlank()) return null
        return (++generation).also { pending = it }
    }

    fun accept(token: Long, isEditing: Boolean, station: String, isSaving: Boolean, value: String): Boolean {
        if (token != pending || isEditing || isSaving || manuallyEdited || station.isNotBlank() || value.isBlank()) return false
        pending = null
        return true
    }
}

object FuelLogFormPolicy {
    fun positiveFinite(value: String): Double? = value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }

    fun validate(dateMillis: Long, station: String, odometer: String, volume: String, price: String, total: String, meter: String): String? {
        val invalid = buildList {
            if (dateMillis <= 0) add("date")
            if (station.isBlank()) add("fuel station")
            if (positiveFinite(odometer) == null) add("odometer reading")
            if (positiveFinite(volume) == null) add("fuel volume")
            if (positiveFinite(price) == null) add("fuel price per litre")
            if (positiveFinite(total) == null) add("total fuel cost")
            if (meter.toIntOrNull()?.let { it in 0..8 } != true) add("fuel level before refuelling (0–8)")
        }
        return invalid.takeIf { it.isNotEmpty() }?.let { "Please complete the required fields: ${it.joinToString(", ")}." }
    }

    /**
     * The odometer must fit between the neighbouring fills in time. A reading below the previous fill
     * (or above the next one) is almost always a typo or a wrong date, and it would make every
     * distance, consumption and cost/km figure for the period unavailable.
     */
    fun odometerConflict(logs: List<FuelLog>, editingId: String?, dateMillis: Long, odometer: Double): String? {
        if (!odometer.isFinite()) return null
        val others = logs.filter { it.id != editingId && it.dateMillis > 0 && it.odometerReading.isFinite() && it.odometerReading > 0 }
        val previous = others.filter { it.dateMillis <= dateMillis }.maxWithOrNull(compareBy<FuelLog> { it.dateMillis }.thenBy { it.odometerReading })
        val next = others.filter { it.dateMillis > dateMillis }.minWithOrNull(compareBy<FuelLog> { it.dateMillis }.thenByDescending { it.odometerReading })
        val format = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale("en", "IN"))
        if (previous != null && odometer < previous.odometerReading) return "Odometer is lower than your previous fill (" +
            MetricFormat.distance(previous.odometerReading) + " km on " + format.format(java.util.Date(previous.dateMillis)) +
            "). Check the reading and date, or tap Save anyway."
        if (next != null && odometer > next.odometerReading) return "Odometer is higher than your next fill (" +
            MetricFormat.distance(next.odometerReading) + " km on " + format.format(java.util.Date(next.dateMillis)) +
            "). Check the reading and date, or tap Save anyway."
        return null
    }

    /** The latest valid odometer before [dateMillis], for the form hint. */
    fun previousOdometer(logs: List<FuelLog>, editingId: String?, dateMillis: Long): FuelLog? =
        logs.filter { it.id != editingId && it.dateMillis in 1..dateMillis && it.odometerReading.isFinite() && it.odometerReading > 0 }
            .maxByOrNull { it.dateMillis }

    /** Only fields exposed by the form may replace an existing record. */
    fun applyEdit(original: FuelLog, input: FuelLogInput): FuelLog = original.copy(
        stationName = input.stationName,
        location = input.location,
        odometerReading = input.odometerReading,
        fuelVolume = input.fuelVolume,
        fuelPrice = input.fuelPrice,
        fuelTotalCost = input.fuelTotalCost,
        fuelType = input.fuelType,
        notes = input.notes,
        fullTank = input.fullTank,
        meterLevel = input.meterLevel,
        dateMillis = input.dateMillis,
        stationAddress = input.stationAddress,
        stationStreet = input.stationStreet,
        stationArea = input.stationArea,
        stationCity = input.stationCity,
        stationState = input.stationState,
        stationPincode = input.stationPincode,
        stationLatitude = input.stationLatitude,
        stationLongitude = input.stationLongitude,
        locationAccuracyMeters = input.locationAccuracyMeters,
        stationOsmId = input.stationOsmId
    )

    fun planSave(current: List<FuelLog>, entry: FuelLog, trigger: Int, gaugeEnabled: Boolean): FuelLogSavePlan {
        require(current.all { it.uid == entry.uid }) { "Fuel history belongs to a different user." }
        val recalculated = FuelLogEngine.recalculateMileage(current.filterNot { it.id == entry.id } + entry, trigger, gaugeEnabled)
        val previous = current.associateBy { it.id }
        return FuelLogSavePlan(
            entry = recalculated.single { it.id == entry.id },
            logs = recalculated,
            mileageChanges = recalculated.filter { it.id != entry.id && it.mileageValue != previous[it.id]?.mileageValue }
        )
    }
}

data class FuelLogSavePlan(val entry: FuelLog, val logs: List<FuelLog>, val mileageChanges: List<FuelLog>)
