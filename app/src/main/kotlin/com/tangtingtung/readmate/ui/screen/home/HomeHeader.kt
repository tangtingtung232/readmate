package com.tangtingtung.readmate.ui.screen.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.HomeCounts
import com.tangtingtung.readmate.ui.theme.ACCENT_BOOK_ALPHA
import com.tangtingtung.readmate.ui.theme.AccentBookColor
import com.tangtingtung.readmate.ui.theme.HeaderColors
import com.tangtingtung.readmate.ui.theme.PillCornerRadius
import com.tangtingtung.readmate.ui.theme.SPINE_ALPHA_DARK
import com.tangtingtung.readmate.ui.theme.SPINE_ALPHA_LIGHT

/**
 * Home screen header with Deep Navy background, the ReadMate wordmark, a
 * [BookSpineSilhouette] Canvas on the right, the Total/Reading/Finished summary
 * row, and the frosted search bar straddling the lower edge.
 *
 * Colors come from [HeaderColors]. Silhouette alphas come from [SPINE_ALPHA_LIGHT],
 * [SPINE_ALPHA_DARK], and [ACCENT_BOOK_ALPHA]. No gradient, image, glow, or blob
 * is used anywhere in this composable.
 *
 * Requirements: 23.1, 23.2, 23.3, 23.4, 23.5, 23.6, 23.7, 23.8, 23.9, 27.4, 27.5
 */
@Composable
fun HomeHeader(
    counts: HomeCounts,
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = HeaderColors.background(isDark)
    val textColor = HeaderColors.text(isDark)
    val labelColor = HeaderColors.label(isDark)

    // The header body sits above the search bar. The search bar is offset upward
    // by half its own height so it straddles the lower edge of the header.
    val searchBarHeight = 56.dp
    val overlapOffset = searchBarHeight / 2

    Box(
        modifier = modifier.fillMaxWidth(),
    ) {
        // ── Solid Deep Navy background panel ─────────────────────────────────
        // Extends to cover the top half of the search bar's overlap area.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = overlapOffset)
                .background(bgColor),
        ) {
            // BookSpineSilhouette on the right third (Req 23.3)
            BookSpineSilhouette(
                isDark = isDark,
                textColor = textColor,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxWidth(0.38f)
                    .height(140.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // ── Wordmark (Req 23.2) ───────────────────────────────────────
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = textColor,
                )

                // ── Summary row (Req 23.4, 23.7) ──────────────────────────────
                // Three equal-weight columns without Card or Surface wrapping.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    HeaderStat(
                        value = counts.total.toString(),
                        label = stringResource(R.string.summary_total),
                        textColor = textColor,
                        labelColor = labelColor,
                        modifier = Modifier.weight(1f),
                    )
                    HeaderStat(
                        value = counts.reading.toString(),
                        label = stringResource(R.string.summary_reading),
                        textColor = textColor,
                        labelColor = labelColor,
                        modifier = Modifier.weight(1f),
                    )
                    HeaderStat(
                        value = counts.finished.toString(),
                        label = stringResource(R.string.status_finished),
                        textColor = textColor,
                        labelColor = labelColor,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ── Frosted search bar straddling the lower edge (Req 23.5, 27.5) ────
        // Offset upward by half its own height so the bar crosses the boundary
        // between the navy header and the content below.
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(PillCornerRadius),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .offset(y = overlapOffset),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.action_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(PillCornerRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                ),
                textStyle = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(searchBarHeight),
            )
        }
    }
}

// ── Summary stat column ───────────────────────────────────────────────────────

/**
 * A single header stat: a large number in [textColor] and a small label in [labelColor].
 * No Card or Surface wrapping (Req 23.4).
 */
@Composable
private fun HeaderStat(
    value: String,
    label: String,
    textColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = textColor,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
        )
    }
}

// ── Book-spine Silhouette Canvas ──────────────────────────────────────────────

/**
 * Canvas composable that draws 5 to 7 upright rounded-rectangle book spines of
 * varying height in the header text color at [SPINE_ALPHA_LIGHT] or
 * [SPINE_ALPHA_DARK], plus exactly one Sky Blue ([AccentBookColor]) book rotated
 * -12 degrees at [ACCENT_BOOK_ALPHA].
 *
 * Rules:
 * - Flat fills only — no gradient, shadow, or blur (Req 23.6).
 * - Spines drawn in [textColor] at the theme-appropriate alpha (Req 23.9).
 * - One tilted book in [AccentBookColor] at [ACCENT_BOOK_ALPHA] (Req 23.3, 23.9).
 *
 * Requirements: 23.3, 23.6, 23.9
 */
@Composable
fun BookSpineSilhouette(
    isDark: Boolean,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    val spineAlpha = if (isDark) SPINE_ALPHA_DARK else SPINE_ALPHA_LIGHT

    Canvas(modifier = modifier.fillMaxSize()) {
        drawSpines(textColor, spineAlpha)
        drawAccentBook(AccentBookColor, ACCENT_BOOK_ALPHA)
    }
}

// ── DrawScope helpers (private) ────────────────────────────────────────────────

/**
 * Draws 6 upright rounded-rectangle spines of varying height and width,
 * arranged from left to right across the canvas.
 */
private fun DrawScope.drawSpines(
    color: Color,
    alpha: Float,
) {
    val canvasW = size.width
    val canvasH = size.height

    // Six spine definitions: (fractional x-center, fractional width, fractional height).
    // Heights vary so the silhouette feels like a real shelf.
    val spines = listOf(
        Triple(0.07f, 0.09f, 0.70f),
        Triple(0.20f, 0.12f, 0.90f),
        Triple(0.33f, 0.08f, 0.60f),
        Triple(0.44f, 0.11f, 0.80f),
        Triple(0.57f, 0.09f, 0.95f),
        Triple(0.70f, 0.13f, 0.72f),
    )

    val cornerRadius = CornerRadius(4.dp.toPx())
    val baseY = canvasH // spines sit on the bottom

    for ((xFrac, wFrac, hFrac) in spines) {
        val w = canvasW * wFrac
        val h = canvasH * hFrac
        val x = canvasW * xFrac - w / 2f
        val y = baseY - h

        drawRoundRect(
            color = color,
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = cornerRadius,
            alpha = alpha,
        )
    }
}

/**
 * Draws the single Sky Blue accent book, rotated -12 degrees around its center,
 * positioned on the right side of the silhouette area.
 *
 * Uses [withTransform] with a [rotate] so the rotation is a pure matrix transform
 * and no gradient/blur/shadow is applied.
 */
private fun DrawScope.drawAccentBook(
    color: Color,
    alpha: Float,
) {
    val canvasW = size.width
    val canvasH = size.height

    // Accent book is taller and slightly wider than the upright spines.
    val w = canvasW * 0.14f
    val h = canvasH * 0.85f
    // Positioned near the right edge, slightly inset.
    val cx = canvasW * 0.88f
    val cy = canvasH * 0.52f

    // Rotate -12 degrees around the book's center, then draw.
    withTransform(
        transformBlock = {
            rotate(degrees = -12f, pivot = Offset(cx, cy))
        },
    ) {
        drawRoundRect(
            color = color,
            topLeft = Offset(cx - w / 2f, cy - h / 2f),
            size = Size(w, h),
            cornerRadius = CornerRadius(4.dp.toPx()),
            alpha = alpha,
        )
    }
}
