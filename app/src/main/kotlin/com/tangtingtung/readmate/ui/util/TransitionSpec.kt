package com.tangtingtung.readmate.ui.util

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import android.view.animation.AnimationUtils

/**
 * Checks whether the user has requested reduced motion via the system accessibility setting
 * (android.provider.Settings.Global.TRANSITION_ANIMATION_SCALE == 0).
 *
 * When reduced motion is active, all navigation transitions are instant (0 ms).
 * Otherwise transitions run at [DURATION_MS] (Req 18.10).
 *
 * Requirements: 18.10
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.TRANSITION_ANIMATION_SCALE,
        1f,
    )
    return scale == 0f
}

/**
 * Duration in milliseconds for tab-switch and detail-open transitions.
 *
 * Range locked to 150–200 ms (Req 18.10).
 */
const val DURATION_MS = 180

/**
 * Returns an [EnterTransition] that fades in over [DURATION_MS] ms, or instantly
 * when reduced motion is active.
 */
@Composable
fun enterFade(): EnterTransition {
    val reduced = rememberReducedMotion()
    return if (reduced) EnterTransition.None
    else fadeIn(animationSpec = tween(DURATION_MS))
}

/**
 * Returns an [ExitTransition] that fades out over [DURATION_MS] ms, or instantly
 * when reduced motion is active.
 */
@Composable
fun exitFade(): ExitTransition {
    val reduced = rememberReducedMotion()
    return if (reduced) ExitTransition.None
    else fadeOut(animationSpec = tween(DURATION_MS))
}
