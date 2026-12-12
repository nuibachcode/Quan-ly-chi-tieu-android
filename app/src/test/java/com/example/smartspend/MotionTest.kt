package com.example.smartspend

import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartspend.ui.components.AnimatedMoney
import com.example.smartspend.ui.components.animatedProgress
import com.example.smartspend.ui.components.rememberEntrance
import com.example.smartspend.utils.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class MotionTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun moneyStopsAtTheExactAmountWithoutRecomposingItsParent() {
        var balance by mutableDoubleStateOf(0.0)
        var parentCompositions = 0
        compose.setContent {
            Column {
                SideEffect { parentCompositions++ }
                AnimatedMoney(value = balance, fontSize = 20.sp, color = Color.Black)
            }
        }
        compose.waitForIdle()

        // Số lớn hơn độ chính xác của Float
        listOf(1_234_567_891.0, -45_001.0, 0.0).forEachIndexed { index, amount ->
            balance = amount
            compose.waitForIdle()
            compose.onNodeWithText(Formatters.moneyWithUnit(amount)).assertIsDisplayed()
            // Chỉ recompose khi số dư đổi, không theo từng khung hình
            assertTrue("$parentCompositions lần", parentCompositions <= index + 2)
        }
    }

    @Test
    fun progressAnimatesInTheDrawPhaseOnly() {
        var target by mutableFloatStateOf(0.4f)
        var compositions = 0
        val drawn = mutableListOf<Float>()
        lateinit var view: View
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            view = LocalView.current
            val progress = animatedProgress(target, rememberEntrance(ready = true))
            SideEffect { compositions++ }
            Canvas(Modifier.size(20.dp)) { drawn += progress() }
        }
        repeat(60) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        }
        assertEquals(0.4f, drawn.last(), 0.001f)
        assertTrue("Phải có nhiều khung hình trung gian: ${drawn.size}", drawn.distinct().size > 5)
        assertEquals(1, compositions)

        target = 0.9f
        repeat(60) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            compose.runOnUiThread { view.draw(android.graphics.Canvas(bitmap)) }
        }
        assertEquals(0.9f, drawn.last(), 0.001f)
        assertEquals(2, compositions)
    }
}
