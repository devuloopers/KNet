package com.devuloopers.knet.ui.core.foundation.motion

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Immutable

/**
 * Immutable motion duration and easing curve tokens.
 */
@Immutable
data class Motion(
    val animationsEnabled: Boolean = true,
    val durationInstant: Int = 0,
    val durationFast: Int = 100,
    val durationNormal: Int = 150,
    val durationSlow: Int = 250,
    val durationFeedback: Int = 2_000,
    val easingStandard: Easing = FastOutSlowInEasing,
    val easingLinear: Easing = LinearEasing,
    /** One second of completion feedback for inline actions that can be repeated immediately. */
    val durationConfirmation: Int = 1_000,
)

/**
 * Default Motion instance.
 */
val KNetMotion: Motion = Motion()
