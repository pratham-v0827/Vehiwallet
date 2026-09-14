package com.pratha.vehiwallet.domain.model

import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

internal val utc: TimeZone get() = TimeZone.getTimeZone("UTC")

internal fun instant(dateTime: String, zone: String = "UTC"): Long =
    LocalDateTime.parse(dateTime).atZone(ZoneId.of(zone)).toInstant().toEpochMilli()

internal fun fuel(
    id: String = "f", date: String = "2024-03-10T12:00:00", odo: Double = 1000.0,
    cost: Double = 100.0, station: String = "Station", notes: String = "", zone: String = "UTC"
) = FuelLog(
    id = id, uid = "u", userName = "", userEmail = "", stationName = station,
    odometerReading = odo, fuelVolume = 10.0, fuelPrice = 10.0, fuelTotalCost = cost,
    fuelType = "Petrol", location = "", notes = notes, fullTank = true,
    meterLevel = null, meterLevelAfter = null, mileageMethod = "full_tank",
    gaugeTriggerLevel = null, gaugeTriggerEnabled = null, mileageValue = null,
    dateMillis = instant(date, zone)
)

internal fun service(
    id: String = "s", date: String = "2024-03-10T13:00:00", odo: Double = 1100.0,
    cost: Double = 50.0, station: String = "Garage", notes: String = "", zone: String = "UTC"
) = ServiceLog(id, "u", station, odo, cost, notes, instant(date, zone))

internal fun other(date: String = "2024-03-10T14:00:00", cost: Double = 25.0) =
    OtherCharge("o", "u", "Parking", cost, "", instant(date))
