package com.example.data

import kotlinx.coroutines.flow.Flow

interface DriveWorkDataSource {
    fun observeProfile(userId: String): Flow<DriverProfile?>
    fun observeShifts(userId: String): Flow<List<WorkShift>>
    fun observeTrips(userId: String): Flow<List<TripRecord>>
    fun observeExpenses(userId: String): Flow<List<ExpenseRecord>>
    fun observeVehicles(userId: String): Flow<List<VehicleRecord>>

    suspend fun ensureProfile(userId: String, defaultName: String): Result<Unit>
    suspend fun updateProfile(
        userId: String,
        driverName: String,
        weeklyGoalAmount: Double,
        mileageRate: Double,
        distanceUnit: DistanceUnit,
        currencySymbol: String
    ): Result<Unit>

    suspend fun startShift(
        userId: String,
        platform: WorkPlatform,
        vehicleName: String,
        startOdometer: Double,
        notes: String
    ): Result<String>

    suspend fun completeShift(
        userId: String,
        shift: WorkShift,
        endOdometer: Double,
        finalDistance: Double,
        finalGrossEarnings: Double,
        finalTips: Double,
        notes: String
    ): Result<Unit>

    suspend fun deleteShift(userId: String, shiftId: String): Result<Unit>

    suspend fun addTrip(
        userId: String,
        activeShift: WorkShift?,
        platform: WorkPlatform,
        pickupLabel: String,
        dropoffLabel: String,
        distance: Double,
        durationMinutes: Long,
        basePay: Double,
        tipAmount: Double,
        notes: String
    ): Result<Unit>

    suspend fun deleteTrip(userId: String, tripId: String): Result<Unit>

    suspend fun addExpense(
        userId: String,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        odometer: Double,
        fuelUnits: Double,
        taxDeductible: Boolean,
        notes: String
    ): Result<Unit>

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit>

    suspend fun addVehicle(
        userId: String,
        name: String,
        plateNumber: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String,
        fuelType: FuelType,
        primaryVehicle: Boolean
    ): Result<Unit>

    suspend fun updateVehicleOdometer(
        userId: String,
        vehicleId: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String
    ): Result<Unit>

    suspend fun deleteVehicle(userId: String, vehicleId: String): Result<Unit>
}
