package com.example.smartspend.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.example.smartspend.utils.Formatters
import kotlin.math.round

/*
 * Hiệu ứng dùng chung. Hai quy tắc để không làm chậm app:
 *  1. Chỉ chạy khi có thay đổi (chạm, mở màn hình, số liệu đổi), không chạy theo thao tác cuộn.
 *  2. Giá trị đang chạy được đọc ở bước vẽ (graphicsLayer, Canvas, lambda progress), nên Compose
 *     không phải recompose từng khung hình. Riêng AnimatedMoney phải đổi chữ, nên chỉ recompose một Text.
 */

/** Số tiền chạy từ giá trị cũ sang giá trị mới. Quay lại màn hình mà số không đổi thì không chạy lại. */
@Composable
fun AnimatedMoney(
    value: Double,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier
) {
    var shown by rememberSaveable { mutableDoubleStateOf(value) }
    LaunchedEffect(value) {
        val start = shown
        if (start != value) {
            animate(0f, 1f, animationSpec = tween(600, easing = FastOutSlowInEasing)) { fraction, _ ->
                // + 0.0 đổi -0.0 thành 0.0, tránh hiện "-0 đ" khi số chạy ngang qua 0
                shown = round(start + (value - start) * fraction) + 0.0
            }
            // Float không đủ chính xác cho số tiền lớn, nên luôn chốt lại đúng giá trị thật
            shown = value
        }
    }
    Text(
        text = Formatters.moneyWithUnit(shown),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = FontWeight.ExtraBold
    )
}

/**
 * Tiến độ 0 → 1 chạy một lần khi mở màn hình và đã có dữ liệu.
 * Đặt ở cấp màn hình, không đặt trong item của LazyColumn, để cuộn qua lại không chạy lại.
 */
@Composable
fun rememberEntrance(ready: Boolean): () -> Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(ready) {
        if (ready) progress.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    return remember { { progress.value } }
}

/** Độ dài thanh tiến độ: mọc ra theo [entrance] và trượt êm khi [target] thay đổi. */
@Composable
fun animatedProgress(target: Float, entrance: () -> Float): () -> Float {
    val current = animateFloatAsState(target, tween(400, easing = FastOutSlowInEasing), label = "progress")
    return remember(entrance) { { current.value * entrance() } }
}

/** Nút lún nhẹ khi nhấn. */
@Composable
fun Modifier.pressScale(interactionSource: InteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "press"
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/** Phóng to có nảy nhẹ khi [active], dùng cho icon tab đang chọn và chấm PIN đã nhập. */
@Composable
fun Modifier.popScale(active: Boolean, inactiveScale: Float, activeScale: Float): Modifier {
    val scale = animateFloatAsState(
        targetValue = if (active) activeScale else inactiveScale,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "pop"
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

/**
 * Các mục trượt tới vị trí mới khi thêm hoặc xóa.
 * Cố ý tắt mờ dần: khi đổi tab hay bộ lọc, mục cũ sẽ không lẫn vào mục mới.
 */
fun LazyItemScope.slideOnReorder(): Modifier = with(this) {
    Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
}
