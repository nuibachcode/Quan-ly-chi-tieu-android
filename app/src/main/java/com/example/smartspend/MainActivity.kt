package com.example.smartspend

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.data.repository.ExpenseRepository
import com.example.smartspend.ui.components.popScale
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
import com.example.smartspend.utils.AppPrefs
import com.example.smartspend.utils.BiometricHelper
import com.example.smartspend.utils.PinManager
import com.example.smartspend.widget.SmartSpendWidgetProvider

/**
 * Trạng thái khóa sống trong ViewModel: giữ nguyên khi xoay màn hình,
 * nhưng mất đi (tức là khóa lại) khi tiến trình bị hệ thống thu hồi.
 */
class AppLockViewModel : ViewModel() {
    var isUnlocked by mutableStateOf(false)

    /** Thời điểm ứng dụng xuống nền, theo elapsedRealtime để đổi giờ máy không ảnh hưởng. */
    var stoppedAt: Long? = null
}

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: ExpenseViewModel
    private lateinit var lock: AppLockViewModel
    private lateinit var pinManager: PinManager
    private var pendingAddTransaction by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = ExpenseRepository(AppDatabase.getDatabase(applicationContext))
        viewModel = ViewModelProvider(this, ExpenseViewModelFactory(repository))[ExpenseViewModel::class.java]
        lock = ViewModelProvider(this)[AppLockViewModel::class.java]
        pinManager = PinManager(applicationContext)
        hideFromRecentsWhenProtected()

        // Khi Activity được tạo lại (xoay màn hình), intent cũ vẫn còn nên không xử lý lần nữa
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val prefs = remember { getSharedPreferences(AppPrefs.NAME, MODE_PRIVATE) }
            val systemDark = isSystemInDarkTheme()
            var isDarkMode by remember { mutableStateOf(prefs.getBoolean(AppPrefs.DARK_MODE, systemDark)) }

            SmartExpenseTheme(darkTheme = isDarkMode) {
                if (pinManager.isEnabled && !lock.isUnlocked) {
                    AppLockScreen(
                        pinManager = pinManager,
                        onUnlockSuccess = { lock.isUnlocked = true },
                        onBiometricUnlock = {
                            BiometricHelper.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { lock.isUnlocked = true },
                                onError = { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() },
                                onCancel = { /* Người dùng chọn nhập PIN */ }
                            )
                        }
                    )
                } else {
                    MainAppNav(
                        viewModel = viewModel,
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = {
                            isDarkMode = it
                            prefs.edit { putBoolean(AppPrefs.DARK_MODE, it) }
                        },
                        pendingAddTransaction = pendingAddTransaction,
                        onPendingAddHandled = { pendingAddTransaction = false },
                        onSecurityChanged = {
                            // Người vừa đổi cài đặt đã ở trong ứng dụng, không bắt nhập PIN ngay
                            lock.isUnlocked = true
                            hideFromRecentsWhenProtected()
                            SmartSpendWidgetProvider.refresh(applicationContext)
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD_TRANSACTION, false)) pendingAddTransaction = true
    }

    override fun onStart() {
        super.onStart()
        val stoppedAt = lock.stoppedAt
        if (stoppedAt != null && SystemClock.elapsedRealtime() - stoppedAt > LOCK_GRACE_PERIOD_MS) {
            lock.isUnlocked = false
        }
        lock.stoppedAt = null
        viewModel.onAppResumed()
    }

    override fun onStop() {
        lock.stoppedAt = SystemClock.elapsedRealtime()
        SmartSpendWidgetProvider.refresh(applicationContext)
        super.onStop()
    }

    /** Ẩn ảnh xem trước ở màn hình đa nhiệm khi có khóa, để không lộ số dư. */
    private fun hideFromRecentsWhenProtected() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(!pinManager.isEnabled)
        }
    }

    companion object {
        const val EXTRA_OPEN_ADD_TRANSACTION = "com.example.smartspend.OPEN_ADD_TRANSACTION"
        private const val LOCK_GRACE_PERIOD_MS = 60_000L
    }
}

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Trang chủ", Icons.Default.Home),
    BUDGET("budget", "Ngân sách", Icons.Default.AccountBalanceWallet),
    PLAN("plan", "Kế hoạch", Icons.Default.TrackChanges),
    STATISTICS("statistics", "Thống kê", Icons.Default.PieChart),
    SETTINGS("settings", "Cài đặt", Icons.Default.Settings)
}

private const val ADD_TRANSACTION = "add_transaction"
private const val FORM_ANIMATION_MS = 150

@Composable
fun MainAppNav(
    viewModel: ExpenseViewModel,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    pendingAddTransaction: Boolean,
    onPendingAddHandled: () -> Unit,
    onSecurityChanged: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
    }

    LaunchedEffect(pendingAddTransaction, currentRoute) {
        // Chờ NavHost sẵn sàng (có route hiện tại) rồi mới điều hướng
        if (pendingAddTransaction && currentRoute != null) {
            navController.navigate(ADD_TRANSACTION) { launchSingleTop = true }
            onPendingAddHandled()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (currentRoute != ADD_TRANSACTION) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navController.openTab(tab) },
                            icon = {
                                Icon(
                                    tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.popScale(
                                        active = currentRoute == tab.route,
                                        inactiveScale = 1f,
                                        activeScale = 1.15f
                                    )
                                )
                            },
                            // Máy hẹp 360dp hoặc font hệ thống rộng: nhãn phải luôn nằm trên một dòng
                            label = { Text(tab.label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentRoute != ADD_TRANSACTION) {
                FloatingActionButton(
                    onClick = { navController.navigate(ADD_TRANSACTION) { launchSingleTop = true } },
                    containerColor = PrimaryGreen,
                    contentColor = Color.White,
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
            startDestination = Tab.HOME.route,
            modifier = Modifier.padding(innerPadding),
            // Mặc định Navigation Compose làm mờ chéo 700 ms, khiến việc đổi tab có cảm giác chậm
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            composable(Tab.HOME.route) {
                HomeScreen(viewModel = viewModel, onNavigateToPlan = { navController.openTab(Tab.PLAN) })
            }
            composable(Tab.BUDGET.route) { BudgetScreen(viewModel = viewModel) }
            composable(Tab.PLAN.route) { PlanScreen(viewModel = viewModel) }
            composable(Tab.STATISTICS.route) { StatisticsScreen(viewModel = viewModel) }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(
                    viewModel = viewModel,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = onToggleDarkMode,
                    onSecurityChanged = onSecurityChanged
                )
            }
            composable(
                route = ADD_TRANSACTION,
                // Trượt nhẹ lên để phân biệt "mở form" với "đổi tab"
                enterTransition = {
                    slideInVertically(tween(FORM_ANIMATION_MS)) { it / 12 } + fadeIn(tween(FORM_ANIMATION_MS))
                }
            ) {
                AddTransactionScreen(
                    viewModel = viewModel,
                    // Chỉ lùi khi còn ở màn hình này, tránh bấm hai lần làm NavHost trống
                    onBack = { navController.popBackStack(ADD_TRANSACTION, inclusive = true) }
                )
            }
        }
    }
}

private fun NavHostController.openTab(tab: Tab) {
    navigate(tab.route) {
        popUpTo(Tab.HOME.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
