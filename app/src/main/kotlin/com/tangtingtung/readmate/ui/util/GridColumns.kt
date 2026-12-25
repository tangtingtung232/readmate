package com.tangtingtung.readmate.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Returns the number of grid columns appropriate for the current window width.
 *
 * Rules (Req 18.8):
 *  - Phone width (< 600 dp) -> 2 columns
 *  - Medium width (600-839 dp, large phone / small tablet landscape) -> 3 columns
 *  - Expanded width (>= 840 dp, tablet landscape) -> 4 columns
 */
@Composable
fun rememberGridColumnCount(): Int {
    val widthDp = LocalConfiguration.current.screenWidthDp
    return when {
        widthDp >= 840 -> 4
        widthDp >= 600 -> 3
        else -> 2
    }
}
