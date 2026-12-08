package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddRoad
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.WorkShift
import com.example.ui.theme.AmberPulse
import com.example.ui.theme.CockpitNavy
import com.example.ui.theme.CockpitVoid
import com.example.ui.theme.EmeraldSignal
import com.example.ui.theme.LocalDriveWorkColors
import com.example.ui.theme.TelemetryNumberLarge
import com.example.ui.theme.TelemetryNumberMedium
import com.example.ui.theme.TelemetryNumberSmall
import com.example.viewmodel.DriveWorkDashboardState

@Composable
fun DashboardTab(
    state: DriveWorkDashboardState,
    nowEpochMs: Long,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    onSignInClick: () -> Unit,
    onStartShiftClick: () -> Unit,
    onCompleteShiftClick: (WorkShift) -> Unit,
    onLogTripClick: () -> Unit,
    onLogExpenseClick: () -> Unit,
    onGoToFleetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalDriveWorkColors.current
    val currency = state.profile.currencySymbol
    val unit = state.profile.unitEnum

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Atmospheric Hero Header + Live Shift Console
        item {
            HeroShiftConsoleCard(
                driverName = state.profile.driverName,
                activeShift = state.activeShift,
                nowEpochMs = nowEpochMs,
                currency = currency,
                unitLabel = unit.shortLabel,
                isSignedIn = isSignedIn,
                isSigningIn = isSigningIn,
                onSignInClick = onSignInClick,
                onStartShiftClick = onStartShiftClick,
                onCompleteShiftClick = onCompleteShiftClick,
                onLogTripClick = onLogTripClick
            )
        }

        // 2. Weekly Earnings Goal Progress Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "7-Day Earnings Goal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Net ${formatMoney(state.weekNetProfit, currency)} after ${formatMoney(state.weekExpenses, currency)} expenses",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${(state.weeklyGoalProgress * 100).toInt()}%",
                            style = TelemetryNumberMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    LinearProgressIndicator(
                        progress = { state.weeklyGoalProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (state.weeklyGoalProgress >= 1f) ext.profit else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatMoney(state.weekGrossEarnings, currency),
                            style = TelemetryNumberSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Target ${formatMoney(state.profile.weeklyGoalAmount, currency)}",
                            style = TelemetryNumberSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 3. 2x2 Telemetry KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryKpiCard(
                        label = "Today Net",
                        value = formatMoney(state.todayNetProfit, currency),
                        sublabel = "Gross ${formatMoney(state.todayGrossEarnings, currency)}",
                        accentColor = if (state.todayNetProfit >= 0) ext.profit else ext.expense,
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = "Avg Hourly",
                        value = "${formatMoney(state.hourlyRate, currency)}/hr",
                        sublabel = String.format("%.1f hrs this week", state.weekHoursWorked),
                        accentColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Rounded.Schedule,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TelemetryKpiCard(
                        label = "7-Day Distance",
                        value = formatDistance(state.weekDistance, unit),
                        sublabel = "Today ${formatDistance(state.todayDistance, unit)}",
                        accentColor = ext.telemetry,
                        icon = Icons.Rounded.Route,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryKpiCard(
                        label = "Tax Deduction",
                        value = formatMoney(state.estimatedTaxDeduction, currency),
                        sublabel = "@ ${formatMoney(state.profile.mileageRate, currency)}/${unit.shortLabel}",
                        accentColor = ext.profit,
                        icon = Icons.Rounded.AccountBalanceWallet,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Quick Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onLogTripClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_log_trip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddRoad,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Log Trip")
                }

                OutlinedButton(
                    onClick = onLogExpenseClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("dashboard_log_expense_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Log Expense")
                }
            }
        }

        // 5. 7-Day Cashflow Canvas Chart
        item {
            SevenDayEarningsChart(
                series = state.dailySeries,
                currencySymbol = currency
            )
        }

        // 6. Primary Vehicle Service Snapshot
        item {
            val vehicle = state.primaryVehicle
            Surface(
                onClick = onGoToFleetClick,
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_vehicle_card")
            ) {
                if (vehicle == null) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(ext.telemetryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = ext.telemetry
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add Your Work Vehicle",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Track odometer readings and oil/tire maintenance alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val remaining = vehicle.distanceToService
                    val isOverdue = remaining <= 0.0
                    val isSoon = remaining in 0.1..500.0
                    val statusColor = when {
                        isOverdue -> ext.expense
                        isSoon -> MaterialTheme.colorScheme.primary
                        else -> ext.profit
                    }
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(statusColor.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = statusColor
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vehicle.name,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${vehicle.nextServiceLabel.ifBlank { "Scheduled Service" }} • Odo ${formatOdometer(vehicle.currentOdometer, unit)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isOverdue) {
                                "DUE NOW"
                            } else {
                                "${String.format("%.0f", remaining)} ${unit.shortLabel}"
                            },
                            style = TelemetryNumberSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun HeroShiftConsoleCard(
    driverName: String,
    activeShift: WorkShift?,
    nowEpochMs: Long,
    currency: String,
    unitLabel: String,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    onSignInClick: () -> Unit,
    onStartShiftClick: () -> Unit,
    onCompleteShiftClick: (WorkShift) -> Unit,
    onLogTripClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = CockpitNavy,
        border = BorderStroke(
            width = 1.dp,
            color = if (activeShift != null) EmeraldSignal.copy(alpha = 0.65f) else AmberPulse.copy(alpha = 0.4f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_cockpit_hero_1796714243333),
                contentDescription = stringResource(id = R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.extraLarge)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                CockpitNavy.copy(alpha = 0.72f),
                                CockpitVoid.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "WELCOME BACK",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberPulse
                        )
                        Text(
                            text = driverName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFFF8FAFC)
                        )
                    }
                    if (isSignedIn) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF0A3327).copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, EmeraldSignal.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDone,
                                    contentDescription = null,
                                    tint = EmeraldSignal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "SYNCED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldSignal
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = onSignInClick,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF332208).copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, AmberPulse.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("dashboard_sign_in_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        color = AmberPulse,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = null,
                                        tint = AmberPulse,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (isSigningIn) "SIGNING IN..." else "LOCAL • SIGN IN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberPulse
                                )
                            }
                        }
                    }
                }

                AnimatedContent(targetState = activeShift, label = "shift_console") { shift ->
                    if (shift != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(EmeraldSignal, CircleShape)
                                        )
                                        Text(
                                            text = "SHIFT LIVE • ${shift.platformEnum.displayName.uppercase()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldSignal
                                        )
                                    }
                                    Text(
                                        text = formatDurationHms(shift.durationMillis(nowEpochMs)),
                                        style = TelemetryNumberLarge,
                                        color = Color(0xFFF8FAFC)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatMoney(shift.totalPay, currency),
                                        style = TelemetryNumberMedium,
                                        color = AmberPulse
                                    )
                                    Text(
                                        text = "${shift.tripCount} trips • ${String.format("%.1f", shift.distance)} $unitLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onLogTripClick,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AmberPulse,
                                        contentColor = Color(0xFF1C1102)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("active_shift_log_trip_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddRoad,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Log Trip", fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { onCompleteShiftClick(shift) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFF43F5E),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("end_shift_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(id = R.string.end_shift), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Ready to roll? Start a shift to track live duration, odometer mileage, and linked trip earnings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                            Button(
                                onClick = onStartShiftClick,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberPulse,
                                    contentColor = Color(0xFF1C1102)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_shift_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.start_shift),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
