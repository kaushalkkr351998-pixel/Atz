package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.ShiftStatus
import com.example.data.TripRecord
import com.example.data.WorkPlatform
import com.example.data.WorkShift
import com.example.ui.theme.LocalDriveWorkColors
import com.example.ui.theme.TelemetryNumberMedium
import com.example.ui.theme.TelemetryNumberSmall
import com.example.viewmodel.DriveWorkDashboardState

@Composable
fun LogsTab(
    state: DriveWorkDashboardState,
    nowEpochMs: Long,
    onCompleteShiftClick: (WorkShift) -> Unit,
    onDeleteTrip: (String) -> Unit,
    onDeleteShift: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0 = Trips, 1 = Shifts
    var platformFilter by remember { mutableStateOf<WorkPlatform?>(null) }

    val currency = state.profile.currencySymbol
    val unit = state.profile.unitEnum

    val filteredTrips = remember(state.trips, platformFilter) {
        if (platformFilter == null) state.trips
        else state.trips.filter { it.platformEnum == platformFilter }
    }
    val filteredShifts = remember(state.shifts, platformFilter) {
        if (platformFilter == null) state.shifts
        else state.shifts.filter { it.platformEnum == platformFilter }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("logs_section_toggle")
            ) {
                SegmentedButton(
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("Trips (${state.trips.size})")
                }
                SegmentedButton(
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("Shifts (${state.shifts.size})")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = platformFilter == null,
                    onClick = { platformFilter = null },
                    label = { Text("All") }
                )
                WorkPlatform.entries.forEach { platform ->
                    FilterChip(
                        selected = platformFilter == platform,
                        onClick = { platformFilter = if (platformFilter == platform) null else platform },
                        label = { Text(platform.displayName) }
                    )
                }
            }
        }

        if (selectedSection == 0) {
            if (filteredTrips.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Route,
                        title = "No Trips Logged Yet",
                        subtitle = "Tap the Log Trip button to record fares, tips, and route mileage."
                    )
                }
            } else {
                items(filteredTrips, key = { it.id }) { trip ->
                    TripRecordCard(
                        trip = trip,
                        currency = currency,
                        unit = unit,
                        onDelete = { onDeleteTrip(trip.id) }
                    )
                }
            }
        } else {
            if (filteredShifts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Schedule,
                        title = "No Work Shifts Yet",
                        subtitle = "Start a shift from the Cockpit to track hours, mileage, and total earnings."
                    )
                }
            } else {
                items(filteredShifts, key = { it.id }) { shift ->
                    ShiftRecordCard(
                        shift = shift,
                        nowEpochMs = nowEpochMs,
                        currency = currency,
                        unit = unit,
                        onCompleteClick = { onCompleteShiftClick(shift) },
                        onDelete = { onDeleteShift(shift.id) }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(76.dp)) }
    }
}

@Composable
private fun TripRecordCard(
    trip: TripRecord,
    currency: String,
    unit: DistanceUnit,
    onDelete: () -> Unit
) {
    val ext = LocalDriveWorkColors.current
    val perUnit = if (trip.distance > 0.05) trip.totalEarnings / trip.distance else null

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trip_card_${trip.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformPill(platform = trip.platformEnum)
                    Text(
                        text = formatDateTimeShort(trip.tripDateEpochMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatMoney(trip.totalEarnings, currency),
                        style = TelemetryNumberMedium,
                        color = ext.profit
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(id = R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = trip.pickupLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = trip.dropoffLabel,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Fare ${formatMoney(trip.basePay, currency)} + Tip ${formatMoney(trip.tipAmount, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = buildString {
                        append(formatDistance(trip.distance, unit))
                        if (trip.durationMinutes > 0) append(" • ${trip.durationMinutes}m")
                        if (perUnit != null) append(" • ${formatMoney(perUnit, currency)}/${unit.shortLabel}")
                    },
                    style = TelemetryNumberSmall,
                    color = ext.telemetry
                )
            }

            if (trip.notes.isNotBlank()) {
                Text(
                    text = trip.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ShiftRecordCard(
    shift: WorkShift,
    nowEpochMs: Long,
    currency: String,
    unit: DistanceUnit,
    onCompleteClick: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalDriveWorkColors.current
    val isActive = shift.statusEnum == ShiftStatus.ACTIVE
    val durationMs = shift.durationMillis(nowEpochMs)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) ext.profit.copy(alpha = 0.7f) else ext.cardBorder.copy(alpha = 0.65f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shift_card_${shift.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformPill(platform = shift.platformEnum)
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isActive) ext.profitContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.RadioButtonChecked else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (isActive) ext.profit else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (isActive) "ACTIVE" else "LOCKED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) ext.profit else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatMoney(shift.totalPay, currency),
                        style = TelemetryNumberMedium,
                        color = ext.profit
                    )
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(id = R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                text = buildString {
                    append(formatDateTimeShort(shift.startTimeEpochMs))
                    if (shift.vehicleName.isNotBlank()) append(" • ${shift.vehicleName}")
                },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatShortDuration(durationMs)} • ${shift.tripCount} trips • ${formatDistance(shift.distance, unit)}",
                    style = TelemetryNumberSmall,
                    color = ext.telemetry
                )
                if (isActive) {
                    Surface(
                        onClick = onCompleteClick,
                        shape = RoundedCornerShape(8.dp),
                        color = ext.expenseContainer
                    ) {
                        Text(
                            text = "End Shift",
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.expense,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (shift.notes.isNotBlank()) {
                Text(
                    text = shift.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
