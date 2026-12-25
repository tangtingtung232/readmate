package com.tangtingtung.readmate.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tangtingtung.readmate.R
import com.tangtingtung.readmate.domain.CATEGORY_ICON_MAP
import com.tangtingtung.readmate.domain.CategoryIconKeys
import com.tangtingtung.readmate.domain.CategoryDelete
import com.tangtingtung.readmate.domain.TitleDisplay
import com.tangtingtung.readmate.domain.model.Category
import com.tangtingtung.readmate.ui.theme.HairlineBorder
import com.tangtingtung.readmate.ui.theme.PillCornerRadius
import com.tangtingtung.readmate.ui.util.categoryDisplayName

/**
 * Visual constants and pure visibility logic for [CategoryChip].
 *
 * Keeping these values in a testable object allows unit tests to assert the
 * exact constant values without an Android runtime.
 *
 * Requirements: 36.2, 36.3, 36.4, 36.7
 */
object CategoryChipStyle {
    /** Side length of the category icon shown inside the chip, in dp. (Req 36.2) */
    const val ICON_SIZE_DP: Int = 20

    /** Minimum touch-target height for the chip, in dp. (Req 36.4) */
    const val MIN_TOUCH_HEIGHT_DP: Int = 48

    /** Maximum label width cap applied via [Modifier.widthIn], in dp. (Req 36.3) */
    const val MAX_LABEL_WIDTH_DP: Int = 160

    /** Number of text lines the chip label is clamped to. (Req 36.3) */
    const val LABEL_MAX_LINES: Int = 1

    /**
     * Returns `true` when the chip for [category] should be shown in the
     * category chip row, given [fileCount] entries in that category and the
     * [uncategorizedId] of the reserved Uncategorized row.
     *
     * - Uncategorized chip is shown only when it holds at least one file. (Req 36.7)
     * - User-created category chips are always shown regardless of count.  (Req 36.1)
     */
    fun shouldShowChip(category: Category, fileCount: Int, uncategorizedId: Long): Boolean =
        CategoryDelete.isUserManaged(category.id, uncategorizedId) || fileCount > 0
}

/**
 * A pill-shaped chip that shows a category's small icon (20 dp) to the left of
 * the Displayed Name. Tapping the chip navigates to that category's contents page.
 *
 * Visual rules (Requirements 36.2, 36.3, 36.4, 36.5, 27.2, 27.3):
 *  - Filled, rounded-pill shape (50 dp corner radius via [PillCornerRadius]).
 *  - Solid [MaterialTheme.colorScheme.surface] container.
 *  - Hairline Border: 1 dp [MaterialTheme.colorScheme.outlineVariant].
 *  - Minimum touch target height: 48 dp (via [Modifier.heightIn]).
 *  - Icon: 20 dp, from [CATEGORY_ICON_MAP] keyed by [Category.iconKey]; falls
 *    back to [CategoryIconKeys.UNCATEGORIZED] when the key is not in the map.
 *  - Displayed Name: single line, [TextOverflow.Ellipsis],
 *    [Modifier.widthIn] max [CategoryChipStyle.MAX_LABEL_WIDTH_DP] dp cap so a
 *    long name never stretches the row.
 *  - [TitleDisplay.titleForCard] applied for display-only hyphen handling.
 *
 * Requirements: 36.1, 36.2, 36.3, 36.4, 36.5, 36.6
 */
@Composable
fun CategoryChip(
    category:        Category,
    onCategoryClick: (Category) -> Unit,
    modifier:        Modifier = Modifier,
) {
    val iconRes = CATEGORY_ICON_MAP[category.iconKey]
        ?: CATEGORY_ICON_MAP[CategoryIconKeys.UNCATEGORIZED]
        ?: R.drawable.cat_uncategorized

    val displayedName = categoryDisplayName(category)

    SuggestionChip(
        onClick = { onCategoryClick(category) },
        label = {
            Text(
                text     = TitleDisplay.titleForCard(displayedName),
                maxLines = CategoryChipStyle.LABEL_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = CategoryChipStyle.MAX_LABEL_WIDTH_DP.dp),
                style    = MaterialTheme.typography.labelMedium,
            )
        },
        icon = {
            Image(
                painter            = painterResource(iconRes),
                contentDescription = null,
                modifier           = Modifier.size(CategoryChipStyle.ICON_SIZE_DP.dp),
            )
        },
        shape = RoundedCornerShape(PillCornerRadius),
        colors = SuggestionChipDefaults.suggestionChipColors(
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor     = MaterialTheme.colorScheme.onSurface,
            iconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = HairlineBorder(),
        modifier = modifier.heightIn(min = CategoryChipStyle.MIN_TOUCH_HEIGHT_DP.dp),
    )
}
