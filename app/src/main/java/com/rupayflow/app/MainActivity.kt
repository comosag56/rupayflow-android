package com.rupayflow.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rupayflow.app.domain.model.ThemeMode
import com.rupayflow.app.notifications.NotificationHelper
import com.rupayflow.app.ui.MainViewModel
import com.rupayflow.app.ui.screens.HomeScreen
import com.rupayflow.app.ui.screens.InsightsScreen
import com.rupayflow.app.ui.screens.LedgerScreen
import com.rupayflow.app.ui.screens.MoreScreen
import com.rupayflow.app.ui.screens.PlanScreen
import com.rupayflow.app.ui.screens.QuickCategorizeSheet
import com.rupayflow.app.ui.theme.RupayFlowTheme
import com.rupayflow.app.ui.theme.RupayMotion
import com.rupayflow.app.ui.theme.RupayTheme

private enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LEDGER("Ledger", Icons.Rounded.ReceiptLong),
    INSIGHTS("Insights", Icons.Rounded.BarChart),
    PLAN("Plan", Icons.Rounded.AccountBalanceWallet),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : FragmentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private val openUncategorizedTrigger = mutableStateOf(false)
    private var isUnlocked by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (state.prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshPermissions()
                        if (state.prefs.appLockEnabled && !isUnlocked) {
                            promptBiometricUnlock()
                        }
                    } else if (event == Lifecycle.Event.ON_STOP && state.prefs.appLockEnabled) {
                        isUnlocked = false
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            RupayFlowTheme(darkTheme = darkTheme) {
                if (state.prefs.appLockEnabled && !isUnlocked) {
                    AppLockScreen(onUnlockClick = { promptBiometricUnlock() })
                } else {
                    MainScaffold(
                        state = state,
                        viewModel = viewModel,
                        openUncategorizedRequest = openUncategorizedTrigger.value,
                        onUncategorizedHandled = { openUncategorizedTrigger.value = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val txnId = intent?.getLongExtra(NotificationHelper.EXTRA_TXN_ID, -1L) ?: -1L
        if (txnId > 0L) {
            openUncategorizedTrigger.value = true
        }
    }

    private fun promptBiometricUnlock() {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            isUnlocked = true
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isUnlocked = true
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock RupayFlow")
            .setSubtitle("Verify your identity to continue")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun AppLockScreen(onUnlockClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text("RupayFlow is locked", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Unlock to view your finances",
                style = MaterialTheme.typography.bodySmall,
                color = RupayTheme.extra.subtleText
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = onUnlockClick) {
                Text("Unlock")
            }
        }
    }
}

@Composable
private fun MainScaffold(
    state: com.rupayflow.app.ui.MainUiState,
    viewModel: MainViewModel,
    openUncategorizedRequest: Boolean,
    onUncategorizedHandled: () -> Unit
) {
    var currentTab by remember { mutableIntStateOf(0) }
    var showQuickSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(openUncategorizedRequest) {
        if (openUncategorizedRequest) {
            showQuickSheet = true
            onUncategorizedHandled()
        }
    }

    LaunchedEffect(state.statusBanner) {
        state.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                NavTab.entries.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = currentTab == idx,
                        onClick = { currentTab = idx },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onBackground,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = RupayTheme.extra.subtleText,
                            unselectedTextColor = RupayTheme.extra.subtleText
                        ),
                        icon = {
                            if (tab == NavTab.HOME && state.uncategorized.isNotEmpty()) {
                                BadgedBox(badge = { Badge { Text("${state.uncategorized.size}") } }) {
                                    Icon(tab.icon, contentDescription = tab.label)
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    (fadeIn(tween(RupayMotion.TAB_ENTER_MS, easing = RupayMotion.EaseOutExpo)) +
                        slideInHorizontally(tween(RupayMotion.TAB_ENTER_MS, easing = RupayMotion.EaseOutExpo)) {
                            if (forward) it / 16 else -it / 16
                        }) togetherWith
                        (fadeOut(tween(RupayMotion.TAB_EXIT_MS)) +
                            slideOutHorizontally(tween(RupayMotion.TAB_EXIT_MS)) {
                                if (forward) -it / 20 else it / 20
                            })
                },
                label = "main_nav_transition"
            ) { tabIdx ->
                when (NavTab.entries[tabIdx]) {
                    NavTab.HOME -> HomeScreen(
                        state = state,
                        onPrevMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth,
                        onOpenUncategorized = { showQuickSheet = true },
                        onOpenLedger = { currentTab = NavTab.LEDGER.ordinal },
                        onOpenInsights = { currentTab = NavTab.INSIGHTS.ordinal },
                        onOpenPermissions = { currentTab = NavTab.SETTINGS.ordinal },
                        onTransactionClick = {
                            if (!it.isCategorized && !it.isIgnored) showQuickSheet = true
                            else currentTab = NavTab.LEDGER.ordinal
                        }
                    )
                    NavTab.LEDGER -> LedgerScreen(
                        state = state,
                        onAddManual = viewModel::addManualTransaction,
                        onUpdateTransaction = viewModel::updateTransaction,
                        onDeleteTransaction = viewModel::deleteTransaction
                    )
                    NavTab.INSIGHTS -> InsightsScreen(
                        state = state,
                        onPrevMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth
                    )
                    NavTab.PLAN -> PlanScreen(
                        state = state,
                        onSaveBudget = viewModel::saveBudget,
                        onDeleteBudget = viewModel::deleteBudget,
                        onAddGoal = viewModel::addGoal,
                        onContributeGoal = viewModel::contributeToGoal,
                        onDeleteGoal = viewModel::deleteGoal,
                        onAddBill = viewModel::addBill,
                        onMarkBillPaid = viewModel::markBillPaid,
                        onDeleteBill = viewModel::deleteBill
                    )
                    NavTab.SETTINGS -> MoreScreen(
                        state = state,
                        onRefreshPermissions = viewModel::refreshPermissions,
                        onImportPastSms = viewModel::importPastBankSms,
                        onConnectEmail = viewModel::connectEmailAccount,
                        onSetEmailEnabled = viewModel::setEmailSyncEnabled,
                        onSyncEmailNow = viewModel::syncEmailNow,
                        onDisconnectEmail = viewModel::disconnectEmail,
                        onSetTheme = viewModel::setThemeMode,
                        onSetOverlayEnabled = viewModel::setOverlayEnabled,
                        onSetPromptOnCredit = viewModel::setPromptOnCredit,
                        onSetAppLockEnabled = viewModel::setAppLockEnabled,
                        onAddSelfUpiId = viewModel::addSelfUpiId,
                        onRemoveSelfUpiId = viewModel::removeSelfUpiId,
                        onSaveAccount = viewModel::saveAccount,
                        onDeleteAccount = viewModel::deleteAccount,
                        onAddCategory = viewModel::addCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onDeleteRule = viewModel::deleteMerchantRule,
                        onShareCsv = viewModel::shareCsvExport,
                        onShareBackup = viewModel::shareBackupJson,
                        onRestoreBackup = viewModel::restoreBackupJson
                    )
                }
            }
        }
    }

    if (showQuickSheet && state.uncategorized.isNotEmpty()) {
        QuickCategorizeSheet(
            queue = state.uncategorized,
            categories = state.categories,
            onSave = { txnId, catId, note, saveRule, autoSave ->
                viewModel.categorizeQuick(txnId, catId, note, saveRule, autoSave)
            },
            onTransfer = { viewModel.markTransfer(it) },
            onIgnore = { viewModel.markIgnored(it) },
            onDismiss = { showQuickSheet = false }
        )
    }
}
