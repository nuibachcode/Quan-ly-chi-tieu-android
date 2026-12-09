package com.example.smartspend

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.data.repository.ExpenseRepository
import com.example.smartspend.ui.screens.AddTransactionScreen
import com.example.smartspend.ui.screens.AppLockScreen
import com.example.smartspend.ui.screens.BudgetScreen
import com.example.smartspend.ui.screens.HomeScreen
import com.example.smartspend.ui.screens.PlanScreen
import com.example.smartspend.ui.screens.SettingsScreen
import com.example.smartspend.ui.screens.StatisticsScreen
import com.example.smartspend.ui.theme.PrimaryGreen
import com.example.smartspend.ui.theme.SmartExpenseTheme
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.ui.viewmodel.ExpenseViewModelFactory
import com.example.smartspend.utils.BiometricHelper

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: ExpenseViewModel

    private var isUnlocked = mutableStateOf(true)
    private var pinEnabled = mutableStateOf(false)
    private var savedPin = mutableStateOf("")
    private var biometricEnabled = mutableStateOf(false)
    private var pendingAddTransaction = mutableStateOf(false)
    private var lastStoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getDatabase(applicationContext, lifecycleScope)
        val repository = ExpenseRepository(database)
        val factory = ExpenseViewModelFactory(repository)
        viewModel = ViewModelProvider(this, factory)[ExpenseViewModel::class.java]

        val retainedUnlocked = lastNonConfigurationInstance as? Boolean
        if (retainedUnlocked != null) {
            isUnlocked.value = retainedUnlocked
        }
        refreshSecurityState(lockImmediately = retainedUnlocked == null)
        pendingAddTransaction.value = intent.getBooleanExtra(EXTRA_OPEN_ADD_TRANSACTION, false)

        setContent {
            val sharedPrefs = remember { getSharedPreferences(PREFS_NAME, MODE_PRIVATE) }
            val systemDark = isSystemInDarkTheme()
            val isDarkMode = remember { mutableStateOf(sharedPrefs.getBoolean("dark_mode", systemDark)) }

            SmartExpenseTheme(darkTheme = isDarkMode.value) {
                if (!isUnlocked.value) {
                    AppLockScreen(
                        correctPin = savedPin.value,
                        biometricEnabled = biometricEnabled.value,
                        onUnlockSuccess = { isUnlocked.value = true },
                        onBiometricUnlock = {
                            BiometricHelper.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { isUnlocked.value = true },
                                onError = { /* Giữ màn hình khóa và cho phép nhập PIN */ },
                                onCancel = { /* Người dùng chọn nhập PIN */ }
                            )
                        }
                    )
                } else {
                    MainAppNav(
                        viewModel = viewModel,
                        isDarkMode = isDarkMode.value,
                        onToggleDarkMode = {
                            isDarkMode.value = it
                            sharedPrefs.edit().putBoolean("dark_mode", it).apply()
                        },
                        pendingAddTransaction = pendingAddTransaction.value,
                        onPendingAddHandled = { pendingAddTransaction.value = false },
                        onSecurityChanged = { refreshSecurityState(lockImmediately = false) }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD_TRANSACTION, false)) {
            pendingAddTransaction.value = true
        }
    }

    /** Giữ trạng thái mở khóa khi xoay màn hình, nhưng khóa lại nếu tiến trình bị tạo mới. */
    override fun onRetainCustomNonConfigurationInstance(): Any {
        return isUnlocked.value
    }

    override fun onStart() {
        super.onStart()
        val elapsed = System.currentTimeMillis() - lastStoppedAt
        if (lastStoppedAt > 0 && elapsed > LOCK_GRACE_PERIOD_MS) {
            refreshSecurityState(lockImmediately = true)
        }
        viewModel.applyDueRecurringTransactions()
    }

    override fun onStop() {
        lastStoppedAt = System.currentTimeMillis()
        com.example.smartspend.widget.SmartSpendWidgetProvider.refresh(applicationContext)
        super.onStop()
    }

    private fun refreshSecurityState(lockImmediately: Boolean) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        pinEnabled.value = prefs.getBoolean("pin_enabled", false)
        savedPin.value = prefs.getString("app_pin", "") ?: ""
        biometricEnabled.value = prefs.getBoolean("biometric_enabled", false)

        val shouldLock = pinEnabled.value && savedPin.value.isNotBlank()
        isUnlocked.value = !shouldLock || (!lockImmediately && isUnlocked.value)
    }

    companion object {
        const val EXTRA_OPEN_ADD_TRANSACTION = "com.example.smartspend.OPEN_ADD_TRANSACTION"
        private const val PREFS_NAME = "smart_spend_prefs"
        private const val LOCK_GRACE_PERIOD_MS = 300_000L
    }
}

@Composable
fun MainAppNav(
    viewModel: ExpenseViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    pendingAddTransaction: Boolean,
    onPendingAddHandled: () -> Unit,
    onSecurityChanged: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(pendingAddTransaction, currentRoute) {
        if (pendingAddTransaction) {
            if (currentRoute != "add_transaction") {
                navController.navigate("add_transaction")
            }
            onPendingAddHandled()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (currentRoute != "add_transaction") {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentRoute == "home",
                        onClick = { navigateTab(navController, currentRoute, "home") },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Trang chủ") },
                        label = { Text("Trang chủ") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "budget",
                        onClick = { navigateTab(navController, currentRoute, "budget") },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Ngân sách") },
                        label = { Text("Ngân sách") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "plan",
                        onClick = { navigateTab(navController, currentRoute, "plan") },
                        icon = { Icon(Icons.Default.TrackChanges, contentDescription = "Kế hoạch") },
                        label = { Text("Kế hoạch") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "statistics",
                        onClick = { navigateTab(navController, currentRoute, "statistics") },
                        icon = { Icon(Icons.Default.PieChart, contentDescription = "Thống kê") },
                        label = { Text("Thống kê") }
                    )
                    NavigationBarItem(
                        selected = currentRoute == "settings",
                        onClick = { navigateTab(navController, currentRoute, "settings") },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Cài đặt") },
                        label = { Text("Cài đặt") }
                    )
                }
            }
        },
        floatingActionButton = {
            if (currentRoute != "add_transaction") {
                FloatingActionButton(
                    onClick = { navController.navigate("add_transaction") },
                    containerColor = PrimaryGreen,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Thêm giao dịch")
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToPlan = { navigateTab(navController, currentRoute, "plan") }
                )
            }
            composable("budget") {
                BudgetScreen(viewModel = viewModel)
            }
            composable("plan") {
                PlanScreen(viewModel = viewModel)
            }
            composable("statistics") {
                StatisticsScreen(viewModel = viewModel)
            }
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onSecurityChanged = onSecurityChanged
                )
            }
            composable("add_transaction") {
                AddTransactionScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun navigateTab(
    navController: androidx.navigation.NavHostController,
    currentRoute: String?,
    route: String
) {
    if (currentRoute != route) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}
