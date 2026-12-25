package com.tangtingtung.readmate.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A narrow 4 dp vertical strip placed on the left edge of a File Entry card,
 * resembling a book spine (Requirement 26.2, v1.1).
 *
 * Color rules:
 *  - User-managed categories: the category's curated swatch color.
 *  - Uncategorized: [MaterialTheme.colorScheme.outline].
 *
 * Place it at [Alignment.Start] inside a [Box] or [Row] that fills the card's
 * height. The containing card's shape clips the top-left and bottom-left corners
 * so the ribbon's corners match the 12 dp card radius automatically.
 *
 * Requirements: 26.2, 27.1
 */
@Composable
fun SpineRibbon(
    color:    Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(4.dp)
            .fillMaxHeight()
            .background(color),
    )
}

/**
 * Returns the swatch color for a category's [colorSwatch] index, or the theme
 * [MaterialTheme.colorScheme.outline] color when [isUncategorized] is true.
 *
 * This is used to colour the [SpineRibbon] on every File Entry card.
 *
 * Requirements: 26.2
 */
@Composable
fun spineRibbonColor(
    swatchColor:    Color,
    isUncategorized: Boolean,
): Color = if (isUncategorized) MaterialTheme.colorScheme.outline else swatchColor
