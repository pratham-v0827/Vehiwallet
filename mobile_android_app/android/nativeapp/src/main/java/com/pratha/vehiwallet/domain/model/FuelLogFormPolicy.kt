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
        dateMillis = input.dateMillis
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
