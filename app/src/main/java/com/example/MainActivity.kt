package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.ui.components.FloatingMiniCalcOverlay
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.SyncStatusChip
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.DailyLifeHubScreen
import com.example.ui.screens.DailyLifeTool
import com.example.ui.screens.FinanceHubScreen
import com.example.ui.screens.FinanceTool
import com.example.ui.screens.StudentHubScreen
import com.example.ui.screens.StudentTool
import com.example.ui.theme.HisabCalcTheme
import com.example.ui.viewmodel.HisabCalcViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

const val ROUTE_BASIC = "basic"
const val ROUTE_FINANCE = "finance"
const val ROUTE_STUDENT = "student"
const val ROUTE_DAILY_LIFE = "daily_life"

private data class TopTabDestination(
    val route: String,
    val labelSelector: (AppStrings) -> String,
    val testTag: String
)

private val TOP_TABS = listOf(
    TopTabDestination(ROUTE_BASIC, { it.tabBasic }, "tab_basic"),
    TopTabDestination(ROUTE_FINANCE, { it.tabFinance }, "tab_finance"),
    TopTabDestination(ROUTE_STUDENT, { it.tabStudent }, "tab_student"),
    TopTabDestination(ROUTE_DAILY_LIFE, { it.tabDailyLife }, "tab_daily_life")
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
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_BASIC
    val selectedTabIndex = TOP_TABS.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val snackbarHostState = remember { SnackbarHostState() }

    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val calcSoundEnabled by viewModel.calcSoundEnabled.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val currencyRates by viewModel.currencyRatesState.collectAsStateWithLifecycle()
    val isRefreshingRates by viewModel.isRefreshingRates.collectAsStateWithLifecycle()
    val calcState by viewModel.calculatorState.collectAsStateWithLifecycle()
    val calcHistoryState by viewModel.calcHistoryState.collectAsStateWithLifecycle()
    val cashCounts by viewModel.cashCounts.collectAsStateWithLifecycle()
    val cashTargetRaw by viewModel.cashTargetRaw.collectAsStateWithLifecycle()
    val cashOtherPlusRaw by viewModel.cashOtherPlusRaw.collectAsStateWithLifecycle()
    val cashOtherMinusRaw by viewModel.cashOtherMinusRaw.collectAsStateWithLifecycle()
    val partiesState by viewModel.partiesState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val ledgerSummary by viewModel.ledgerSummary.collectAsStateWithLifecycle()

    var showAccountDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showMiniCalcOverlay by remember { mutableStateOf(false) }
    var prefilledLedgerAmount by remember { mutableStateOf<String?>(null) }

    var selectedFinanceTool by remember { mutableStateOf(FinanceTool.KHATA) }
    var selectedStudentTool by remember { mutableStateOf(StudentTool.SCIENTIFIC) }
    var selectedDailyTool by remember { mutableStateOf(DailyLifeTool.HISAAB_BOOK) }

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

    val strings = remember(appLanguage) { stringsFor(appLanguage) }

    CompositionLocalProvider(LocalAppStrings provides strings) {
        val s = LocalAppStrings.current
        val isCashCountFullScreen =
            currentRoute == ROUTE_FINANCE && selectedFinanceTool == FinanceTool.CASH_COUNT
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isCashCountFullScreen) Modifier.statusBarsPadding() else Modifier
                            )
                    ) {
                        if (!isCashCountFullScreen) {
                            TopAppBar(
                                title = {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                actions = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .testTag("language_picker_button")
                                                .clip(RoundedCornerShape(50))
                                                .clickable { showLanguageDialog = true }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Translate,
                                                    contentDescription = s.languageLabel,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = appLanguage.shortBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { showMiniCalcOverlay = !showMiniCalcOverlay },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("floating_mini_calc_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                                contentDescription = s.miniCalcOpenDesc,
                                                tint = if (showMiniCalcOverlay) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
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
                                                .size(38.dp)
                                                .testTag("account_settings_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AccountCircle,
                                                contentDescription = s.settingsTitle,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background
                                )
                            )
                        }

                        PrimaryTabRow(
                            selectedTabIndex = selectedTabIndex,
                            containerColor = MaterialTheme.colorScheme.background
                        ) {
                            TOP_TABS.forEachIndexed { index, tab ->
                                Tab(
                                    selected = selectedTabIndex == index,
                                    onClick = { navigateToTab(tab.route) },
                                    modifier = Modifier
                                        .height(if (isCashCountFullScreen) 38.dp else 44.dp)
                                        .testTag(tab.testTag)
                                ) {
                                    Text(
                                        text = tab.labelSelector(s),
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_BASIC,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_BASIC) {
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
                                    selectedFinanceTool = FinanceTool.KHATA
                                    navigateToTab(ROUTE_FINANCE)
                                },
                                forcedScientificMode = false
                            )
                        }

                        composable(ROUTE_FINANCE) {
                            FinanceHubScreen(
                                selectedTool = selectedFinanceTool,
                                onSelectTool = { selectedFinanceTool = it },
                                summary = ledgerSummary,
                                partiesState = partiesState,
                                transactionsState = transactionsState,
                                schedulesState = schedulesState,
                                cashCounts = cashCounts,
                                cashTargetRaw = cashTargetRaw,
                                cashOtherPlusRaw = cashOtherPlusRaw,
                                cashOtherMinusRaw = cashOtherMinusRaw,
                                appLanguage = appLanguage,
                                isOnline = isOnline,
                                isCloudSignedIn = currentUser != null,
                                isSyncing = isSyncing,
                                currencySymbol = currencySymbol,
                                prefilledAmountFromCalc = prefilledLedgerAmount,
                                onConsumePrefilledAmount = { prefilledLedgerAmount = null },
                                onSendToKhata = { amountStr ->
                                    prefilledLedgerAmount = amountStr
                                    selectedFinanceTool = FinanceTool.KHATA
                                },
                                onSendToCalculator = { amountStr ->
                                    viewModel.loadValueIntoCalculator(amountStr)
                                    navigateToTab(ROUTE_BASIC)
                                },
                                onOpenSyncSettings = { showAccountDialog = true },
                                onAddParty = viewModel::addParty,
                                onDeleteParty = viewModel::deleteParty,
                                onAddTransaction = viewModel::addTransaction,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onCashCountChange = viewModel::onCashCountChanged,
                                onCashIncrement = viewModel::onIncrementCashDenom,
                                onCashTargetChange = viewModel::onCashTargetChanged,
                                onCashOtherPlusChange = viewModel::onCashOtherPlusChanged,
                                onCashOtherMinusChange = viewModel::onCashOtherMinusChanged,
                                onCashReset = viewModel::onResetCashCounter,
                                onAddSchedule = viewModel::addPaymentSchedule,
                                onMarkSchedulePaid = viewModel::markSchedulePaid,
                                onDeleteSchedule = viewModel::deleteSchedule,
                                onShowMessage = viewModel::emitMessage
                            )
                        }

                        composable(ROUTE_STUDENT) {
                            StudentHubScreen(
                                selectedTool = selectedStudentTool,
                                onSelectTool = { selectedStudentTool = it },
                                calcState = calcState,
                                calcHistoryState = calcHistoryState,
                                currencySymbol = currencySymbol,
                                soundEnabled = calcSoundEnabled,
                                onToggleSound = viewModel::toggleCalcSound,
                                onCalcInput = viewModel::onCalcInput,
                                onReciprocal = viewModel::onReciprocalInput,
                                onToggleSign = viewModel::onToggleSign,
                                onBackspace = viewModel::onBackspace,
                                onClear = viewModel::onClear,
                                onEvaluate = viewModel::onEvaluateAndSave,
                                onToggleAngleMode = viewModel::onToggleAngleMode,
                                onMemoryClear = viewModel::onMemoryClear,
                                onMemoryRecall = viewModel::onMemoryRecall,
                                onMemoryAdd = viewModel::onMemoryAdd,
                                onMemorySubtract = viewModel::onMemorySubtract,
                                onUseHistoryItem = viewModel::onUseHistoryItem,
                                onDeleteHistoryEntry = viewModel::onDeleteHistoryEntry,
                                onClearHistory = viewModel::onClearHistory,
                                onSendResultToLedger = { amountStr ->
                                    prefilledLedgerAmount = amountStr
                                    selectedFinanceTool = FinanceTool.KHATA
                                    navigateToTab(ROUTE_FINANCE)
                                }
                            )
                        }

                        composable(ROUTE_DAILY_LIFE) {
                            DailyLifeHubScreen(
                                selectedTool = selectedDailyTool,
                                onSelectTool = { selectedDailyTool = it },
                                appLanguage = appLanguage,
                                summary = ledgerSummary,
                                transactionsState = transactionsState,
                                currencySymbol = currencySymbol,
                                currencyRates = currencyRates,
                                isRefreshingRates = isRefreshingRates,
                                onRefreshCurrencyRates = viewModel::refreshCurrencyRates,
                                onSaveQuickHisaab = viewModel::saveQuickHisaab,
                                onDeleteTransaction = viewModel::deleteTransaction,
                                onShowMessage = viewModel::emitMessage
                            )
                        }
                    }
                }
            }

            if (showMiniCalcOverlay) {
                FloatingMiniCalcOverlay(
                    onClose = { showMiniCalcOverlay = false },
                    onShowMessage = viewModel::emitMessage
                )
            }
        }

        if (showLanguageDialog) {
            LanguagePickerDialog(
                currentLanguage = appLanguage,
                onSelectLanguage = {
                    viewModel.setAppLanguage(it)
                    showLanguageDialog = false
                },
                onDismiss = { showLanguageDialog = false }
            )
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
                currentLanguage = appLanguage,
                onSelectLanguage = viewModel::setAppLanguage,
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
}
