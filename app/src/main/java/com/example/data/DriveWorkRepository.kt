package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DriveWorkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : DriveWorkDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- REALTIME OBSERVATION STREAMS ---

    override fun observeProfile(userId: String): Flow<DriverProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DriverProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    override fun observeShifts(userId: String): Flow<List<WorkShift>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/shifts"
        emitAll(
            userDoc(userId).collection("shifts")
                .orderBy("startTimeEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WorkShift::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeTrips(userId: String): Flow<List<TripRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/trips"
        emitAll(
            userDoc(userId).collection("trips")
                .orderBy("tripDateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TripRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeExpenses(userId: String): Flow<List<ExpenseRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/expenses"
        emitAll(
            userDoc(userId).collection("expenses")
                .orderBy("expenseDateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeVehicles(userId: String): Flow<List<VehicleRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/vehicles"
        emitAll(
            userDoc(userId).collection("vehicles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VehicleRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<VehicleRecord> { it.primaryVehicle }
                            .thenBy { it.name.lowercase() }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    // --- PROFILE MUTATIONS ---

    override suspend fun ensureProfile(userId: String, defaultName: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = defaultName.trim().ifBlank { "Driver" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "driverName" to safeName,
                    "weeklyGoalAmount" to 1000.0,
                    "mileageRate" to 0.70,
                    "distanceUnit" to DistanceUnit.MI.name,
                    "currencySymbol" to "$",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfile(
        userId: String,
        driverName: String,
        weeklyGoalAmount: Double,
        mileageRate: Double,
        distanceUnit: DistanceUnit,
        currencySymbol: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = driverName.trim().take(80)
            require(safeName.isNotEmpty()) { "Driver name cannot be empty." }
            require(weeklyGoalAmount in 0.0..100000.0) { "Weekly goal must be between 0 and 100,000." }
            require(mileageRate in 0.0..10.0) { "Mileage rate must be between 0 and 10." }
            val safeCurrency = currencySymbol.trim().ifBlank { "$" }.take(5)

            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "driverName" to safeName,
                        "weeklyGoalAmount" to weeklyGoalAmount,
                        "mileageRate" to mileageRate,
                        "distanceUnit" to distanceUnit.name,
                        "currencySymbol" to safeCurrency,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "driverName" to safeName,
                        "weeklyGoalAmount" to weeklyGoalAmount,
                        "mileageRate" to mileageRate,
                        "distanceUnit" to distanceUnit.name,
                        "currencySymbol" to safeCurrency,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SHIFT MUTATIONS ---

    override suspend fun startShift(
        userId: String,
        platform: WorkPlatform,
        vehicleName: String,
        startOdometer: Double,
        notes: String
    ): Result<String> {
        var docPath = "users/$userId/shifts"
        return try {
            val uid = requireUserId(userId)
            require(startOdometer in 0.0..2000000.0) { "Start odometer must be between 0 and 2,000,000." }
            val docRef = userDoc(uid).collection("shifts").document()
            docPath = docRef.path
            val nowMs = System.currentTimeMillis()
            val payload = mapOf(
                "userId" to uid,
                "platform" to platform.name,
                "vehicleName" to vehicleName.trim().take(60),
                "status" to ShiftStatus.ACTIVE.name,
                "startTimeEpochMs" to nowMs,
                "endTimeEpochMs" to 0L,
                "startOdometer" to startOdometer,
                "endOdometer" to startOdometer,
                "distance" to 0.0,
                "grossEarnings" to 0.0,
                "tips" to 0.0,
                "tripCount" to 0L,
                "notes" to notes.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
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
        val docPath = "users/$userId/shifts/${shift.id}"
        return try {
            val uid = requireUserId(userId)
            require(shift.id.isNotBlank()) { "Shift ID cannot be blank." }
            require(shift.statusEnum == ShiftStatus.ACTIVE) { "Shift is already completed." }
            require(endOdometer in 0.0..2000000.0) { "End odometer out of range." }
            require(finalDistance in 0.0..50000.0) { "Distance must be between 0 and 50,000." }
            require(finalGrossEarnings in 0.0..100000.0) { "Earnings out of range." }
            require(finalTips in 0.0..50000.0) { "Tips out of range." }

            val endMs = maxOf(System.currentTimeMillis(), shift.startTimeEpochMs)
            val docRef = userDoc(uid).collection("shifts").document(shift.id)
            docRef.update(
                mapOf(
                    "status" to ShiftStatus.COMPLETED.name,
                    "endTimeEpochMs" to endMs,
                    "endOdometer" to endOdometer,
                    "distance" to finalDistance,
                    "grossEarnings" to finalGrossEarnings,
                    "tips" to finalTips,
                    "tripCount" to shift.tripCount.coerceIn(0L, 500L),
                    "notes" to notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteShift(userId: String, shiftId: String): Result<Unit> {
        val docPath = "users/$userId/shifts/$shiftId"
        return try {
            val uid = requireUserId(userId)
            require(shiftId.isNotBlank()) { "Shift ID cannot be blank." }
            userDoc(uid).collection("shifts").document(shiftId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- TRIP MUTATIONS ---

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
        var docPath = "users/$userId/trips"
        return try {
            val uid = requireUserId(userId)
            val cleanPickup = pickupLabel.trim().take(100)
            val cleanDropoff = dropoffLabel.trim().take(100)
            require(cleanPickup.isNotEmpty()) { "Pickup location is required." }
            require(cleanDropoff.isNotEmpty()) { "Dropoff location is required." }
            require(distance in 0.0..5000.0) { "Trip distance must be between 0 and 5,000." }
            require(durationMinutes in 0L..1440L) { "Duration must be between 0 and 1,440 minutes." }
            require(basePay in 0.0..50000.0) { "Base pay must be between 0 and 50,000." }
            require(tipAmount in 0.0..10000.0) { "Tip must be between 0 and 10,000." }

            val tripRef = userDoc(uid).collection("trips").document()
            docPath = tripRef.path
            val linkedShiftId = if (activeShift?.statusEnum == ShiftStatus.ACTIVE && activeShift.id.isNotBlank()) {
                activeShift.id
            } else {
                ""
            }
            val payload = mapOf(
                "userId" to uid,
                "shiftId" to linkedShiftId,
                "platform" to platform.name,
                "pickupLabel" to cleanPickup,
                "dropoffLabel" to cleanDropoff,
                "distance" to distance,
                "durationMinutes" to durationMinutes,
                "basePay" to basePay,
                "tipAmount" to tipAmount,
                "tripDateEpochMs" to System.currentTimeMillis(),
                "notes" to notes.trim().take(250),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(tripRef, payload)
            if (linkedShiftId.isNotEmpty() && activeShift != null) {
                val shiftRef = userDoc(uid).collection("shifts").document(linkedShiftId)
                batch.update(
                    shiftRef,
                    mapOf(
                        "distance" to (activeShift.distance + distance).coerceAtMost(50000.0),
                        "grossEarnings" to (activeShift.grossEarnings + basePay).coerceAtMost(100000.0),
                        "tips" to (activeShift.tips + tipAmount).coerceAtMost(50000.0),
                        "tripCount" to (activeShift.tripCount + 1L).coerceAtMost(500L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTrip(userId: String, tripId: String): Result<Unit> {
        val docPath = "users/$userId/trips/$tripId"
        return try {
            val uid = requireUserId(userId)
            require(tripId.isNotBlank()) { "Trip ID cannot be blank." }
            userDoc(uid).collection("trips").document(tripId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- EXPENSE MUTATIONS ---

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
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Expense title is required." }
            require(amount > 0.0 && amount <= 100000.0) { "Amount must be greater than 0." }
            require(odometer in 0.0..2000000.0) { "Odometer out of range." }
            require(fuelUnits in 0.0..500.0) { "Fuel units must be between 0 and 500." }

            val expRef = userDoc(uid).collection("expenses").document()
            docPath = expRef.path
            val payload = mapOf(
                "userId" to uid,
                "category" to category.name,
                "title" to cleanTitle,
                "amount" to amount,
                "odometer" to odometer,
                "fuelUnits" to fuelUnits,
                "taxDeductible" to taxDeductible,
                "expenseDateEpochMs" to System.currentTimeMillis(),
                "notes" to notes.trim().take(250),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            expRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        val docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID cannot be blank." }
            userDoc(uid).collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- VEHICLE MUTATIONS ---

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
        var docPath = "users/$userId/vehicles"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Vehicle name is required." }
            require(currentOdometer in 0.0..2000000.0) { "Current odometer out of range." }
            require(nextServiceOdometer in 0.0..2000000.0) { "Next service odometer out of range." }

            val docRef = userDoc(uid).collection("vehicles").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "plateNumber" to plateNumber.trim().take(20),
                "currentOdometer" to currentOdometer,
                "nextServiceOdometer" to nextServiceOdometer,
                "nextServiceLabel" to nextServiceLabel.trim().take(80),
                "fuelType" to fuelType.name,
                "primaryVehicle" to primaryVehicle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateVehicleOdometer(
        userId: String,
        vehicleId: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String
    ): Result<Unit> {
        val docPath = "users/$userId/vehicles/$vehicleId"
        return try {
            val uid = requireUserId(userId)
            require(vehicleId.isNotBlank()) { "Vehicle ID cannot be blank." }
            require(currentOdometer in 0.0..2000000.0) { "Current odometer out of range." }
            require(nextServiceOdometer in 0.0..2000000.0) { "Next service odometer out of range." }

            userDoc(uid).collection("vehicles").document(vehicleId).update(
                mapOf(
                    "currentOdometer" to currentOdometer,
                    "nextServiceOdometer" to nextServiceOdometer,
                    "nextServiceLabel" to nextServiceLabel.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteVehicle(userId: String, vehicleId: String): Result<Unit> {
        val docPath = "users/$userId/vehicles/$vehicleId"
        return try {
            val uid = requireUserId(userId)
            require(vehicleId.isNotBlank()) { "Vehicle ID cannot be blank." }
            userDoc(uid).collection("vehicles").document(vehicleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
