package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class WorkPlatform(val displayName: String) {
    RIDESHARE("Rideshare"),
    DELIVERY("Delivery"),
    FREIGHT("Freight"),
    COURIER("Courier"),
    PRIVATE("Private Hire");

    companion object {
        fun fromRaw(raw: String): WorkPlatform =
            entries.firstOrNull { it.name == raw } ?: RIDESHARE
    }
}

enum class ShiftStatus {
    ACTIVE,
    COMPLETED;

    companion object {
        fun fromRaw(raw: String): ShiftStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class ExpenseCategory(val displayName: String) {
    FUEL("Fuel & Charging"),
    MAINTENANCE("Maintenance"),
    TOLLS("Tolls"),
    PARKING("Parking"),
    CAR_WASH("Car Wash"),
    INSURANCE("Insurance"),
    SUPPLIES("Supplies"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class FuelType(val displayName: String) {
    GAS("Gasoline"),
    HYBRID("Hybrid"),
    EV("Electric"),
    DIESEL("Diesel");

    companion object {
        fun fromRaw(raw: String): FuelType =
            entries.firstOrNull { it.name == raw } ?: GAS
    }
}

enum class DistanceUnit(val label: String, val shortLabel: String) {
    MI("Miles", "mi"),
    KM("Kilometers", "km");

    companion object {
        fun fromRaw(raw: String): DistanceUnit =
            entries.firstOrNull { it.name == raw } ?: MI
    }
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val driverName: String = "Driver",
    val weeklyGoalAmount: Double = 1000.0,
    val mileageRate: Double = 0.70,
    val distanceUnit: String = DistanceUnit.MI.name,
    val currencySymbol: String = "$",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val unitEnum: DistanceUnit
        get() = DistanceUnit.fromRaw(distanceUnit)
}

@Keep
@IgnoreExtraProperties
data class WorkShift(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = WorkPlatform.RIDESHARE.name,
    val vehicleName: String = "",
    val status: String = ShiftStatus.ACTIVE.name,
    val startTimeEpochMs: Long = 0L,
    val endTimeEpochMs: Long = 0L,
    val startOdometer: Double = 0.0,
    val endOdometer: Double = 0.0,
    val distance: Double = 0.0,
    val grossEarnings: Double = 0.0,
    val tips: Double = 0.0,
    val tripCount: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val platformEnum: WorkPlatform
        get() = WorkPlatform.fromRaw(platform)

    val statusEnum: ShiftStatus
        get() = ShiftStatus.fromRaw(status)

    val totalPay: Double
        get() = grossEarnings + tips

    fun durationMillis(nowMs: Long = System.currentTimeMillis()): Long {
        if (startTimeEpochMs <= 0L) return 0L
        val end = if (statusEnum == ShiftStatus.COMPLETED && endTimeEpochMs >= startTimeEpochMs) {
            endTimeEpochMs
        } else {
            maxOf(nowMs, startTimeEpochMs)
        }
        return (end - startTimeEpochMs).coerceAtLeast(0L)
    }
}

@Keep
@IgnoreExtraProperties
data class TripRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shiftId: String = "",
    val platform: String = WorkPlatform.RIDESHARE.name,
    val pickupLabel: String = "",
    val dropoffLabel: String = "",
    val distance: Double = 0.0,
    val durationMinutes: Long = 0L,
    val basePay: Double = 0.0,
    val tipAmount: Double = 0.0,
    val tripDateEpochMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val platformEnum: WorkPlatform
        get() = WorkPlatform.fromRaw(platform)

    val totalEarnings: Double
        get() = basePay + tipAmount
}

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = ExpenseCategory.FUEL.name,
    val title: String = "",
    val amount: Double = 0.0,
    val odometer: Double = 0.0,
    val fuelUnits: Double = 0.0,
    val taxDeductible: Boolean = true,
    val expenseDateEpochMs: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ExpenseCategory
        get() = ExpenseCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class VehicleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val plateNumber: String = "",
    val currentOdometer: Double = 0.0,
    val nextServiceOdometer: Double = 0.0,
    val nextServiceLabel: String = "Oil & Filter Service",
    val fuelType: String = FuelType.GAS.name,
    val primaryVehicle: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fuelTypeEnum: FuelType
        get() = FuelType.fromRaw(fuelType)

    val distanceToService: Double
        get() = nextServiceOdometer - currentOdometer
}
