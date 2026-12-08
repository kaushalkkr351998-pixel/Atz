package com.example.data

import android.content.Context
import android.util.Log
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Local on-device JSON store used when the driver opens the app before signing in with Google.
 * Starts completely empty (no demo/sample data) and persists real user entries across restarts
 * without touching Firebase Auth or Cloud Firestore until the user signs in.
 */
class LocalDriveWorkStore(
    context: Context
) : DriveWorkDataSource {

    companion object {
        const val GUEST_USER_ID = "local_guest"
        private const val FILE_NAME = "drivework_local_data.json"
        private const val TAG = "LocalDriveWorkStore"
    }

    private val storageFile = File(context.applicationContext.filesDir, FILE_NAME)

    private val _profile = MutableStateFlow<DriverProfile?>(
        DriverProfile(
            id = GUEST_USER_ID,
            userId = GUEST_USER_ID,
            driverName = "Driver",
            weeklyGoalAmount = 1000.0,
            mileageRate = 0.70,
            distanceUnit = DistanceUnit.MI.name,
            currencySymbol = "$"
        )
    )
    private val _shifts = MutableStateFlow<List<WorkShift>>(emptyList())
    private val _trips = MutableStateFlow<List<TripRecord>>(emptyList())
    private val _expenses = MutableStateFlow<List<ExpenseRecord>>(emptyList())
    private val _vehicles = MutableStateFlow<List<VehicleRecord>>(emptyList())

    init {
        loadFromDisk()
    }

    override fun observeProfile(userId: String): Flow<DriverProfile?> = _profile.asStateFlow()
    override fun observeShifts(userId: String): Flow<List<WorkShift>> = _shifts.asStateFlow()
    override fun observeTrips(userId: String): Flow<List<TripRecord>> = _trips.asStateFlow()
    override fun observeExpenses(userId: String): Flow<List<ExpenseRecord>> = _expenses.asStateFlow()
    override fun observeVehicles(userId: String): Flow<List<VehicleRecord>> = _vehicles.asStateFlow()

    override suspend fun ensureProfile(userId: String, defaultName: String): Result<Unit> =
        Result.success(Unit)

    override suspend fun updateProfile(
        userId: String,
        driverName: String,
        weeklyGoalAmount: Double,
        mileageRate: Double,
        distanceUnit: DistanceUnit,
        currencySymbol: String
    ): Result<Unit> {
        val safeName = driverName.trim().take(80)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Driver name cannot be empty."))
        _profile.update { current ->
            (current ?: DriverProfile(id = GUEST_USER_ID, userId = GUEST_USER_ID)).copy(
                driverName = safeName,
                weeklyGoalAmount = weeklyGoalAmount,
                mileageRate = mileageRate,
                distanceUnit = distanceUnit.name,
                currencySymbol = currencySymbol.trim().ifBlank { "$" }.take(5),
                updatedAt = Timestamp.now()
            )
        }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun startShift(
        userId: String,
        platform: WorkPlatform,
        vehicleName: String,
        startOdometer: Double,
        notes: String
    ): Result<String> {
        val id = "local_shift_${UUID.randomUUID().toString().take(8)}"
        val shift = WorkShift(
            id = id,
            userId = GUEST_USER_ID,
            platform = platform.name,
            vehicleName = vehicleName.trim().take(60),
            status = ShiftStatus.ACTIVE.name,
            startTimeEpochMs = System.currentTimeMillis(),
            endTimeEpochMs = 0L,
            startOdometer = startOdometer,
            endOdometer = startOdometer,
            distance = 0.0,
            grossEarnings = 0.0,
            tips = 0.0,
            tripCount = 0L,
            notes = notes.trim().take(300),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _shifts.update { listOf(shift) + it }
        saveToDisk()
        return Result.success(id)
    }

    override suspend fun completeShift(
        userId: String,
        shift: WorkShift,
        endOdometer: Double,
        finalDistance: Double,
        finalGrossEarnings: Double,
        finalTips: Double,
        notes: String
    ): Result<Unit> {
        val endMs = maxOf(System.currentTimeMillis(), shift.startTimeEpochMs)
        _shifts.update { list ->
            list.map { item ->
                if (item.id == shift.id) {
                    item.copy(
                        status = ShiftStatus.COMPLETED.name,
                        endTimeEpochMs = endMs,
                        endOdometer = endOdometer,
                        distance = finalDistance,
                        grossEarnings = finalGrossEarnings,
                        tips = finalTips,
                        notes = notes.trim().take(300),
                        updatedAt = Timestamp.now()
                    )
                } else {
                    item
                }
            }
        }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun deleteShift(userId: String, shiftId: String): Result<Unit> {
        _shifts.update { it.filterNot { s -> s.id == shiftId } }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun addTrip(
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
    ): Result<Unit> {
        val linkedShiftId = if (activeShift?.statusEnum == ShiftStatus.ACTIVE) activeShift.id else ""
        val trip = TripRecord(
            id = "local_trip_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_USER_ID,
            shiftId = linkedShiftId,
            platform = platform.name,
            pickupLabel = pickupLabel.trim().take(100),
            dropoffLabel = dropoffLabel.trim().take(100),
            distance = distance,
            durationMinutes = durationMinutes,
            basePay = basePay,
            tipAmount = tipAmount,
            tripDateEpochMs = System.currentTimeMillis(),
            notes = notes.trim().take(250),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _trips.update { listOf(trip) + it }
        if (linkedShiftId.isNotEmpty()) {
            _shifts.update { list ->
                list.map { s ->
                    if (s.id == linkedShiftId) {
                        s.copy(
                            distance = s.distance + distance,
                            grossEarnings = s.grossEarnings + basePay,
                            tips = s.tips + tipAmount,
                            tripCount = s.tripCount + 1L,
                            updatedAt = Timestamp.now()
                        )
                    } else {
                        s
                    }
                }
            }
        }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun deleteTrip(userId: String, tripId: String): Result<Unit> {
        _trips.update { it.filterNot { t -> t.id == tripId } }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun addExpense(
        userId: String,
        category: ExpenseCategory,
        title: String,
        amount: Double,
        odometer: Double,
        fuelUnits: Double,
        taxDeductible: Boolean,
        notes: String
    ): Result<Unit> {
        val exp = ExpenseRecord(
            id = "local_exp_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_USER_ID,
            category = category.name,
            title = title.trim().take(100),
            amount = amount,
            odometer = odometer,
            fuelUnits = fuelUnits,
            taxDeductible = taxDeductible,
            expenseDateEpochMs = System.currentTimeMillis(),
            notes = notes.trim().take(250),
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _expenses.update { listOf(exp) + it }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        _expenses.update { it.filterNot { e -> e.id == expenseId } }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun addVehicle(
        userId: String,
        name: String,
        plateNumber: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String,
        fuelType: FuelType,
        primaryVehicle: Boolean
    ): Result<Unit> {
        val veh = VehicleRecord(
            id = "local_veh_${UUID.randomUUID().toString().take(8)}",
            userId = GUEST_USER_ID,
            name = name.trim().take(60),
            plateNumber = plateNumber.trim().take(20),
            currentOdometer = currentOdometer,
            nextServiceOdometer = nextServiceOdometer,
            nextServiceLabel = nextServiceLabel.trim().take(80),
            fuelType = fuelType.name,
            primaryVehicle = primaryVehicle,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        _vehicles.update { (listOf(veh) + it).sortedByDescending { v -> v.primaryVehicle } }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun updateVehicleOdometer(
        userId: String,
        vehicleId: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String
    ): Result<Unit> {
        _vehicles.update { list ->
            list.map { v ->
                if (v.id == vehicleId) {
                    v.copy(
                        currentOdometer = currentOdometer,
                        nextServiceOdometer = nextServiceOdometer,
                        nextServiceLabel = nextServiceLabel.trim().take(80),
                        updatedAt = Timestamp.now()
                    )
                } else {
                    v
                }
            }
        }
        saveToDisk()
        return Result.success(Unit)
    }

    override suspend fun deleteVehicle(userId: String, vehicleId: String): Result<Unit> {
        _vehicles.update { it.filterNot { v -> v.id == vehicleId } }
        saveToDisk()
        return Result.success(Unit)
    }

    private suspend fun saveToDisk() = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject()
            _profile.value?.let { p ->
                root.put(
                    "profile",
                    JSONObject().apply {
                        put("driverName", p.driverName)
                        put("weeklyGoalAmount", p.weeklyGoalAmount)
                        put("mileageRate", p.mileageRate)
                        put("distanceUnit", p.distanceUnit)
                        put("currencySymbol", p.currencySymbol)
                    }
                )
            }
            root.put(
                "shifts",
                JSONArray().apply {
                    _shifts.value.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("platform", s.platform)
                                put("vehicleName", s.vehicleName)
                                put("status", s.status)
                                put("startTimeEpochMs", s.startTimeEpochMs)
                                put("endTimeEpochMs", s.endTimeEpochMs)
                                put("startOdometer", s.startOdometer)
                                put("endOdometer", s.endOdometer)
                                put("distance", s.distance)
                                put("grossEarnings", s.grossEarnings)
                                put("tips", s.tips)
                                put("tripCount", s.tripCount)
                                put("notes", s.notes)
                            }
                        )
                    }
                }
            )
            root.put(
                "trips",
                JSONArray().apply {
                    _trips.value.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("shiftId", t.shiftId)
                                put("platform", t.platform)
                                put("pickupLabel", t.pickupLabel)
                                put("dropoffLabel", t.dropoffLabel)
                                put("distance", t.distance)
                                put("durationMinutes", t.durationMinutes)
                                put("basePay", t.basePay)
                                put("tipAmount", t.tipAmount)
                                put("tripDateEpochMs", t.tripDateEpochMs)
                                put("notes", t.notes)
                            }
                        )
                    }
                }
            )
            root.put(
                "expenses",
                JSONArray().apply {
                    _expenses.value.forEach { e ->
                        put(
                            JSONObject().apply {
                                put("id", e.id)
                                put("category", e.category)
                                put("title", e.title)
                                put("amount", e.amount)
                                put("odometer", e.odometer)
                                put("fuelUnits", e.fuelUnits)
                                put("taxDeductible", e.taxDeductible)
                                put("expenseDateEpochMs", e.expenseDateEpochMs)
                                put("notes", e.notes)
                            }
                        )
                    }
                }
            )
            root.put(
                "vehicles",
                JSONArray().apply {
                    _vehicles.value.forEach { v ->
                        put(
                            JSONObject().apply {
                                put("id", v.id)
                                put("name", v.name)
                                put("plateNumber", v.plateNumber)
                                put("currentOdometer", v.currentOdometer)
                                put("nextServiceOdometer", v.nextServiceOdometer)
                                put("nextServiceLabel", v.nextServiceLabel)
                                put("fuelType", v.fuelType)
                                put("primaryVehicle", v.primaryVehicle)
                            }
                        )
                    }
                }
            )
            storageFile.writeText(root.toString())
        } catch (e: Exception) {
            Log.w(TAG, "Failed saving local data: ${e.message}")
        }
    }

    private fun loadFromDisk() {
        try {
            if (!storageFile.exists()) return
            val root = JSONObject(storageFile.readText())
            root.optJSONObject("profile")?.let { p ->
                _profile.value = DriverProfile(
                    id = GUEST_USER_ID,
                    userId = GUEST_USER_ID,
                    driverName = p.optString("driverName", "Driver"),
                    weeklyGoalAmount = p.optDouble("weeklyGoalAmount", 1000.0),
                    mileageRate = p.optDouble("mileageRate", 0.70),
                    distanceUnit = p.optString("distanceUnit", DistanceUnit.MI.name),
                    currencySymbol = p.optString("currencySymbol", "$")
                )
            }
            root.optJSONArray("shifts")?.let { arr ->
                _shifts.value = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { s ->
                        WorkShift(
                            id = s.optString("id"),
                            userId = GUEST_USER_ID,
                            platform = s.optString("platform", WorkPlatform.RIDESHARE.name),
                            vehicleName = s.optString("vehicleName"),
                            status = s.optString("status", ShiftStatus.COMPLETED.name),
                            startTimeEpochMs = s.optLong("startTimeEpochMs"),
                            endTimeEpochMs = s.optLong("endTimeEpochMs"),
                            startOdometer = s.optDouble("startOdometer"),
                            endOdometer = s.optDouble("endOdometer"),
                            distance = s.optDouble("distance"),
                            grossEarnings = s.optDouble("grossEarnings"),
                            tips = s.optDouble("tips"),
                            tripCount = s.optLong("tripCount"),
                            notes = s.optString("notes")
                        )
                    }
                }
            }
            root.optJSONArray("trips")?.let { arr ->
                _trips.value = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { t ->
                        TripRecord(
                            id = t.optString("id"),
                            userId = GUEST_USER_ID,
                            shiftId = t.optString("shiftId"),
                            platform = t.optString("platform", WorkPlatform.RIDESHARE.name),
                            pickupLabel = t.optString("pickupLabel"),
                            dropoffLabel = t.optString("dropoffLabel"),
                            distance = t.optDouble("distance"),
                            durationMinutes = t.optLong("durationMinutes"),
                            basePay = t.optDouble("basePay"),
                            tipAmount = t.optDouble("tipAmount"),
                            tripDateEpochMs = t.optLong("tripDateEpochMs"),
                            notes = t.optString("notes")
                        )
                    }
                }
            }
            root.optJSONArray("expenses")?.let { arr ->
                _expenses.value = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { e ->
                        ExpenseRecord(
                            id = e.optString("id"),
                            userId = GUEST_USER_ID,
                            category = e.optString("category", ExpenseCategory.OTHER.name),
                            title = e.optString("title"),
                            amount = e.optDouble("amount"),
                            odometer = e.optDouble("odometer"),
                            fuelUnits = e.optDouble("fuelUnits"),
                            taxDeductible = e.optBoolean("taxDeductible", true),
                            expenseDateEpochMs = e.optLong("expenseDateEpochMs"),
                            notes = e.optString("notes")
                        )
                    }
                }
            }
            root.optJSONArray("vehicles")?.let { arr ->
                _vehicles.value = (0 until arr.length()).mapNotNull { i ->
                    arr.optJSONObject(i)?.let { v ->
                        VehicleRecord(
                            id = v.optString("id"),
                            userId = GUEST_USER_ID,
                            name = v.optString("name"),
                            plateNumber = v.optString("plateNumber"),
                            currentOdometer = v.optDouble("currentOdometer"),
                            nextServiceOdometer = v.optDouble("nextServiceOdometer"),
                            nextServiceLabel = v.optString("nextServiceLabel"),
                            fuelType = v.optString("fuelType", FuelType.GAS.name),
                            primaryVehicle = v.optBoolean("primaryVehicle", false)
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed loading local data: ${e.message}")
        }
    }
}
