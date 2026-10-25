package com.pratha.vehiwallet.feature.dashboard

import com.pratha.vehiwallet.domain.model.DashboardStats
import com.pratha.vehiwallet.domain.model.FuelLog
import com.pratha.vehiwallet.domain.model.OtherCharge
import com.pratha.vehiwallet.domain.model.ServiceLog
import com.pratha.vehiwallet.domain.model.StationPlace

data class DashboardUiState(
    val isLoading: Boolean = true,
    val userName: String = "User",
    val email: String = "",
    val fuelType: String = "",
    val fuelFormType: String = "",
    val fuelFormTypeEdited: Boolean = false,
    val isSavingFuel: Boolean = false,
    val isSavingService: Boolean = false,
    val fuelLogs: List<FuelLog> = emptyList(),
    val serviceLogs: List<ServiceLog> = emptyList(),
    val otherCharges: List<OtherCharge> = emptyList(),
    val stats: DashboardStats = DashboardStats(),
    val isPreviewMode: Boolean = false,
    val mileageMethod: String = "full_tank",
    val fuelGaugeTrigger: Int = 1,
    val gaugeTriggerEnabled: Boolean = true,

    val odometerReading: String = "",
    val fuelDateMillis: Long = 0L,
    val fuelVolume: String = "",
    val fuelPrice: String = "",
    val fuelTotalCost: String = "",
    /** Station name typed or chosen in the form (kept as `location` for compatibility). */
    val location: String = "",
    /** Postal address shown under the station: area, city, state and pincode. */
    val stationAddress: String = "",
    /** Structured place from GPS/OpenStreetMap; null when typed by hand. */
    val stationPlace: StationPlace? = null,
    val stationFieldsEdited: Boolean = false,
    val fuelDateUserSet: Boolean = false,
    val odometerWarning: String? = null,
    val notes: String = "",
    val fullTank: Boolean = false,
    val meterLevel: String = "",
    val meterLevelAfter: String = "",
    val editingFuelLogId: String? = null,
    val editingFuelLog: FuelLog? = null,
    val draftMileageValue: Double? = null,

    val serviceStation: String = "",
    val serviceOdometer: String = "",
    val serviceAmount: String = "",
    val serviceNotes: String = "",

    val otherCategory: String = "",
    val otherAmount: String = "",
    val otherNotes: String = "",

    val message: String? = null,
    val isError: Boolean = false,
    val forceLogout: Boolean = false
) {
    val fuelFormMileageMethod: String get() = editingFuelLog?.mileageMethod ?: mileageMethod
}
