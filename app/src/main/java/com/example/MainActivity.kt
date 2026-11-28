package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppDatabase
import com.example.data.CloudSyncService
import com.example.data.HisabCalcRepository
import com.example.data.NetworkMonitor
import com.example.data.UserPreferencesRepository
import com.example.ui.auth.GoogleAuthHelper
import com.example.ui.components.AccountSettingsDialog
import com.example.ui.components.SyncStatusChip
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.CashCounterScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.theme.HisabCalcTheme
import com.example.ui.viewmodel.HisabCalcViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_CALCULATOR = "calculator"
const val ROUTE_CASH = "cash_counter"
const val ROUTE_LEDGER = "ledger"
const val ROUTE_SCHEDULE = "schedule"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val APP_DESTINATIONS = listOf(
    NavDestination(
        route = ROUTE_CALCULATOR,
        labelRes = R.string.nav_calculator,
        selectedIcon = Icons.Rounded.Calculate,
        unselectedIcon = Icons.Outlined.Calculate,
        testTag = "nav_calculator"
    ),
    NavDestination(
        route = ROUTE_CASH,
        labelRes = R.string.nav_cash_counter,
        selectedIcon = Icons.Rounded.Payments,
        unselectedIcon = Icons.Outlined.Payments,
        testTag = "nav_cash_counter"
    ),
    NavDestination(
        route = ROUTE_LEDGER,
        labelRes = R.string.nav_ledger,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_ledger"
    ),
    NavDestination(
        route = ROUTE_SCHEDULE,
        labelRes = R.string.nav_schedule,
        selectedIcon = Icons.Rounded.DateRange,
        unselectedIcon = Icons.Outlined.DateRange,
        testTag = "nav_schedule"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HisabCalcTheme {
                MainFeatureShell()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFeatureShell() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firebaseReady = remember(context) { GoogleAuthHelper.isFirebaseReady(context) }

    var currentUser by remember {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }
    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose { }
        } else {
            val auth = Firebase.auth
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                currentUser = firebaseAuth.currentUser
            }
            auth.addAuthStateListener(listener)
            onDispose {
                auth.removeAuthStateListener(listener)
            }
        }
    }

    val viewModel: HisabCalcViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dao = AppDatabase.getInstance(app).hisabCalcDao()
                val cloudSync = if (GoogleAuthHelper.isFirebaseReady(app)) {
                    CloudSyncService(app, dao)
                } else {
                    null
                }
                val repo = HisabCalcRepository(dao, cloudSync)
                val prefs = UserPreferencesRepository(app)
                val onlineFlow = NetworkMonitor.observeOnlineStatus(app)
                HisabCalcViewModel(
                    repository = repo,
                    preferencesRepository = prefs,
                    onlineStatusFlow = onlineFlow
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_CALCULATOR
    val snackbarHostState = remember { SnackbarHostState() }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val calcSoundEnabled by viewModel.calcSoundEnabled.collectAsStateWithLifecycle()
    val calcState by viewModel.calculatorState.collectAsStateWithLifecycle()
    val calcHistoryState by viewModel.calcHistoryState.collectAsStateWithLifecycle()
    val cashCounts by viewModel.cashCounts.collectAsStateWithLifecycle()
    val cashTargetRaw by viewModel.cashTargetRaw.collectAsStateWithLifecycle()
    val partiesState by viewModel.partiesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val ledgerSummary by viewModel.ledgerSummary.collectAsStateWithLifecycle()

    var showAccountDialog by remember { mutableStateOf(false) }
    var prefilledLedgerAmount by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.generateBackupJson()
                res.onSuccess { json ->
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        snackbarHostState.showSnackbar("Backup exported successfully")
                    } catch (e: Exception) {
                        snackbarHostState.showSnackbar("Export failed: ${e.localizedMessage}")
                    }
                }.onFailure {
                    snackbarHostState.showSnackbar("Failed to generate backup")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = context.contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    }
                    if (text != null) {
                        viewModel.importBackupJson(text)
                    }
                } catch (e: Exception) {
                    snackbarHostState.showSnackbar("Import failed: ${e.localizedMessage}")
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Automatically sync in background only when user has opted into Google Sign-In
    LaunchedEffect(currentUser?.uid) {
        if (currentUser != null) {
            viewModel.triggerCloudSync(showToast = false)
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SyncStatusChip(
                                isOnline = isOnline,
                                pendingSyncCount = ledgerSummary.pendingSyncCount,
                                isCloudSignedIn = currentUser != null,
                                isSyncing = isSyncing,
                                onClick = { showAccountDialog = true }
                            )
                            IconButton(
                                onClick = { showAccountDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("account_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Backup, cloud sync and currency settings",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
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
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_CALCULATOR,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_CALCULATOR) {
                            CalculatorScreen(
                                state = calcState,
                                historyState = calcHistoryState,
                                currencySymbol = currencySymbol,
                                soundEnabled = calcSoundEnabled,
                                onToggleSound = viewModel::toggleCalcSound,
                                onInput = viewModel::onCalcInput,
                                onReciprocal = viewModel::onReciprocalInput,
                                onToggleSign = viewModel::onToggleSign,
                                onBackspace = viewModel::onBackspace,
                                onClear = viewModel::onClear,
                                onEvaluate = viewModel::onEvaluateAndSave,
                                onToggleAngleMode = viewModel::onToggleAngleMode,
                                onToggleScientific = viewModel::onToggleScientific,
                                onMemoryClear = viewModel::onMemoryClear,
                                onMemoryRecall = viewModel::onMemoryRecall,
                                onMemoryAdd = viewModel::onMemoryAdd,
                                onMemorySubtract = viewModel::onMemorySubtract,
                                onUseHistoryItem = viewModel::onUseHistoryItem,
                                onDeleteHistoryEntry = viewModel::onDeleteHistoryEntry,
                                onClearHistory = viewModel::onClearHistory,
                                onSendResultToLedger = { amountStr ->
                                    prefilledLedgerAmount = amountStr
                                    navigateToTab(ROUTE_LEDGER)
                                }
                            )
                        }

                        composable(ROUTE_CASH) {
                            CashCounterScreen(
                                currencySymbol = currencySymbol,
                                counts = cashCounts,
                                targetRaw = cashTargetRaw,
                                onCountChange = viewModel::onCashCountChanged,
                                onIncrement = viewModel::onIncrementCashDenom,
                                onTargetChange = viewModel::onCashTargetChanged,
                                onReset = viewModel::onResetCashCounter,
                                onSendToLedger = { amountStr ->
                                    prefilledLedgerAmount = amountStr
                                    navigateToTab(ROUTE_LEDGER)
                                },
                                onSendToCalculator = { amountStr ->
                                    viewModel.loadValueIntoCalculator(amountStr)
                                    navigateToTab(ROUTE_CALCULATOR)
                                },
                                onShowMessage = viewModel::emitMessage
                            )
                        }

                        composable(ROUTE_LEDGER) {
                            LedgerScreen(
                                summary = ledgerSummary,
                                partiesState = partiesState,
                                transactionsState = transactionsState,
                                isOnline = isOnline,
                                isCloudSignedIn = currentUser != null,
                                isSyncing = isSyncing,
                                onOpenSyncSettings = { showAccountDialog = true },
                                currencySymbol = currencySymbol,
                                prefilledAmountFromCalc = prefilledLedgerAmount,
                                onConsumePrefilledAmount = { prefilledLedgerAmount = null },
                                onAddParty = viewModel::addParty,
                                onDeleteParty = viewModel::deleteParty,
                                onAddTransaction = viewModel::addTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onShowMessage = viewModel::emitMessage
                            )
                        }

                        composable(ROUTE_SCHEDULE) {
                            val partyList = (partiesState as? UiState.Success)?.data?.items.orEmpty()
                            ScheduleScreen(
                                schedulesState = schedulesState,
                                parties = partyList,
                                currencySymbol = currencySymbol,
                                onAddSchedule = viewModel::addPaymentSchedule,
                                onMarkSchedulePaid = viewModel::markSchedulePaid,
                                onDeleteSchedule = viewModel::deleteSchedule
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        AccountSettingsDialog(
            userEmail = currentUser?.email,
            userName = currentUser?.displayName,
            isCloudSignedIn = currentUser != null,
            isOnline = isOnline,
            isSyncing = isSyncing,
            currentCurrency = currencySymbol,
            onSelectCurrency = viewModel::setCurrencySymbol,
            onCloudSignInSuccess = {
                currentUser = if (firebaseReady) Firebase.auth.currentUser else null
                viewModel.triggerCloudSync(showToast = true)
            },
            onSyncNow = { viewModel.triggerCloudSync(showToast = true) },
            onSignOut = {
                GoogleAuthHelper.signOut(context, credentialManager, scope) {
                    currentUser = null
                }
            },
            onExportBackup = {
                showAccountDialog = false
                exportBackupLauncher.launch("hisabcalc_backup.json")
            },
            onImportBackup = {
                showAccountDialog = false
                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
            },
            onDismiss = { showAccountDialog = false }
        )
    }
}
