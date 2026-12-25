package com.tangtingtung.readmate.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

// ── Named corner radii ────────────────────────────────────────────────────────

/** 12 dp — card surfaces and the detail-screen image (Req 27.1, v1.1). */
val CardCornerRadius = 12.dp

/** 14 dp — primary and secondary buttons. */
val ButtonCornerRadius = 14.dp

/** 50 dp — pill/chip shape (fully rounded regardless of height). */
val PillCornerRadius = 50.dp

/**
 * Hairline Border — a 1 dp [BorderStroke] in the theme's `outlineVariant`
 * color, drawn around cards and chips (Req 27.2).
 *
 * Provided as a composable helper so it always resolves the outline-variant
 * color of the active theme.
 */
@Composable
fun HairlineBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)

// ── Material 3 Shapes object ──────────────────────────────────────────────────
//
// Material 3 shape roles used in ReadMate:
//   extraSmall → chips                      → pill (fully rounded, Req 27.3)
//   small      → chips / small components    → pill (search bar + chips only)
//   medium     → cards (Card default shape) → 12 dp
//   large      → large cards / FAB           → 12 dp
//   extraLarge → bottom sheets / dialogs     → 12 dp (dialogs are never pills)
//
// The pill shape stays reserved for the search bar and the filter and
// category chips; cards and dialogs use the 12 dp card radius.
val ReadMateShapes = Shapes(
    extraSmall = RoundedCornerShape(PillCornerRadius),      // pill chips
    small      = RoundedCornerShape(PillCornerRadius),      // pill chips (small variant)
    medium     = RoundedCornerShape(CardCornerRadius),       // cards (Card default shape)
    large      = RoundedCornerShape(CardCornerRadius),       // large cards
    extraLarge = RoundedCornerShape(CardCornerRadius),       // bottom sheets / dialogs
)
