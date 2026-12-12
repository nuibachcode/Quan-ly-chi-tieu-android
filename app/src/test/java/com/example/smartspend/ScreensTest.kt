package com.example.smartspend

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.smartspend.data.local.AppDatabase
import com.example.smartspend.data.repository.ExpenseRepository
import com.example.smartspend.ui.screens.AddTransactionScreen
import com.example.smartspend.ui.screens.AppLockScreen
import com.example.smartspend.ui.screens.BudgetScreen
import com.example.smartspend.ui.screens.HomeScreen
import com.example.smartspend.ui.screens.PlanScreen
import com.example.smartspend.ui.screens.SettingsScreen
import com.example.smartspend.ui.screens.StatisticsScreen
import com.example.smartspend.ui.theme.SmartExpenseTheme
import com.example.smartspend.ui.viewmodel.ExpenseViewModel
import com.example.smartspend.utils.PinManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Dựng từng màn hình với dữ liệu mẫu để chắc chắn không màn nào bị crash.
 * Ảnh chụp được lưu ở app/build/screenshots để xem lại giao diện khi không có máy ảo.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class ScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var view: View
    private lateinit var db: AppDatabase
    private lateinit var repository: ExpenseRepository
    private lateinit var viewModel: ExpenseViewModel

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = ExpenseRepository(db)
        runBlocking { repository.seedSampleDataIfEmpty() }
        viewModel = ExpenseViewModel(repository)
    }

    @After
    fun tearDown() = db.close()

    private fun show(dark: Boolean = false, content: @Composable () -> Unit) = compose.setContent {
        view = LocalView.current
        SmartExpenseTheme(darkTheme = dark) { Surface(Modifier.fillMaxSize()) { content() } }
    }

    private fun waitForText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    /** captureToImage() chờ một khung hình thật nên treo trên Robolectric; vẽ thẳng view ra bitmap. */
    private fun capture(name: String) {
        // Cho hiệu ứng biểu đồ chạy xong
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        val file = File("build/screenshots/$name.png").apply { parentFile?.mkdirs() }
        compose.runOnIdle {
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun scrollTo(text: String) =
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text, substring = true))

    @Test
    fun home() {
        show { HomeScreen(viewModel) }
        waitForText("Tiền mặt")
        capture("home")
        scrollTo("Highlands Coffee")
        capture("home_transactions")
    }

    @Test
    fun homeDark() {
        show(dark = true) { HomeScreen(viewModel) }
        waitForText("Tiền mặt")
        capture("home_dark")
    }

    @Test
    fun statistics() {
        show { StatisticsScreen(viewModel) }
        waitForText("Xu hướng 6 tháng")
        capture("statistics")
        scrollTo("Chi tiết từng danh mục")
        capture("statistics_detail")
    }

    @Test
    fun statisticsDark() {
        show(dark = true) { StatisticsScreen(viewModel) }
        waitForText("Xu hướng 6 tháng")
        capture("statistics_dark")
    }

    @Test
    fun budget() {
        show { BudgetScreen(viewModel) }
        waitForText("Ăn uống")
        capture("budget")
    }

    @Test
    fun plan() {
        show { PlanScreen(viewModel) }
        waitForText("Mua laptop mới")
        capture("plan_goals")
        compose.onNodeWithText("Sổ nợ").performClick()
        waitForText("Chị Lan")
        capture("plan_debts")
    }

    @Test
    fun navigation() {
        show(dark = true) { MainAppNav(viewModel, true, {}, false, {}, {}) }
        waitForText("Tiền mặt")
        compose.onNodeWithText("Thống kê").performClick()
        waitForText("Xu hướng 6 tháng")
        capture("navigation")
    }

    @Test
    fun settings() {
        show { SettingsScreen(viewModel, isDarkMode = false, onToggleDarkMode = {}, onSecurityChanged = {}) }
        waitForText("Khóa bằng mã PIN")
        capture("settings")
    }

    @Test
    fun lock() {
        show { AppLockScreen(PinManager(context).apply { setPin("1234") }, onUnlockSuccess = {}) }
        waitForText("Nhập mã PIN")
        capture("lock")
    }

    @Test
    fun addTransactionThroughTheForm() {
        var finished = false
        show { AddTransactionScreen(viewModel, onBack = { finished = true }) }
        waitForText("Ăn uống")
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("123000")
        capture("add_transaction")
        compose.onNodeWithText("Lưu giao dịch").performScrollTo().performClick()
        compose.waitUntil(10_000) {
            // Robolectric không tự chạy phần tiếp theo của coroutine trên main looper
            shadowOf(Looper.getMainLooper()).idle()
            finished
        }
        assertTrue(runBlocking { repository.allTransactions.first() }.any { it.amount == 123_000.0 })
    }
}
