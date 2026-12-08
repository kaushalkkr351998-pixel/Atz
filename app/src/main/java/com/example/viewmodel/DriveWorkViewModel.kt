package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DistanceUnit
import com.example.data.DriveWorkDataSource
import com.example.data.DriverProfile
import com.example.data.ExpenseCategory
import com.example.data.ExpenseRecord
import com.example.data.FuelType
import com.example.data.ShiftStatus
import com.example.data.TripRecord
import com.example.data.UiState
import com.example.data.VehicleRecord
import com.example.data.WorkPlatform
import com.example.data.WorkShift
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyMetric(
    val dayLabel: String,
    val earnings: Double,
    val expenses: Double
)

data class CategorySpend(
    val category: ExpenseCategory,
    val amount: Double,
    val share: Float
)

data class DriveWorkDashboardState(
    val profile: DriverProfile,
    val shifts: List<WorkShift>,
    val trips: List<TripRecord>,
    val expenses: List<ExpenseRecord>,
    val vehicles: List<VehicleRecord>,
    val activeShift: WorkShift?,
    val primaryVehicle: VehicleRecord?,
    val todayGrossEarnings: Double,
    val todayExpenses: Double,
    val todayNetProfit: Double,
    val todayDistance: Double,
    val weekGrossEarnings: Double,
    val weekExpenses: Double,
    val weekNetProfit: Double,
    val weekDistance: Double,
    val weekHoursWorked: Double,
    val hourlyRate: Double,
    val weeklyGoalProgress: Float,
    val estimatedTaxDeduction: Double,
    val totalDeductibleExpenses: Double,
    val dailySeries: List<DailyMetric>,
    val categoryBreakdown: List<CategorySpend>
)

class DriveWorkViewModel(
    private val repository: DriveWorkDataSource,
    private val currentUserId: String,
    defaultDisplayName: String
) : ViewModel() {

    private val _nowEpochMs = MutableStateFlow(System.currentTimeMillis())
    val nowEpochMs: StateFlow<Long> = _nowEpochMs.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<UiState<DriveWorkDashboardState>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeShifts(currentUserId),
        repository.observeTrips(currentUserId),
        repository.observeExpenses(currentUserId),
        repository.observeVehicles(currentUserId)
    ) { profile, shifts, trips, expenses, vehicles ->
        val resolvedProfile = profile ?: DriverProfile(
            id = currentUserId,
            userId = currentUserId,
            driverName = defaultDisplayName.ifBlank { "Driver" }
        )
        UiState.Success(
            buildDashboardState(
                profile = resolvedProfile,
                shifts = shifts,
                trips = trips,
                expenses = expenses,
                vehicles = vehicles
            )
        ) as UiState<DriveWorkDashboardState>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing DriveWork streams", rootError)
            emit(UiState.Error(rootError.message ?: "Unable to sync your driving workspace."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureProfile(currentUserId, defaultDisplayName)
        }
        viewModelScope.launch {
            while (isActive) {
                _nowEpochMs.value = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    private fun buildDashboardState(
        profile: DriverProfile,
        shifts: List<WorkShift>,
        trips: List<TripRecord>,
        expenses: List<ExpenseRecord>,
        vehicles: List<VehicleRecord>
    ): DriveWorkDashboardState {
        val now = System.currentTimeMillis()
        val startOfToday = startOfDayMillis(now, 0)
        val startOfWeek = startOfDayMillis(now, -6)

        val activeShift = shifts.firstOrNull { it.statusEnum == ShiftStatus.ACTIVE }
        val primaryVehicle = vehicles.firstOrNull { it.primaryVehicle } ?: vehicles.firstOrNull()

        val todayTrips = trips.filter { it.tripDateEpochMs >= startOfToday }
        val weekTrips = trips.filter { it.tripDateEpochMs >= startOfWeek }

        val todayShifts = shifts.filter { it.startTimeEpochMs >= startOfToday }
        val weekShifts = shifts.filter { it.startTimeEpochMs >= startOfWeek }

        // Avoid double-counting trips that were already rolled into a shift's totals:
        // Use standalone trips + shift totals when shifts exist, or sum trips directly if higher.
        val todayStandaloneTrips = todayTrips.filter { it.shiftId.isBlank() }
        val weekStandaloneTrips = weekTrips.filter { it.shiftId.isBlank() }

        val todayGross = todayShifts.sumOf { it.totalPay } + todayStandaloneTrips.sumOf { it.totalEarnings }
        val weekGross = weekShifts.sumOf { it.totalPay } + weekStandaloneTrips.sumOf { it.totalEarnings }

        val todayDist = todayShifts.sumOf { it.distance } + todayStandaloneTrips.sumOf { it.distance }
        val weekDist = weekShifts.sumOf { it.distance } + weekStandaloneTrips.sumOf { it.distance }

        val todayExp = expenses.filter { it.expenseDateEpochMs >= startOfToday }.sumOf { it.amount }
        val weekExp = expenses.filter { it.expenseDateEpochMs >= startOfWeek }.sumOf { it.amount }

        val weekShiftHours = weekShifts.sumOf { it.durationMillis(now) } / 3_600_000.0
        val weekStandaloneHours = weekStandaloneTrips.sumOf { it.durationMinutes } / 60.0
        val totalWeekHours = weekShiftHours + weekStandaloneHours
        val hourlyRate = if (totalWeekHours > 0.05) weekGross / totalWeekHours else 0.0

        val goalProgress = if (profile.weeklyGoalAmount > 0.0) {
            (weekGross / profile.weeklyGoalAmount).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val totalAllDist = shifts.sumOf { it.distance } +
            trips.filter { it.shiftId.isBlank() }.sumOf { it.distance }
        val estimatedMileageDeduction = totalAllDist * profile.mileageRate
        val totalDeductibleExpenses = expenses.filter { it.taxDeductible }.sumOf { it.amount }

        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val dailySeries = (6 downTo 0).map { daysAgo ->
            val dayStart = startOfDayMillis(now, -daysAgo)
            val dayEnd = startOfDayMillis(now, -daysAgo + 1)
            val dayShiftPay = shifts
                .filter { it.startTimeEpochMs in dayStart until dayEnd }
                .sumOf { it.totalPay }
            val daySoloPay = trips
                .filter { it.shiftId.isBlank() && it.tripDateEpochMs in dayStart until dayEnd }
                .sumOf { it.totalEarnings }
            val dayExp = expenses
                .filter { it.expenseDateEpochMs in dayStart until dayEnd }
                .sumOf { it.amount }
            DailyMetric(
                dayLabel = dayFormat.format(Date(dayStart)),
                earnings = dayShiftPay + daySoloPay,
                expenses = dayExp
            )
        }

        val totalExpenseSum = expenses.sumOf { it.amount }.coerceAtLeast(0.01)
        val categoryBreakdown = expenses
            .groupBy { it.categoryEnum }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategorySpend(
                    category = cat,
                    amount = sum,
                    share = (sum / totalExpenseSum).toFloat().coerceIn(0f, 1f)
                )
            }
            .sortedByDescending { it.amount }

        return DriveWorkDashboardState(
            profile = profile,
            shifts = shifts,
            trips = trips,
            expenses = expenses,
            vehicles = vehicles,
            activeShift = activeShift,
            primaryVehicle = primaryVehicle,
            todayGrossEarnings = todayGross,
            todayExpenses = todayExp,
            todayNetProfit = todayGross - todayExp,
            todayDistance = todayDist,
            weekGrossEarnings = weekGross,
            weekExpenses = weekExp,
            weekNetProfit = weekGross - weekExp,
            weekDistance = weekDist,
            weekHoursWorked = totalWeekHours,
            hourlyRate = hourlyRate,
            weeklyGoalProgress = goalProgress,
            estimatedTaxDeduction = estimatedMileageDeduction,
            totalDeductibleExpenses = totalDeductibleExpenses,
            dailySeries = dailySeries,
            categoryBreakdown = categoryBreakdown
        )
    }

    private fun startOfDayMillis(nowMs: Long, dayOffset: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset)
        }
        return cal.timeInMillis
    }

    // --- USER ACTIONS ---

    fun startShift(
        platform: WorkPlatform,
        vehicleName: String,
        startOdometer: Double,
        notes: String
    ) {
        runAction("Shift started! Drive safe.") {
            repository.startShift(currentUserId, platform, vehicleName, startOdometer, notes)
                .map { Unit }
        }
    }

    fun completeShift(
        shift: WorkShift,
        endOdometer: Double,
        finalDistance: Double,
        finalGrossEarnings: Double,
        finalTips: Double,
        notes: String
    ) {
        runAction("Shift completed and saved.") {
            repository.completeShift(
                userId = currentUserId,
                shift = shift,
                endOdometer = endOdometer,
                finalDistance = finalDistance,
                finalGrossEarnings = finalGrossEarnings,
                finalTips = finalTips,
                notes = notes
            )
        }
    }

    fun deleteShift(shiftId: String) {
        runAction("Shift removed.") {
            repository.deleteShift(currentUserId, shiftId)
        }
    }

    fun addTrip(
        activeShift: WorkShift?,
        platform: WorkPlatform,
        pickupLabel: String,
        dropoffLabel: String,
        distance: Double,
        durationMinutes: Long,
        basePay: Double,
        tipAmount: Double,
        notes: String
    ) {
        runAction("Trip logged.") {
            repository.addTrip(
                userId = currentUserId,
                activeShift = activeShift,
                platform = platform,
                pickupLabel = pickupLabel,
                dropoffLabel = dropoffLabel,
                distance = distance,
                durationMinutes = durationMinutes,
                basePay = basePay,
                tipAmount = tipAmount,
                notes = notes
            )
        }
    }

    fun deleteTrip(tripId: String) {
        runAction("Trip deleted.") {
            repository.deleteTrip(currentUserId, tripId)
        }
    }

    fun addExpense(
        category: ExpenseCategory,
        title: String,
        amount: Double,
        odometer: Double,
        fuelUnits: Double,
        taxDeductible: Boolean,
        notes: String
    ) {
        runAction("Expense recorded.") {
            repository.addExpense(
                userId = currentUserId,
                category = category,
                title = title,
                amount = amount,
                odometer = odometer,
                fuelUnits = fuelUnits,
                taxDeductible = taxDeductible,
                notes = notes
            )
        }
    }

    fun deleteExpense(expenseId: String) {
        runAction("Expense deleted.") {
            repository.deleteExpense(currentUserId, expenseId)
        }
    }

    fun addVehicle(
        name: String,
        plateNumber: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String,
        fuelType: FuelType,
        primaryVehicle: Boolean
    ) {
        runAction("Vehicle added to garage.") {
            repository.addVehicle(
                userId = currentUserId,
                name = name,
                plateNumber = plateNumber,
                currentOdometer = currentOdometer,
                nextServiceOdometer = nextServiceOdometer,
                nextServiceLabel = nextServiceLabel,
                fuelType = fuelType,
                primaryVehicle = primaryVehicle
            )
        }
    }

    fun updateVehicleOdometer(
        vehicleId: String,
        currentOdometer: Double,
        nextServiceOdometer: Double,
        nextServiceLabel: String
    ) {
        runAction("Vehicle odometer updated.") {
            repository.updateVehicleOdometer(
                userId = currentUserId,
                vehicleId = vehicleId,
                currentOdometer = currentOdometer,
                nextServiceOdometer = nextServiceOdometer,
                nextServiceLabel = nextServiceLabel
            )
        }
    }

    fun deleteVehicle(vehicleId: String) {
        runAction("Vehicle removed.") {
            repository.deleteVehicle(currentUserId, vehicleId)
        }
    }

    fun updateProfile(
        driverName: String,
        weeklyGoalAmount: Double,
        mileageRate: Double,
        distanceUnit: DistanceUnit,
        currencySymbol: String
    ) {
        runAction("Driver settings saved.") {
            repository.updateProfile(
                userId = currentUserId,
                driverName = driverName,
                weeklyGoalAmount = weeklyGoalAmount,
                mileageRate = mileageRate,
                distanceUnit = distanceUnit,
                currencySymbol = currencySymbol
            )
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = block()
                if (result.isSuccess) {
                    _messages.tryEmit(successMessage)
                } else {
                    val errMsg = result.exceptionOrNull()?.localizedMessage
                        ?: "Action could not be completed. Please check your inputs."
                    _messages.tryEmit(errMsg)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "DriveWorkVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
