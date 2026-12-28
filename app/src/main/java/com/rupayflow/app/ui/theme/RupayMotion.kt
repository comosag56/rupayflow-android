package com.rupayflow.app.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/**
 * Shared motion tokens honoring Emil Kowalski / Material 3 motion craft:
 * crisp exponential ease-out for arrivals, faster exits, subtle damped springs.
 */
object RupayMotion {
    val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

    const val PRESS_DURATION_MS = 120
    const val STATE_DURATION_MS = 220
    const val TAB_ENTER_MS = 260
    const val TAB_EXIT_MS = 160
    const val CHART_DRAW_MS = 650

    fun <T> crispSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = 440f
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 280f
    )

    fun areAnimationsEnabled(context: Context): Boolean {
        return runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale > 0f
        }.getOrDefault(true)
    }
}

@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) { RupayMotion.areAnimationsEnabled(context) }
}

/**
 * Subtle tactile scale-down on press (0.97f) so primary buttons and interactive tiles
 * feel physically responsive without sluggishness.
 */
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val animationsEnabled = rememberAnimationsEnabled()
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && animationsEnabled) pressedScale else 1f,
        animationSpec = tween(
            durationMillis = RupayMotion.PRESS_DURATION_MS,
            easing = RupayMotion.EaseOutExpo
        ),
        label = "press_scale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
