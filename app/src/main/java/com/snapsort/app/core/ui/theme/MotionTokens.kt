package com.snapsort.app.core.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion tokens — every duration and spring in the app lives here.
 *
 * Rules of use:
 * - Prefer springs for anything physical (press feedback, entrances,
 *   counters): they respond to interruption instead of fighting it.
 * - Tweens are for fades and shimmer, where a fixed duration reads
 *   better than overshoot.
 * - When reduced motion is on ([isReducedMotion]), callers swap
 *   movement for a short fade using [MotionDurations.Fade] and skip
 *   translation/scale entirely. Animations must never block input:
 *   all motion here is presentation-only (graphicsLayer), so taps
 *   land immediately.
 */
object MotionDurations {
    /** Press feedback settle. */
    const val Press = 120

    /** Reduced-motion fade replacement for movement. */
    const val Fade = 150

    /** Small state changes (chips, icons). */
    const val Quick = 200

    /** Default transitions. */
    const val Standard = 300

    /** Screen-level emphasis (shared elements, hero moves). */
    const val Emphasis = 450

    /** Shimmer sweep. */
    const val Shimmer = 1400

    /** Delay between staggered first-load items. */
    const val StaggerStepMillis = 40

    /** Cap on total stagger delay so deep lists appear instantly. */
    const val StaggerMaxItems = 12
}

/** Spring specs, named by feel. */
object MotionSprings {

    /** Tight and responsive — press feedback, small state changes. */
    fun <T> snappy(): SpringAnimationSpec<T> = spring(
        dampingRatio = 0.8f,
        stiffness = Spring.StiffnessMedium
    )

    /** Slow and smooth — entrances, counters, large moves. */
    fun <T> gentle(): SpringAnimationSpec<T> = spring(
        dampingRatio = 0.9f,
        stiffness = Spring.StiffnessLow
    )

    /** Playful overshoot — sparing use (success states, hero). */
    fun <T> bouncy(): SpringAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/** Tween helpers paired with [MotionDurations]. */
object MotionTweens {
    fun <T> fade(): TweenSpec<T> = tween(durationMillis = MotionDurations.Fade)

    fun <T> quick(): TweenSpec<T> = tween(durationMillis = MotionDurations.Quick)

    fun <T> standard(): TweenSpec<T> =
        tween(durationMillis = MotionDurations.Standard)
}
