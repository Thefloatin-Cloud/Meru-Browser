package com.merubrowser.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Unified motion language for Meru Browser.
 *
 * All transitions, springs, and micro-interactions across toolbars, search, Tab Switcher,
 * Tab Groups, sheets, and overflow popovers share these tuned physics and curves so the UI
 * feels cohesive and holds a locked 120 fps using GPU-friendly transforms.
 */
object MeruMotion {

    // Cohesive Material 3-inspired easing curves
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    // Standardized durations (ms)
    const val DurationInstant: Int = 120
    const val DurationQuick: Int = 175
    const val DurationMedium: Int = 230
    const val DurationProgress: Int = 200

    // Crisp, critically-damped spatial springs (zero sluggish overshoot)
    val SpatialSpringFloat: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.88f,
        stiffness = 480f
    )

    val SpatialSpringIntOffset: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.88f,
        stiffness = 460f
    )

    val SpatialSpringIntSize: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.88f,
        stiffness = 480f
    )

    // Snappy origin-anchored popover spring (e.g. Floating Overflow Menu)
    val PopoverSpringFloat: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 560f
    )

    // Responsive 2-column grid placement & reflow spring (Tab Switcher & Tab Groups)
    val GridPlacementSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.86f,
        stiffness = 430f
    )

    // Soft settle spring for press / drop-target micro-interactions
    val TactileSpringFloat: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 620f
    )

    fun <T> enterTween(durationMillis: Int = DurationQuick): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedDecelerate)

    fun <T> exitTween(durationMillis: Int = DurationInstant): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = EmphasizedAccelerate)

    fun <T> standardTween(durationMillis: Int = DurationQuick): FiniteAnimationSpec<T> =
        tween(durationMillis = durationMillis, easing = StandardEasing)
}
