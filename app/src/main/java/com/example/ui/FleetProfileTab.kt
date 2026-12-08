package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.VehicleRecord
import com.example.ui.theme.LocalDriveWorkColors
import com.example.ui.theme.TelemetryNumberSmall
import com.example.viewmodel.DriveWorkDashboardState

@Composable
fun FleetProfileTab(
    state: DriveWorkDashboardState,
    userEmail: String?,
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    signInErrorMessage: String? = null,
    onEditProfileClick: () -> Unit,
    onAddVehicleClick: () -> Unit,
    onUpdateOdometerClick: (VehicleRecord) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalDriveWorkColors.current
    val unit = state.profile.unitEnum
    val currency = state.profile.currencySymbol

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Section Header: Vehicles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Work Garage",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = onAddVehicleClick,
                    modifier = Modifier.testTag("fleet_add_vehicle_button")
                ) {
                    Text("+ Add Vehicle")
                }
            }
        }

        if (state.vehicles.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.DirectionsCar,
                    title = "No Vehicles Added",
                    subtitle = "Add your primary driving vehicle to monitor odometer mileage and service intervals."
                )
            }
        } else {
            items(state.vehicles, key = { it.id }) { vehicle ->
                VehicleCard(
                    vehicle = vehicle,
                    unit = unit,
                    onUpdateOdometerClick = { onUpdateOdometerClick(vehicle) },
                    onDelete = { onDeleteVehicle(vehicle.id) }
                )
            }
        }

        // Driver Goals & Tax Preferences Card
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
                        Text(
                            text = "Driver Goals & Tax Rate",
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(
                            onClick = onEditProfileClick,
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(id = R.string.cd_edit_settings),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    SettingInfoRow("Display Name", state.profile.driverName)
                    SettingInfoRow("Weekly Earnings Goal", formatMoney(state.profile.weeklyGoalAmount, currency))
                    SettingInfoRow(
                        "Tax Mileage Rate",
                        "${formatMoney(state.profile.mileageRate, currency)} / ${unit.shortLabel}"
                    )
                    SettingInfoRow("Units & Currency", "${unit.label} (${state.profile.currencySymbol})")
                }
            }
        }

        // Account & Cloud Sync Card
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (isSignedIn) ext.profitContainer else MaterialTheme.colorScheme.primaryContainer,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.Person,
                                contentDescription = null,
                                tint = if (isSignedIn) ext.profit else MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSignedIn) state.profile.driverName else "Local Device Storage",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isSignedIn) {
                                    userEmail ?: "Google Cloud Sync Active"
                                } else {
                                    stringResource(id = R.string.local_storage_subtitle)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!isSignedIn && !signInErrorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = signInErrorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    if (isSignedIn) {
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ext.expense
                            ),
                            border = BorderStroke(1.dp, ext.expense.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(id = R.string.sign_out), fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = onSignInClick,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Signing in...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(id = R.string.sign_in_with_google),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(76.dp)) }
    }
}

@Composable
private fun VehicleCard(
    vehicle: VehicleRecord,
    unit: DistanceUnit,
    onUpdateOdometerClick: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalDriveWorkColors.current
    val remaining = vehicle.distanceToService
    val isOverdue = remaining <= 0.0
    val isSoon = remaining in 0.1..500.0
    val statusColor = when {
        isOverdue -> ext.expense
        isSoon -> MaterialTheme.colorScheme.primary
        else -> ext.profit
    }
    val progress = if (vehicle.nextServiceOdometer > 0.0) {
        (vehicle.currentOdometer / vehicle.nextServiceOdometer).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("vehicle_card_${vehicle.id}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = vehicle.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (vehicle.primaryVehicle) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "PRIMARY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(vehicle.fuelTypeEnum.displayName)
                            if (vehicle.plateNumber.isNotBlank()) append(" • ${vehicle.plateNumber}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Odo: ${formatOdometer(vehicle.currentOdometer, unit)}",
                    style = TelemetryNumberSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (isOverdue) {
                        "Service overdue by ${String.format("%.0f", kotlin.math.abs(remaining))} ${unit.shortLabel}"
                    } else {
                        "${String.format("%.0f", remaining)} ${unit.shortLabel} to ${vehicle.nextServiceLabel.ifBlank { "service" }}"
                    },
                    style = TelemetryNumberSmall,
                    color = statusColor
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            OutlinedButton(
                onClick = onUpdateOdometerClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Update Odometer / Service Target")
            }
        }
    }
}

@Composable
private fun SettingInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TelemetryNumberSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
