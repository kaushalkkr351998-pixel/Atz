package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DistanceUnit
import com.example.data.DriverProfile
import com.example.data.ExpenseCategory
import com.example.data.FuelType
import com.example.data.VehicleRecord
import com.example.data.WorkPlatform
import com.example.data.WorkShift

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartShiftDialog(
    vehicles: List<VehicleRecord>,
    unit: DistanceUnit,
    onDismiss: () -> Unit,
    onConfirm: (WorkPlatform, String, Double, String) -> Unit
) {
    val defaultVehicle = vehicles.firstOrNull { it.primaryVehicle } ?: vehicles.firstOrNull()
    var platform by remember { mutableStateOf(WorkPlatform.RIDESHARE) }
    var vehicleName by remember { mutableStateOf(defaultVehicle?.name ?: "") }
    var startOdoText by remember {
        mutableStateOf(
            if (defaultVehicle != null && defaultVehicle.currentOdometer > 0) {
                defaultVehicle.currentOdometer.toString()
            } else {
                ""
            }
        )
    }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Start Work Shift") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Work Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WorkPlatform.entries.forEach { item ->
                        FilterChip(
                            selected = platform == item,
                            onClick = { platform = item },
                            label = { Text(item.displayName) }
                        )
                    }
                }

                if (vehicles.isNotEmpty()) {
                    Text("Quick Pick Vehicle", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        vehicles.forEach { v ->
                            FilterChip(
                                selected = vehicleName == v.name,
                                onClick = {
                                    vehicleName = v.name
                                    if (v.currentOdometer > 0) startOdoText = v.currentOdometer.toString()
                                },
                                label = { Text(v.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = vehicleName,
                    onValueChange = { vehicleName = it.take(60) },
                    label = { Text("Vehicle Name") },
                    placeholder = { Text("e.g. Toyota Camry Hybrid") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = startOdoText,
                    onValueChange = { startOdoText = it },
                    label = { Text("Starting Odometer (${unit.shortLabel})") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Shift Notes (optional)") },
                    placeholder = { Text("Airport rush, downtown zone...") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val odo = startOdoText.trim().ifBlank { "0" }.toDoubleOrNull()
                    if (odo == null || odo < 0.0 || odo > 2000000.0) {
                        errorText = "Enter a valid odometer reading between 0 and 2,000,000."
                        return@Button
                    }
                    onConfirm(platform, vehicleName, odo, notes)
                },
                modifier = Modifier.testTag("confirm_start_shift_button")
            ) {
                Text("Go Online")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompleteShiftDialog(
    shift: WorkShift,
    unit: DistanceUnit,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, Double, Double, String) -> Unit
) {
    var endOdoText by remember {
        mutableStateOf(
            (shift.startOdometer + shift.distance).let { if (it > 0) String.format("%.1f", it) else "" }
        )
    }
    var distanceText by remember { mutableStateOf(String.format("%.1f", shift.distance)) }
    var grossText by remember { mutableStateOf(String.format("%.2f", shift.grossEarnings)) }
    var tipsText by remember { mutableStateOf(String.format("%.2f", shift.tips)) }
    var notes by remember { mutableStateOf(shift.notes) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Complete & Lock Shift") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Verify final shift totals before locking this shift into your permanent log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = endOdoText,
                    onValueChange = { value ->
                        endOdoText = value
                        val parsed = value.toDoubleOrNull()
                        if (parsed != null && shift.startOdometer > 0 && parsed >= shift.startOdometer) {
                            distanceText = String.format("%.1f", parsed - shift.startOdometer)
                        }
                    },
                    label = { Text("Ending Odometer (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it },
                    label = { Text("Total Shift Distance (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = grossText,
                        onValueChange = { grossText = it },
                        label = { Text("Base Pay ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tipsText,
                        onValueChange = { tipsText = it },
                        label = { Text("Tips ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(300) },
                    label = { Text("Closing Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val endOdo = endOdoText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val dist = distanceText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val gross = grossText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val tips = tipsText.trim().ifBlank { "0" }.toDoubleOrNull()
                    if (endOdo == null || endOdo < 0.0 || endOdo > 2000000.0) {
                        errorText = "Enter a valid ending odometer."
                        return@Button
                    }
                    if (dist == null || dist < 0.0 || dist > 50000.0) {
                        errorText = "Distance must be between 0 and 50,000."
                        return@Button
                    }
                    if (gross == null || gross < 0.0 || gross > 100000.0) {
                        errorText = "Base pay must be between 0 and 100,000."
                        return@Button
                    }
                    if (tips == null || tips < 0.0 || tips > 50000.0) {
                        errorText = "Tips must be between 0 and 50,000."
                        return@Button
                    }
                    onConfirm(endOdo, dist, gross, tips, notes)
                },
                modifier = Modifier.testTag("confirm_complete_shift_button")
            ) {
                Text("Finish Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTripDialog(
    activeShift: WorkShift?,
    unit: DistanceUnit,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (WorkPlatform, String, String, Double, Long, Double, Double, String) -> Unit
) {
    var platform by remember { mutableStateOf(activeShift?.platformEnum ?: WorkPlatform.RIDESHARE) }
    var pickup by remember { mutableStateOf("") }
    var dropoff by remember { mutableStateOf("") }
    var distanceText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("") }
    var basePayText by remember { mutableStateOf("") }
    var tipText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Log Trip / Job")
                if (activeShift != null) {
                    Text(
                        text = "Auto-syncs to active ${activeShift.platformEnum.displayName} shift",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkPlatform.entries.forEach { item ->
                        FilterChip(
                            selected = platform == item,
                            onClick = { platform = item },
                            label = { Text(item.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = pickup,
                    onValueChange = { pickup = it.take(100) },
                    label = { Text("Pickup Zone / Client *") },
                    placeholder = { Text("e.g. Midtown Station") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_pickup_input")
                )

                OutlinedTextField(
                    value = dropoff,
                    onValueChange = { dropoff = it.take(100) },
                    label = { Text("Dropoff Destination *") },
                    placeholder = { Text("e.g. Airport Terminal 2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_dropoff_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = basePayText,
                        onValueChange = { basePayText = it },
                        label = { Text("Fare ($currencySymbol) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("trip_fare_input")
                    )
                    OutlinedTextField(
                        value = tipText,
                        onValueChange = { tipText = it },
                        label = { Text("Tip ($currencySymbol)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = distanceText,
                        onValueChange = { distanceText = it },
                        label = { Text("Dist (${unit.shortLabel})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it },
                        label = { Text("Mins") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(250) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanPickup = pickup.trim()
                    val cleanDropoff = dropoff.trim()
                    val basePay = basePayText.trim().toDoubleOrNull()
                    val tip = tipText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val dist = distanceText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val mins = durationText.trim().ifBlank { "0" }.toLongOrNull()

                    if (cleanPickup.isEmpty() || cleanDropoff.isEmpty()) {
                        errorText = "Pickup and dropoff labels are required."
                        return@Button
                    }
                    if (basePay == null || basePay < 0.0 || basePay > 50000.0) {
                        errorText = "Enter a valid fare amount."
                        return@Button
                    }
                    if (tip == null || tip < 0.0 || tip > 10000.0) {
                        errorText = "Enter a valid tip amount."
                        return@Button
                    }
                    if (dist == null || dist < 0.0 || dist > 5000.0) {
                        errorText = "Distance must be between 0 and 5,000."
                        return@Button
                    }
                    if (mins == null || mins < 0L || mins > 1440L) {
                        errorText = "Duration must be between 0 and 1,440 mins."
                        return@Button
                    }
                    onConfirm(platform, cleanPickup, cleanDropoff, dist, mins, basePay, tip, notes)
                },
                modifier = Modifier.testTag("confirm_add_trip_button")
            ) {
                Text("Save Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExpenseDialog(
    unit: DistanceUnit,
    currencySymbol: String,
    defaultOdometer: Double,
    onDismiss: () -> Unit,
    onConfirm: (ExpenseCategory, String, Double, Double, Double, Boolean, String) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.FUEL) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var odoText by remember {
        mutableStateOf(if (defaultOdometer > 0) defaultOdometer.toString() else "")
    }
    var fuelUnitsText by remember { mutableStateOf("") }
    var taxDeductible by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Work Expense") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.displayName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Merchant / Description *") },
                    placeholder = { Text("e.g. Shell Supercharge, Oil Change") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expense_title_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount ($currencySymbol) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("expense_amount_input")
                    )
                    OutlinedTextField(
                        value = odoText,
                        onValueChange = { odoText = it },
                        label = { Text("Odo (${unit.shortLabel})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (category == ExpenseCategory.FUEL) {
                    OutlinedTextField(
                        value = fuelUnitsText,
                        onValueChange = { fuelUnitsText = it },
                        label = { Text("Fuel Volume (gal / L / kWh)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Tax Deductible", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Include in deductible expenses summary",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = taxDeductible,
                        onCheckedChange = { taxDeductible = it }
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(250) },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val amount = amountText.trim().toDoubleOrNull()
                    val odo = odoText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val fuel = fuelUnitsText.trim().ifBlank { "0" }.toDoubleOrNull()

                    if (cleanTitle.isEmpty()) {
                        errorText = "Description is required."
                        return@Button
                    }
                    if (amount == null || amount <= 0.0 || amount > 100000.0) {
                        errorText = "Amount must be greater than 0."
                        return@Button
                    }
                    if (odo == null || odo < 0.0 || odo > 2000000.0) {
                        errorText = "Enter a valid odometer reading."
                        return@Button
                    }
                    if (fuel == null || fuel < 0.0 || fuel > 500.0) {
                        errorText = "Fuel volume must be between 0 and 500."
                        return@Button
                    }
                    onConfirm(category, cleanTitle, amount, odo, fuel, taxDeductible, notes)
                },
                modifier = Modifier.testTag("confirm_add_expense_button")
            ) {
                Text("Save Expense")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddVehicleDialog(
    unit: DistanceUnit,
    hasExistingVehicles: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Double, String, FuelType, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var plate by remember { mutableStateOf("") }
    var currentOdoText by remember { mutableStateOf("") }
    var nextServiceOdoText by remember { mutableStateOf("") }
    var nextServiceLabel by remember { mutableStateOf("Oil & Filter Service") }
    var fuelType by remember { mutableStateOf(FuelType.HYBRID) }
    var primaryVehicle by remember { mutableStateOf(!hasExistingVehicles) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Work Vehicle") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Vehicle Make & Model *") },
                    placeholder = { Text("e.g. 2023 Toyota Prius") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vehicle_name_input")
                )

                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it.take(20) },
                    label = { Text("License Plate") },
                    placeholder = { Text("e.g. DRV-8421") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FuelType.entries.forEach { ft ->
                        FilterChip(
                            selected = fuelType == ft,
                            onClick = { fuelType = ft },
                            label = { Text(ft.displayName) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentOdoText,
                        onValueChange = { currentOdoText = it },
                        label = { Text("Current (${unit.shortLabel})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = nextServiceOdoText,
                        onValueChange = { nextServiceOdoText = it },
                        label = { Text("Next Svc (${unit.shortLabel})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = nextServiceLabel,
                    onValueChange = { nextServiceLabel = it.take(80) },
                    label = { Text("Next Service Task") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Set as Primary Vehicle", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = primaryVehicle, onCheckedChange = { primaryVehicle = it })
                }

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val currentOdo = currentOdoText.trim().ifBlank { "0" }.toDoubleOrNull()
                    val nextOdo = nextServiceOdoText.trim().ifBlank {
                        ((currentOdo ?: 0.0) + 5000.0).toString()
                    }.toDoubleOrNull()

                    if (cleanName.isEmpty()) {
                        errorText = "Vehicle name is required."
                        return@Button
                    }
                    if (currentOdo == null || currentOdo < 0.0 || currentOdo > 2000000.0) {
                        errorText = "Enter a valid current odometer."
                        return@Button
                    }
                    if (nextOdo == null || nextOdo < 0.0 || nextOdo > 2000000.0) {
                        errorText = "Enter a valid next service odometer."
                        return@Button
                    }
                    onConfirm(
                        cleanName,
                        plate,
                        currentOdo,
                        nextOdo,
                        nextServiceLabel,
                        fuelType,
                        primaryVehicle
                    )
                },
                modifier = Modifier.testTag("confirm_add_vehicle_button")
            ) {
                Text("Add Vehicle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun UpdateVehicleOdometerDialog(
    vehicle: VehicleRecord,
    unit: DistanceUnit,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, String) -> Unit
) {
    var currentOdoText by remember { mutableStateOf(vehicle.currentOdometer.toString()) }
    var nextServiceOdoText by remember { mutableStateOf(vehicle.nextServiceOdometer.toString()) }
    var serviceLabel by remember { mutableStateOf(vehicle.nextServiceLabel) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update ${vehicle.name}") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = currentOdoText,
                    onValueChange = { currentOdoText = it },
                    label = { Text("Current Odometer (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nextServiceOdoText,
                    onValueChange = { nextServiceOdoText = it },
                    label = { Text("Next Service Target (${unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serviceLabel,
                    onValueChange = { serviceLabel = it.take(80) },
                    label = { Text("Next Service Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cur = currentOdoText.trim().toDoubleOrNull()
                    val next = nextServiceOdoText.trim().toDoubleOrNull()
                    if (cur == null || cur < 0.0 || cur > 2000000.0 || next == null || next < 0.0 || next > 2000000.0) {
                        errorText = "Enter valid odometer values."
                        return@Button
                    }
                    onConfirm(cur, next, serviceLabel)
                },
                modifier = Modifier.testTag("confirm_update_odometer_button")
            ) {
                Text("Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditProfileDialog(
    profile: DriverProfile,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, Double, DistanceUnit, String) -> Unit
) {
    var name by remember { mutableStateOf(profile.driverName) }
    var goalText by remember { mutableStateOf(profile.weeklyGoalAmount.toString()) }
    var rateText by remember { mutableStateOf(profile.mileageRate.toString()) }
    var unit by remember { mutableStateOf(profile.unitEnum) }
    var currency by remember { mutableStateOf(profile.currencySymbol) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Driver Goals & Preferences") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Driver Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it },
                    label = { Text("Weekly Earnings Goal") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Tax Rate / ${unit.shortLabel}") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = currency,
                        onValueChange = { currency = it.take(5) },
                        label = { Text("Currency") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    DistanceUnit.entries.forEach { item ->
                        FilterChip(
                            selected = unit == item,
                            onClick = { unit = item },
                            label = { Text(item.label) }
                        )
                    }
                }
                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val goal = goalText.trim().toDoubleOrNull()
                    val rate = rateText.trim().toDoubleOrNull()
                    if (cleanName.isEmpty()) {
                        errorText = "Display name is required."
                        return@Button
                    }
                    if (goal == null || goal < 0.0 || goal > 100000.0) {
                        errorText = "Weekly goal must be between 0 and 100,000."
                        return@Button
                    }
                    if (rate == null || rate < 0.0 || rate > 10.0) {
                        errorText = "Mileage rate must be between 0 and 10."
                        return@Button
                    }
                    onConfirm(cleanName, goal, rate, unit, currency.trim().ifBlank { "$" })
                },
                modifier = Modifier.testTag("confirm_save_profile_button")
            ) {
                Text("Save Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
