package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.configureAppCheck
import com.example.data.model.DebtRecord
import com.example.data.model.Expense
import com.example.data.model.RecurringExpense
import com.example.data.model.SavingsGoal
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.AppPreferencesStore
import com.example.data.preferences.ThemeMode
import com.example.data.repository.ExpenseRepository
import com.example.data.repository.FinanceExtrasRepository
import com.example.security.BiometricLockHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.CustomCategoryManagerSheet
import com.example.ui.components.DebtAndSplitBillSheet
import com.example.ui.components.ExpenseEditorSheet
import com.example.ui.components.FavoriteTemplatesSheet
import com.example.ui.components.RecurringExpenseEditorSheet
import com.example.ui.components.SavingsDepositDialog
import com.example.ui.components.SavingsGoalEditorSheet
import com.example.ui.components.WalletManagerSheet
import com.example.ui.screens.BudgetScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.CatatUangTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.widget.CatatUangWidgetProvider
import com.example.widget.WidgetSnapshotStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    RECORDS(
        labelRes = R.string.nav_records,
        selectedIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
        unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
        testTag = "nav_tab_records"
    ),
    SUMMARY(
        labelRes = R.string.nav_summary,
        selectedIcon = Icons.Rounded.Analytics,
        unselectedIcon = Icons.Outlined.Analytics,
        testTag = "nav_tab_summary"
    ),
    BUDGET(
        labelRes = R.string.nav_budget,
        selectedIcon = Icons.Rounded.Savings,
        unselectedIcon = Icons.Outlined.Savings,
        testTag = "nav_tab_budget"
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
}

class MainActivity : FragmentActivity() {
    private val openQuickAddState = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)
        openQuickAddState.value = intent?.getBooleanExtra(CatatUangWidgetProvider.EXTRA_OPEN_QUICK_ADD, false) == true

        enableEdgeToEdge()
        val preferencesStore = AppPreferencesStore(applicationContext)

        setContent {
            val loadedPreferences by preferencesStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = null
            )
            val appPreferences = loadedPreferences ?: AppPreferences()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (appPreferences.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            var isUnlockedThisSession by rememberSaveable { mutableStateOf(false) }
            var biometricError by remember { mutableStateOf<String?>(null) }

            val needsBiometricGate = loadedPreferences?.biometricLockEnabled == true &&
                !isUnlockedThisSession &&
                BiometricLockHelper.canAuthenticate(this)

            LaunchedEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { useDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { useDarkTheme }
                )
            }

            LaunchedEffect(needsBiometricGate) {
                if (needsBiometricGate) {
                    BiometricLockHelper.authenticate(
                        activity = this@MainActivity,
                        onSuccess = {
                            biometricError = null
                            isUnlockedThisSession = true
                        },
                        onError = { msg -> biometricError = msg }
                    )
                }
            }

            CatatUangTheme(
                darkTheme = useDarkTheme,
                dynamicColor = appPreferences.dynamicColor
            ) {
                if (needsBiometricGate) {
                    BiometricLockGateScreen(
                        errorText = biometricError,
                        onUnlockClick = {
                            biometricError = null
                            BiometricLockHelper.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { isUnlockedThisSession = true },
                                onError = { msg -> biometricError = msg }
                            )
                        }
                    )
                } else {
                    AppContent(
                        appPreferences = appPreferences,
                        preferencesStore = preferencesStore,
                        openQuickAddTrigger = openQuickAddState.value,
                        onConsumeQuickAddTrigger = { openQuickAddState.value = false },
                        onBiometricEnabledFromSettings = { enabled ->
                            if (enabled) isUnlockedThisSession = true
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(CatatUangWidgetProvider.EXTRA_OPEN_QUICK_ADD, false)) {
            openQuickAddState.value = true
        }
    }
}

@Composable
private fun BiometricLockGateScreen(
    errorText: String?,
    onUnlockClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = "Kunci Biometrik",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text("CatatUang Terkunci", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = errorText ?: "Verifikasi sidik jari atau kunci perangkat untuk melanjutkan.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onUnlockClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("biometric_unlock_button")
            ) {
                Text("Buka Kunci")
            }
        }
    }
}

@Composable
private fun AppContent(
    appPreferences: AppPreferences,
    preferencesStore: AppPreferencesStore,
    openQuickAddTrigger: Boolean,
    onConsumeQuickAddTrigger: () -> Unit,
    onBiometricEnabledFromSettings: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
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
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            CatatUangShell(
                user = user,
                appPreferences = appPreferences,
                preferencesStore = preferencesStore,
                openQuickAddTrigger = openQuickAddTrigger,
                onConsumeQuickAddTrigger = onConsumeQuickAddTrigger,
                onBiometricEnabledFromSettings = onBiometricEnabledFromSettings,
                onRefreshUser = { currentUser = Firebase.auth.currentUser },
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatatUangShell(
    user: FirebaseUser,
    appPreferences: AppPreferences,
    preferencesStore: AppPreferencesStore,
    openQuickAddTrigger: Boolean,
    onConsumeQuickAddTrigger: () -> Unit,
    onBiometricEnabledFromSettings: (Boolean) -> Unit,
    onRefreshUser: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentUserId = user.uid
    val viewModel: ExpenseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing from CreationExtras" }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ExpenseViewModel(
                    repository = ExpenseRepository(db),
                    extrasRepository = FinanceExtrasRepository(db),
                    currentUserId = currentUserId,
                    onTotalsChanged = { today, cycle, dailyLimit ->
                        WidgetSnapshotStore.saveAndRefresh(app, today, cycle, dailyLimit)
                    }
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val aiParseState by viewModel.aiParseState.collectAsStateWithLifecycle()
    val aiInsightState by viewModel.aiInsightState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(AppTab.RECORDS) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var isRecurringEditorOpen by remember { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<RecurringExpense?>(null) }

    var showWalletManager by remember { mutableStateOf(false) }
    var showCustomCategoryManager by remember { mutableStateOf(false) }
    var showFavoriteTemplates by remember { mutableStateOf(false) }
    var isGoalEditorOpen by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var depositingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var isDebtSheetOpen by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtRecord?>(null) }

    var displayNameOverride by remember(user.uid) { mutableStateOf(user.displayName) }

    LaunchedEffect(openQuickAddTrigger) {
        if (openQuickAddTrigger) {
            selectedTab = AppTab.RECORDS
            editingExpense = null
            viewModel.clearAiParseState()
            isEditorOpen = true
            onConsumeQuickAddTrigger()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    BackHandler(enabled = selectedTab != AppTab.RECORDS) { selectedTab = AppTab.RECORDS }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == AppTab.RECORDS || selectedTab == AppTab.SUMMARY) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingExpense = null
                            viewModel.clearAiParseState()
                            isEditorOpen = true
                        },
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(stringResource(R.string.action_add_expense), style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_expense")
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars, containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useNavigationRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight(), containerColor = MaterialTheme.colorScheme.surface) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, contentDescription = stringResource(tab.labelRes)) },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        AppTab.RECORDS -> RecordsScreen(
                            state = dashboardState,
                            onSelectPeriod = viewModel::setPeriodFilter,
                            onShiftDay = viewModel::shiftSelectedDay,
                            onJumpToToday = viewModel::jumpToToday,
                            onShiftCycle = viewModel::shiftCycleOffset,
                            onSetCustomRange = viewModel::setCustomDateRange,
                            onSetTypeFilter = viewModel::setTypeFilter,
                            onSetWalletFilter = viewModel::setWalletFilter,
                            onToggleCategory = viewModel::toggleCategoryFilter,
                            onToggleCustomCategory = viewModel::toggleCustomCategoryFilter,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onAddExpenseClick = { editingExpense = null; viewModel.clearAiParseState(); isEditorOpen = true },
                            onEditExpenseClick = { expense -> editingExpense = expense; viewModel.clearAiParseState(); isEditorOpen = true },
                            onRecordRecurringNow = viewModel::recordRecurringNow,
                            onUseFavorite = viewModel::recordFavoriteNow,
                            onManageFavorites = { showFavoriteTemplates = true },
                            onNavigateToBudget = { selectedTab = AppTab.BUDGET }
                        )

                        AppTab.SUMMARY -> SummaryScreen(
                            state = dashboardState,
                            aiInsightState = aiInsightState,
                            onSelectSummaryRange = viewModel::setSummaryRange,
                            onGenerateAiInsight = viewModel::generateAiFinancialInsight,
                            onManageWallets = { showWalletManager = true },
                            onNotify = viewModel::emitMessage
                        )

                        AppTab.BUDGET -> BudgetScreen(
                            state = dashboardState,
                            isSaving = isSaving,
                            onSaveBudget = viewModel::saveBudget,
                            onAddRecurringClick = { editingRecurring = null; isRecurringEditorOpen = true },
                            onEditRecurringClick = { recurring -> editingRecurring = recurring; isRecurringEditorOpen = true },
                            onToggleRecurringActive = viewModel::toggleRecurringActive,
                            onRecordRecurringNow = viewModel::recordRecurringNow,
                            onAddGoalClick = { editingGoal = null; isGoalEditorOpen = true },
                            onEditGoalClick = { goal -> editingGoal = goal; isGoalEditorOpen = true },
                            onDepositGoalClick = { goal -> depositingGoal = goal },
                            onAddDebtOrSplitClick = { editingDebt = null; isDebtSheetOpen = true },
                            onEditDebtClick = { debt -> editingDebt = debt; isDebtSheetOpen = true },
                            onToggleDebtSettled = viewModel::toggleDebtSettled
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = dashboardState,
                            appPreferences = appPreferences,
                            userDisplayName = displayNameOverride,
                            userEmail = user.email,
                            onUpdateDisplayName = { newName ->
                                scope.launch {
                                    runCatching {
                                        user.updateProfile(userProfileChangeRequest { displayName = newName }).await()
                                    }.onSuccess {
                                        displayNameOverride = newName
                                        onRefreshUser()
                                        viewModel.emitMessage("Nama tampilan diperbarui")
                                    }.onFailure { err ->
                                        viewModel.emitMessage(err.localizedMessage ?: "Gagal memperbarui nama tampilan")
                                    }
                                }
                            },
                            onSelectThemeMode = { mode -> scope.launch { preferencesStore.setThemeMode(mode) } },
                            onToggleDynamicColor = { enabled -> scope.launch { preferencesStore.setDynamicColor(enabled) } },
                            onToggleBiometricLock = { enabled ->
                                onBiometricEnabledFromSettings(enabled)
                                scope.launch { preferencesStore.setBiometricLockEnabled(enabled) }
                            },
                            onUpdateReminder = { enabled, hour, minute -> scope.launch { preferencesStore.setReminder(enabled, hour, minute) } },
                            onOpenWalletManager = { showWalletManager = true },
                            onOpenCustomCategories = { showCustomCategoryManager = true },
                            onOpenFavoriteTemplates = { showFavoriteTemplates = true },
                            onNotify = viewModel::emitMessage,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }
    }

    if (isEditorOpen) {
        ExpenseEditorSheet(
            initialExpense = editingExpense,
            defaultDateKey = dashboardState.customDateKey,
            walletBalances = dashboardState.walletBalances,
            customCategories = dashboardState.customCategories,
            isSaving = isSaving,
            aiParseState = aiParseState,
            onParseQuickText = viewModel::parseQuickExpenseText,
            onParseReceiptUri = { uri -> viewModel.parseReceiptFromUri(context, uri) },
            onClearAiParseState = viewModel::clearAiParseState,
            onDismiss = { viewModel.clearAiParseState(); isEditorOpen = false; editingExpense = null },
            onSave = { expenseId, title, amount, categoryName, type, walletId, customCatId, receiptPath, dateKey, note, saveAsFav ->
                viewModel.saveExpense(expenseId, title, amount, categoryName, type, walletId, customCatId, receiptPath, dateKey, note, saveAsFav) {
                    viewModel.clearAiParseState(); isEditorOpen = false; editingExpense = null
                }
            },
            onDelete = { expenseId ->
                viewModel.deleteExpense(expenseId) {
                    viewModel.clearAiParseState(); isEditorOpen = false; editingExpense = null
                }
            }
        )
    }

    if (isRecurringEditorOpen) {
        RecurringExpenseEditorSheet(
            initialRecurring = editingRecurring,
            isSaving = isSaving,
            onDismiss = { isRecurringEditorOpen = false; editingRecurring = null },
            onSave = { recurringId, title, amount, category, frequency, dayOfSchedule, note, active ->
                viewModel.saveRecurringExpense(recurringId, title, amount, category, frequency, dayOfSchedule, note, active) {
                    isRecurringEditorOpen = false; editingRecurring = null
                }
            },
            onDelete = { recurringId ->
                viewModel.deleteRecurringExpense(recurringId) { isRecurringEditorOpen = false; editingRecurring = null }
            }
        )
    }

    if (showWalletManager) {
        WalletManagerSheet(
            walletBalances = dashboardState.walletBalances,
            isSaving = isSaving,
            onSaveWallet = { id, name, kind, initial -> viewModel.saveWallet(id, name, kind, initial) },
            onDeleteWallet = viewModel::deleteWallet,
            onDismiss = { showWalletManager = false }
        )
    }

    if (showCustomCategoryManager) {
        CustomCategoryManagerSheet(
            customCategories = dashboardState.customCategories,
            isSaving = isSaving,
            onSaveCategory = { id, name, icon, colorHex, applyType -> viewModel.saveCustomCategory(id, name, icon, colorHex, applyType) },
            onDeleteCategory = viewModel::deleteCustomCategory,
            onDismiss = { showCustomCategoryManager = false }
        )
    }

    if (showFavoriteTemplates) {
        FavoriteTemplatesSheet(
            favorites = dashboardState.favorites,
            walletNamesById = dashboardState.walletNamesById,
            onUseFavorite = viewModel::recordFavoriteNow,
            onDeleteFavorite = viewModel::deleteFavoriteTemplate,
            onDismiss = { showFavoriteTemplates = false }
        )
    }

    if (isGoalEditorOpen) {
        SavingsGoalEditorSheet(
            initialGoal = editingGoal,
            isSaving = isSaving,
            onDismiss = { isGoalEditorOpen = false; editingGoal = null },
            onSave = { goalId, title, targetAmount, savedAmount, iconKey, targetDateKey, note ->
                viewModel.saveSavingsGoal(goalId, title, targetAmount, savedAmount, iconKey, targetDateKey, note) {
                    isGoalEditorOpen = false; editingGoal = null
                }
            },
            onDelete = { goalId ->
                viewModel.deleteSavingsGoal(goalId) { isGoalEditorOpen = false; editingGoal = null }
            }
        )
    }

    depositingGoal?.let { goal ->
        SavingsDepositDialog(
            goal = goal,
            onDismiss = { depositingGoal = null },
            onDeposit = { amount ->
                viewModel.depositToSavingsGoal(goal, amount)
                depositingGoal = null
            }
        )
    }

    if (isDebtSheetOpen) {
        DebtAndSplitBillSheet(
            initialDebt = editingDebt,
            isSaving = isSaving,
            onDismiss = { isDebtSheetOpen = false; editingDebt = null },
            onSaveDebt = { debtId, personName, title, amount, debtType, dueDateKey, settled, note ->
                viewModel.saveDebtRecord(debtId, personName, title, amount, debtType, dueDateKey, settled, note) {
                    isDebtSheetOpen = false; editingDebt = null
                }
            },
            onSaveSplitBill = { title, perPerson, friends, dueDateKey ->
                viewModel.saveSplitBillReceivables(title, perPerson, friends, dueDateKey) {
                    isDebtSheetOpen = false; editingDebt = null
                }
            },
            onDeleteDebt = { debtId ->
                viewModel.deleteDebtRecord(debtId) { isDebtSheetOpen = false; editingDebt = null }
            }
        )
    }
}
