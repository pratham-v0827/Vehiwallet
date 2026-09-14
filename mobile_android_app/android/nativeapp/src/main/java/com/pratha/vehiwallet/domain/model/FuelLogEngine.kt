package com.pratha.vehiwallet.domain.model

import java.util.Locale

enum class FuelPriceField {
    VOLUME,
    PRICE,
    TOTAL
}

data class FuelPricingState(
    val volume: String,
    val price: String,
    val total: String
)

object FuelLogEngine {
    fun synchronizePricing(state: FuelPricingState, editedField: FuelPriceField): FuelPricingState {
        val volume = state.volume.toDoubleOrNull()
        val price = state.price.toDoubleOrNull()
        val total = state.total.toDoubleOrNull()

        return when (editedField) {
            FuelPriceField.VOLUME -> when {
                volume.isPositive() && price.isPositive() -> state.copy(total = formatNumber(volume!! * price!!))
                volume.isPositive() && total.isPositive() -> state.copy(price = formatNumber(total!! / volume!!))
                else -> state
            }

            FuelPriceField.PRICE -> when {
                volume.isPositive() && price.isPositive() -> state.copy(total = formatNumber(volume!! * price!!))
                price.isPositive() && total.isPositive() -> state.copy(volume = formatNumber(total!! / price!!))
                else -> state
            }

            FuelPriceField.TOTAL -> when {
                volume.isPositive() && total.isPositive() -> state.copy(price = formatNumber(total!! / volume!!))
                price.isPositive() && total.isPositive() -> state.copy(volume = formatNumber(total!! / price!!))
                else -> state
            }
        }
    }

    fun recalculateMileage(
        logs: List<FuelLog>,
        defaultGaugeTrigger: Int,
        defaultGaugeEnabled: Boolean
    ): List<FuelLog> {
        val sorted = logs.sortedWith(compareBy<FuelLog> { it.dateMillis }.thenBy { it.id })
        return sorted.mapIndexed { index, log ->
            val mileage = computeMileageForIndex(sorted, index, defaultGaugeTrigger, defaultGaugeEnabled)
            log.copy(mileageValue = mileage)
        }
    }

    private fun computeMileageForIndex(
        sortedLogs: List<FuelLog>,
        index: Int,
        defaultGaugeTrigger: Int,
        defaultGaugeEnabled: Boolean
    ): Double? {
        val current = sortedLogs[index]
        val priorLogs = sortedLogs.subList(0, index)
        return if (current.mileageMethod == "gauge") {
            computeGaugeMileage(current, priorLogs, sortedLogs, index, defaultGaugeTrigger, defaultGaugeEnabled)
        } else {
            computeFullTankMileage(current, priorLogs, sortedLogs, index)
        }
    }

    private fun computeFullTankMileage(
        current: FuelLog,
        priorLogs: List<FuelLog>,
        sortedLogs: List<FuelLog>,
        index: Int
    ): Double? {
        if (!current.fullTank) return null
        val lastFullIndex = priorLogs.indexOfLast { it.fullTank }
        if (lastFullIndex < 0) return null
        val anchor = priorLogs[lastFullIndex]
        val litersBetween = sortedLogs.subList(lastFullIndex + 1, index + 1).sumOf { it.fuelVolume }
        val odometerDiff = current.odometerReading - anchor.odometerReading
        if (!odometerDiff.isFinite() || !litersBetween.isFinite() || odometerDiff <= 0 || litersBetween <= 0) return null
        return (odometerDiff / litersBetween).takeIf { it.isFinite() }
    }

    private fun computeGaugeMileage(
        current: FuelLog,
        priorLogs: List<FuelLog>,
        sortedLogs: List<FuelLog>,
        index: Int,
        defaultGaugeTrigger: Int,
        defaultGaugeEnabled: Boolean
    ): Double? {
        val trigger = current.gaugeTriggerLevel ?: defaultGaugeTrigger
        val enabled = current.gaugeTriggerEnabled ?: defaultGaugeEnabled
        if (!enabled) return null
        if (current.meterLevel == null || current.meterLevel != trigger) return null
        val lastTriggerIndex = priorLogs.indexOfLast { log ->
            val logTrigger = log.gaugeTriggerLevel ?: defaultGaugeTrigger
            val logEnabled = log.gaugeTriggerEnabled ?: defaultGaugeEnabled
            logEnabled && logTrigger == trigger && log.meterLevel == trigger
        }
        if (lastTriggerIndex < 0) return null
        val anchor = priorLogs[lastTriggerIndex]
        val litersBetween = sortedLogs.subList(lastTriggerIndex + 1, index + 1).sumOf { it.fuelVolume }
        val odometerDiff = current.odometerReading - anchor.odometerReading
        if (!odometerDiff.isFinite() || !litersBetween.isFinite() || odometerDiff <= 0 || litersBetween <= 0) return null
        return (odometerDiff / litersBetween).takeIf { it.isFinite() }
    }

    fun formatNumber(value: Double): String {
        if(!value.isFinite() || value < 0) return ""
        val raw = String.format(Locale.US, "%.3f", if(value == 0.0) 0.0 else value)
        return raw.trimEnd('0').trimEnd('.')
    }

    private fun Double?.isPositive(): Boolean = this != null && this.isFinite() && this > 0
}
