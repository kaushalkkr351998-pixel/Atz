package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.DriveWorkRepository
import com.example.data.LocalDriveWorkStore
import com.example.data.UiState
import com.example.data.VehicleRecord
import com.example.data.WorkShift
import com.example.ui.AddExpenseDialog
import com.example.ui.AddTripDialog
import com.example.ui.AddVehicleDialog
import com.example.ui.CompleteShiftDialog
import com.example.ui.DashboardTab
import com.example.ui.EditProfileDialog
import com.example.ui.ExpensesTab
import com.example.ui.FleetProfileTab
import com.example.ui.LogsTab
import com.example.ui.StartShiftDialog
import com.example.ui.UpdateVehicleOdometerDialog
import com.example.ui.theme.DriveWorkTheme
import com.example.viewmodel.DriveWorkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DriveWorkTheme {
                AppRoot()
            }
        }
    }
}

private enum class DriveWorkTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Filled.Speed, Icons.Outlined.Speed, "nav_dashboard"),
    LOGS(R.string.nav_logs, Icons.Filled.Route, Icons.Outlined.Route, "nav_logs"),
    EXPENSES(R.string.nav_expenses, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong, "nav_expenses"),
    FLEET(R.string.nav_garage, Icons.Filled.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_fleet")
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Silently reconnect previously authorized Google account in the background without blocking launch
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    val isSignedIn = user != null
    val activeUserId = user?.uid ?: LocalDriveWorkStore.GUEST_USER_ID

    key(activeUserId) {
        DriveWorkWorkspace(
            currentUserId = activeUserId,
            userDisplayName = user?.displayName ?: "Driver",
            userEmail = user?.email,
            isSignedIn = isSignedIn,
            onAuthStateUpdated = { currentUser = Firebase.auth.currentUser }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriveWorkWorkspace(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    isSignedIn: Boolean,
    onAuthStateUpdated: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: DriveWorkViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource = if (isSignedIn) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    DriveWorkRepository(FirebaseFirestore.getInstance(databaseId))
                } else {
                    LocalDriveWorkStore(app)
                }
                DriveWorkViewModel(
                    repository = dataSource,
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val nowEpochMs by viewModel.nowEpochMs.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by remember { mutableStateOf(DriveWorkTab.DASHBOARD) }
    var isSigningIn by remember { mutableStateOf(false) }
    var showStartShiftDialog by remember { mutableStateOf(false) }
    var shiftToComplete by remember { mutableStateOf<WorkShift?>(null) }
    var showAddTripDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    var vehicleToUpdate by remember { mutableStateOf<VehicleRecord?>(null) }
    var showEditProfileDialog by remember { mutableStateOf(false) }

    val triggerGoogleSignIn: () -> Unit = {
        if (!isSigningIn) {
            isSigningIn = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    onAuthStateUpdated()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                scope = scope,
                onAuthCancelled = {
                    isSigningIn = false
                }
            )
        }
    }

    // Return to Dashboard when pressing Back on secondary tabs
    BackHandler(enabled = currentTab != DriveWorkTab.DASHBOARD) {
        currentTab = DriveWorkTab.DASHBOARD
    }

    val fabLabel = when (currentTab) {
        DriveWorkTab.DASHBOARD, DriveWorkTab.LOGS -> stringResource(id = R.string.log_trip)
        DriveWorkTab.EXPENSES -> stringResource(id = R.string.log_expense)
        DriveWorkTab.FLEET -> stringResource(id = R.string.add_vehicle)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    DriveWorkTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(id = tab.labelRes)
                                )
                            },
                            label = { Text(stringResource(id = tab.labelRes)) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_app_logo_icon),
                                    contentDescription = stringResource(id = R.string.cd_app_emblem),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = when (currentTab) {
                                        DriveWorkTab.DASHBOARD -> stringResource(id = R.string.app_name)
                                        DriveWorkTab.LOGS -> "Trips & Shifts"
                                        DriveWorkTab.EXPENSES -> "Expenses & Tax"
                                        DriveWorkTab.FLEET -> "Fleet & Settings"
                                    },
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                        },
                        actions = {
                            if (!isSignedIn) {
                                FilledTonalButton(
                                    onClick = triggerGoogleSignIn,
                                    enabled = !isSigningIn,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .heightIn(min = 40.dp)
                                        .testTag("topbar_google_sign_in_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(id = R.string.sign_in),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            DriveWorkTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(id = tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(id = tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (uiState is UiState.Success) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                when (currentTab) {
                                    DriveWorkTab.DASHBOARD, DriveWorkTab.LOGS -> showAddTripDialog = true
                                    DriveWorkTab.EXPENSES -> showAddExpenseDialog = true
                                    DriveWorkTab.FLEET -> showAddVehicleDialog = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text(fabLabel) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("primary_fab")
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)

                    when (val state = uiState) {
                        is UiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Syncing DriveWork cockpit...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                            }
                        }

                        is UiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Sync Issue",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp)
                                )
                            }
                        }

                        is UiState.Success -> {
                            val data = state.data
                            when (currentTab) {
                                DriveWorkTab.DASHBOARD -> DashboardTab(
                                    state = data,
                                    nowEpochMs = nowEpochMs,
                                    isSignedIn = isSignedIn,
                                    isSigningIn = isSigningIn,
                                    onSignInClick = triggerGoogleSignIn,
                                    onStartShiftClick = { showStartShiftDialog = true },
                                    onCompleteShiftClick = { shiftToComplete = it },
                                    onLogTripClick = { showAddTripDialog = true },
                                    onLogExpenseClick = { showAddExpenseDialog = true },
                                    onGoToFleetClick = { currentTab = DriveWorkTab.FLEET },
                                    modifier = contentModifier
                                )

                                DriveWorkTab.LOGS -> LogsTab(
                                    state = data,
                                    nowEpochMs = nowEpochMs,
                                    onCompleteShiftClick = { shiftToComplete = it },
                                    onDeleteTrip = { viewModel.deleteTrip(it) },
                                    onDeleteShift = { viewModel.deleteShift(it) },
                                    modifier = contentModifier
                                )

                                DriveWorkTab.EXPENSES -> ExpensesTab(
                                    state = data,
                                    onDeleteExpense = { viewModel.deleteExpense(it) },
                                    modifier = contentModifier
                                )

                                DriveWorkTab.FLEET -> FleetProfileTab(
                                    state = data,
                                    userEmail = userEmail,
                                    isSignedIn = isSignedIn,
                                    isSigningIn = isSigningIn,
                                    onEditProfileClick = { showEditProfileDialog = true },
                                    onAddVehicleClick = { showAddVehicleDialog = true },
                                    onUpdateOdometerClick = { vehicleToUpdate = it },
                                    onDeleteVehicle = { viewModel.deleteVehicle(it) },
                                    onSignInClick = triggerGoogleSignIn,
                                    onSignOutClick = {
                                        signOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onSignOutComplete = onAuthStateUpdated
                                        )
                                    },
                                    modifier = contentModifier
                                )
                            }

                            // Modal Dialogs
                            if (showStartShiftDialog) {
                                StartShiftDialog(
                                    vehicles = data.vehicles,
                                    unit = data.profile.unitEnum,
                                    onDismiss = { showStartShiftDialog = false },
                                    onConfirm = { platform, vehName, startOdo, notes ->
                                        showStartShiftDialog = false
                                        viewModel.startShift(platform, vehName, startOdo, notes)
                                    }
                                )
                            }

                            shiftToComplete?.let { shift ->
                                CompleteShiftDialog(
                                    shift = shift,
                                    unit = data.profile.unitEnum,
                                    currencySymbol = data.profile.currencySymbol,
                                    onDismiss = { shiftToComplete = null },
                                    onConfirm = { endOdo, dist, gross, tips, notes ->
                                        shiftToComplete = null
                                        viewModel.completeShift(shift, endOdo, dist, gross, tips, notes)
                                    }
                                )
                            }

                            if (showAddTripDialog) {
                                AddTripDialog(
                                    activeShift = data.activeShift,
                                    unit = data.profile.unitEnum,
                                    currencySymbol = data.profile.currencySymbol,
                                    onDismiss = { showAddTripDialog = false },
                                    onConfirm = { platform, pickup, dropoff, dist, mins, pay, tip, notes ->
                                        showAddTripDialog = false
                                        viewModel.addTrip(
                                            activeShift = data.activeShift,
                                            platform = platform,
                                            pickupLabel = pickup,
                                            dropoffLabel = dropoff,
                                            distance = dist,
                                            durationMinutes = mins,
                                            basePay = pay,
                                            tipAmount = tip,
                                            notes = notes
                                        )
                                    }
                                )
                            }

                            if (showAddExpenseDialog) {
                                AddExpenseDialog(
                                    unit = data.profile.unitEnum,
                                    currencySymbol = data.profile.currencySymbol,
                                    defaultOdometer = data.primaryVehicle?.currentOdometer ?: 0.0,
                                    onDismiss = { showAddExpenseDialog = false },
                                    onConfirm = { cat, title, amount, odo, fuel, deductible, notes ->
                                        showAddExpenseDialog = false
                                        viewModel.addExpense(cat, title, amount, odo, fuel, deductible, notes)
                                    }
                                )
                            }

                            if (showAddVehicleDialog) {
                                AddVehicleDialog(
                                    unit = data.profile.unitEnum,
                                    hasExistingVehicles = data.vehicles.isNotEmpty(),
                                    onDismiss = { showAddVehicleDialog = false },
                                    onConfirm = { name, plate, curOdo, nextOdo, svcLabel, fuelType, primary ->
                                        showAddVehicleDialog = false
                                        viewModel.addVehicle(
                                            name, plate, curOdo, nextOdo, svcLabel, fuelType, primary
                                        )
                                    }
                                )
                            }

                            vehicleToUpdate?.let { veh ->
                                UpdateVehicleOdometerDialog(
                                    vehicle = veh,
                                    unit = data.profile.unitEnum,
                                    onDismiss = { vehicleToUpdate = null },
                                    onConfirm = { curOdo, nextOdo, svcLabel ->
                                        vehicleToUpdate = null
                                        viewModel.updateVehicleOdometer(veh.id, curOdo, nextOdo, svcLabel)
                                    }
                                )
                            }

                            if (showEditProfileDialog) {
                                EditProfileDialog(
                                    profile = data.profile,
                                    onDismiss = { showEditProfileDialog = false },
                                    onConfirm = { name, goal, rate, unit, currency ->
                                        showEditProfileDialog = false
                                        viewModel.updateProfile(name, goal, rate, unit, currency)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
