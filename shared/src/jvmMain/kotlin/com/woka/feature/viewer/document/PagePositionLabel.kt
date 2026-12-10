package com.woka.feature.viewer.document

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

/** The label's tag, for tests. */
const val PAGE_POSITION_TAG = "pdf-position"

private val LABEL_SHAPE = RoundedCornerShape(10.dp)

/**
 * "Page n of N", glass, top-right of the stage (`.pdf-position`). It shows and hides with the
 * strip, which says the same thing in pictures.
 */
@Composable
internal fun PagePositionLabel(page: Int, pages: Int, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible, modifier.padding(16.dp), enter = fadeIn(), exit = fadeOut()) {
        BasicText(
            text = "Page $page of $pages",
            style = TextStyle(
                color = Theme.colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            modifier = Modifier
                .background(Theme.colors.glass, LABEL_SHAPE)
                .border(1.dp, Theme.colors.border, LABEL_SHAPE)
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .testTag(PAGE_POSITION_TAG)
        )
    }
}
