package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.entity.TransactionEntity
import com.example.data.preferences.AppPreferences
import com.example.security.SecurityHelper
import com.example.ui.components.*
import com.example.ui.screens.auth.AppLockScreen
import com.example.ui.screens.auth.LoginScreen
import com.example.ui.screens.auth.ResetPinScreen
import com.example.ui.screens.auth.SignUpScreen
import com.example.ui.screens.budget.BudgetScreen
import com.example.ui.screens.calendar.CalendarViewScreen
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.denapaona.DenaPaonaScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.recurring.RecurringScreen
import com.example.ui.screens.savings.SavingsScreen
import com.example.ui.screens.transactions.AddEditTransactionDialog
import com.example.ui.screens.transactions.TransactionsScreen
import com.example.ui.screens.wallets.WalletsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.MoneyManagerViewModel
import com.example.util.LocalAppStrings
import com.example.util.getAppStrings

enum class AuthScreenState {
    LOGIN,
    SIGNUP,
    RESET_PIN
}

enum class SubScreen {
    NONE,
    BUDGET_PAGE,
    WALLETS_PAGE,
    RECURRING_PAGE,
    CALENDAR_PAGE
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Runtime Notification Permission for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }

        // Initialize WorkManager reminder if enabled
        val initPrefs = AppPreferences(this)
        if (initPrefs.isDailyReminderEnabled) {
            com.example.notification.NotificationHelper.scheduleDailyReminder(this)
        }

        setContent {
            val context = this
            val prefs = remember { AppPreferences(context) }
            var darkModePref by remember { mutableStateOf(prefs.darkMode) }
            var currentLanguage by remember { mutableStateOf(prefs.appLanguage) }

            val systemDark = isSystemInDarkTheme()
            val isDark = when (darkModePref) {
                "DARK" -> true
                "LIGHT" -> false
                else -> systemDark
            }

            val appStrings = remember(currentLanguage) { getAppStrings(currentLanguage) }

            CompositionLocalProvider(LocalAppStrings provides appStrings) {
                MyApplicationTheme(darkTheme = isDark) {
                    val authViewModel: AuthViewModel = viewModel()
                    val moneyManagerViewModel: MoneyManagerViewModel = viewModel()

                    val authState by authViewModel.uiState.collectAsState()
                    var authScreenState by remember { mutableStateOf(AuthScreenState.LOGIN) }

                    val remoteConfigManager = remember { com.example.security.RemoteConfigManager.getInstance(context) }
                    val remoteConfig by remoteConfigManager.configState.collectAsState()

                    LaunchedEffect(Unit) {
                        remoteConfigManager.fetchAndActivateConfig()
                    }

                    var showSplash by remember { mutableStateOf(true) }
                    LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(1100)
                        showSplash = false
                    }

                    if (showSplash) {
                        com.example.ui.screens.splash.SplashScreen()
                    } else if (remoteConfigManager.shouldBlockApp(remoteConfig)) {
                        com.example.security.FullScreenKillDialog(
                            securityConfig = remoteConfig,
                            isForceUpdateOnly = !remoteConfig.isKilled && remoteConfig.forceUpdate,
                            onOpenPlayStore = { url ->
                                try {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(url.ifBlank { "https://play.google.com/store/apps/details?id=${context.packageName}" })
                                        )
                                    )
                                } catch (_: Exception) {}
                            }
                        )
                    } else {
                        LaunchedEffect(authState.currentUser?.mobile) {
                            authState.currentUser?.mobile?.let { mobile ->
                                moneyManagerViewModel.userMobileFlow.value = mobile
                            }
                        }

                        if (!authState.isAuthenticated) {
                            when (authScreenState) {
                                AuthScreenState.LOGIN -> {
                                    LoginScreen(
                                        authViewModel = authViewModel,
                                        uiState = authState,
                                        onNavigateToSignUp = { authScreenState = AuthScreenState.SIGNUP },
                                        onNavigateToResetPin = { authScreenState = AuthScreenState.RESET_PIN }
                                    )
                                }
                            AuthScreenState.SIGNUP -> {
                                BackHandler { authScreenState = AuthScreenState.LOGIN }
                                SignUpScreen(
                                    authViewModel = authViewModel,
                                    uiState = authState,
                                    onNavigateToLogin = { authScreenState = AuthScreenState.LOGIN }
                                )
                            }
                            AuthScreenState.RESET_PIN -> {
                                BackHandler { authScreenState = AuthScreenState.LOGIN }
                                ResetPinScreen(
                                    authViewModel = authViewModel,
                                    uiState = authState,
                                    onNavigateToLogin = { authScreenState = AuthScreenState.LOGIN }
                                )
                            }
                        }
                    } else if (authState.isAppLocked) {
                        AppLockScreen(
                            authViewModel = authViewModel,
                            userName = authState.currentUser?.name ?: "ব্যবহারকারী",
                            onBiometricTrigger = {
                                if (SecurityHelper.canAuthenticateWithBiometrics(context)) {
                                    SecurityHelper.authenticateWithBiometrics(
                                        activity = context,
                                        onSuccess = { authViewModel.unlockWithBiometrics() },
                                        onError = { /* handled gracefully */ }
                                    )
                                }
                            },
                            onLogout = { authViewModel.logout() }
                        )
                    } else {
                        // Main App UI
                        MainMoneyManagerContent(
                            activity = context,
                            authViewModel = authViewModel,
                            moneyViewModel = moneyManagerViewModel,
                            isDark = isDark,
                            currentLanguage = currentLanguage,
                            onLanguageToggle = {
                                val next = if (currentLanguage == "en") "bn" else "en"
                                currentLanguage = next
                                prefs.appLanguage = next
                            },
                            onLanguageChange = { newLang ->
                                currentLanguage = newLang
                                prefs.appLanguage = newLang
                            },
                            onThemeToggle = {
                                val nextMode = if (isDark) "LIGHT" else "DARK"
                                darkModePref = nextMode
                                prefs.darkMode = nextMode
                            }
                        )
                    }
                }
            }
        }
    }
}

    override fun onResume() {
        super.onResume()
        // Instantly re-fetch and evaluate Remote Config kill-switch whenever app comes to foreground
        com.example.security.RemoteConfigManager.getInstance(this).fetchAndActivateConfigAsync()
    }
}

@Composable
fun MainMoneyManagerContent(
    activity: FragmentActivity,
    authViewModel: AuthViewModel,
    moneyViewModel: MoneyManagerViewModel,
    isDark: Boolean,
    currentLanguage: String = "en",
    onLanguageToggle: () -> Unit = {},
    onLanguageChange: (String) -> Unit = {},
    onThemeToggle: () -> Unit
) {
    val authState by authViewModel.uiState.collectAsState()
    val summary by moneyViewModel.dashboardSummary.collectAsState()
    val allTransactions by moneyViewModel.allTransactions.collectAsState()
    val denaPaonaList by moneyViewModel.denaPaonaList.collectAsState()
    val savingsList by moneyViewModel.savingsList.collectAsState()
    val monthlyBudgets by moneyViewModel.monthlyBudgets.collectAsState()
    val walletsList by moneyViewModel.walletsList.collectAsState()
    val recurringList by moneyViewModel.recurringList.collectAsState()
    val syncState by moneyViewModel.syncState.collectAsState()

    var currentTab by remember { mutableStateOf(BottomNavTab.DASHBOARD) }
    var activeSubScreen by remember { mutableStateOf(SubScreen.NONE) }
    var showCalculator by remember { mutableStateOf(false) }

    // Dialog state for quick add transaction (+ আয় / - ব্যয়)
    var showAddTxDialog by remember { mutableStateOf(false) }
    var addTxDefaultType by remember { mutableStateOf("EXPENSE") }
    var selectedTxForEdit by remember { mutableStateOf<TransactionEntity?>(null) }

    // Handle back button
    BackHandler(enabled = activeSubScreen != SubScreen.NONE || currentTab != BottomNavTab.DASHBOARD) {
        if (activeSubScreen != SubScreen.NONE) {
            activeSubScreen = SubScreen.NONE
        } else if (currentTab != BottomNavTab.DASHBOARD) {
            currentTab = BottomNavTab.DASHBOARD
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Money Manager BD",
                syncState = syncState,
                isDarkTheme = isDark,
                currentLanguage = currentLanguage,
                onSyncClick = { moneyViewModel.syncWithCloud() },
                onLanguageToggle = onLanguageToggle,
                onCalculatorClick = { showCalculator = true },
                onThemeToggle = onThemeToggle,
                onProfileClick = { currentTab = BottomNavTab.BUDGET_SETTINGS },
                onLogoutClick = { authViewModel.logout() }
            )
        },
        bottomBar = {
            AppBottomBar(
                currentTab = currentTab,
                onTabSelected = { tab ->
                    activeSubScreen = SubScreen.NONE
                    currentTab = tab
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (activeSubScreen) {
                SubScreen.BUDGET_PAGE -> {
                    BudgetScreen(
                        viewModel = moneyViewModel,
                        budgets = monthlyBudgets,
                        summary = summary
                    )
                }

                SubScreen.WALLETS_PAGE -> {
                    WalletsScreen(
                        viewModel = moneyViewModel,
                        wallets = walletsList,
                        onBack = { activeSubScreen = SubScreen.NONE }
                    )
                }

                SubScreen.RECURRING_PAGE -> {
                    RecurringScreen(
                        viewModel = moneyViewModel,
                        recurringList = recurringList,
                        onBack = { activeSubScreen = SubScreen.NONE }
                    )
                }

                SubScreen.CALENDAR_PAGE -> {
                    CalendarViewScreen(
                        viewModel = moneyViewModel,
                        transactions = allTransactions,
                        onAddTransactionForDate = { dateMillis ->
                            addTxDefaultType = "EXPENSE"
                            selectedTxForEdit = TransactionEntity(
                                id = java.util.UUID.randomUUID().toString(),
                                userMobile = "",
                                type = "EXPENSE",
                                amount = 0.0,
                                category = "অন্যান্য",
                                paymentMethod = "ক্যাশ",
                                date = dateMillis,
                                note = ""
                            )
                            showAddTxDialog = true
                        },
                        onBack = { activeSubScreen = SubScreen.NONE }
                    )
                }

                SubScreen.NONE -> {
                    when (currentTab) {
                        BottomNavTab.DASHBOARD -> {
                            DashboardScreen(
                                viewModel = moneyViewModel,
                                summary = summary,
                                recentTransactions = allTransactions,
                                onAddIncomeClick = {
                                    addTxDefaultType = "INCOME"
                                    selectedTxForEdit = null
                                    showAddTxDialog = true
                                },
                                onAddExpenseClick = {
                                    addTxDefaultType = "EXPENSE"
                                    selectedTxForEdit = null
                                    showAddTxDialog = true
                                },
                                onNavigateToTransactions = { currentTab = BottomNavTab.TRANSACTIONS },
                                onNavigateToDenaPaona = { currentTab = BottomNavTab.DENA_PAONA },
                                onNavigateToSavings = { currentTab = BottomNavTab.SAVINGS },
                                onNavigateToBudget = { activeSubScreen = SubScreen.BUDGET_PAGE },
                                onNavigateToWallets = { activeSubScreen = SubScreen.WALLETS_PAGE },
                                onNavigateToRecurring = { activeSubScreen = SubScreen.RECURRING_PAGE },
                                onNavigateToCalendar = { activeSubScreen = SubScreen.CALENDAR_PAGE },
                                onTransactionClick = { tx ->
                                    selectedTxForEdit = tx
                                    showAddTxDialog = true
                                }
                            )
                        }

                        BottomNavTab.TRANSACTIONS -> {
                            TransactionsScreen(
                                viewModel = moneyViewModel,
                                transactions = allTransactions,
                                onAddTransactionClick = {
                                    addTxDefaultType = "EXPENSE"
                                    selectedTxForEdit = null
                                    showAddTxDialog = true
                                },
                                onOpenCalendar = { activeSubScreen = SubScreen.CALENDAR_PAGE }
                            )
                        }

                        BottomNavTab.DENA_PAONA -> {
                            DenaPaonaScreen(
                                viewModel = moneyViewModel,
                                items = denaPaonaList
                            )
                        }

                        BottomNavTab.SAVINGS -> {
                            SavingsScreen(
                                viewModel = moneyViewModel,
                                savingsList = savingsList
                            )
                        }

                        BottomNavTab.BUDGET_SETTINGS -> {
                            ProfileScreen(
                                authViewModel = authViewModel,
                                moneyManagerViewModel = moneyViewModel,
                                currentUser = authState.currentUser,
                                currentLanguage = currentLanguage,
                                onLanguageChange = onLanguageChange,
                                onLogout = { authViewModel.logout() }
                            )
                        }
                    }
                }
            }
        }
    }

    // Popup Calculator Dialog (Compact Modal)
    if (showCalculator) {
        CompactCalculatorDialog(onDismiss = { showCalculator = false })
    }

    // Add / Edit Transaction Dialog
    if (showAddTxDialog) {
        AddEditTransactionDialog(
            initialTransaction = selectedTxForEdit,
            defaultType = addTxDefaultType,
            onDismiss = {
                showAddTxDialog = false
                selectedTxForEdit = null
            },
            onConfirm = { tx ->
                if (selectedTxForEdit != null) {
                    moneyViewModel.updateTransaction(tx)
                } else {
                    moneyViewModel.addTransaction(
                        type = tx.type,
                        amount = tx.amount,
                        category = tx.category,
                        paymentMethod = tx.paymentMethod,
                        date = tx.date,
                        note = tx.note
                    )
                }
                showAddTxDialog = false
                selectedTxForEdit = null
            }
        )
    }
}
