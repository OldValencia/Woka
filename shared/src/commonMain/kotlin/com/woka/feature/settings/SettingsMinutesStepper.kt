package com.woka.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

/** Steps in five-minute increments, clamped to [5, 240]. */
private const val STEP = 5
private const val MIN_MINUTES = 5
private const val MAX_MINUTES = 240

/**
 * `− 20 min +`, compact at the right of its row (`.set-stepper`, R110-003). It was a
 * full-width bar under a hint of its own until the rows took their labels on the left.
 * Split out of `VideoPlayerSettingsPanel` (now [PlaybackSettingsPanel]) per the §2
 * file-size mandate.
 */
@Composable
internal fun MinutesStepper(minutes: Int, onChange: (Int) -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = Modifier.height(30.dp).clip(shape).border(1.dp, Theme.colors.border, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperGlyph("−", "Shorter") { onChange((minutes - STEP).coerceAtLeast(MIN_MINUTES)) }
        BasicText(
            text = "$minutes min",
            modifier = Modifier.width(52.dp),
            style = TextStyle(
                color = Theme.colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        )
        StepperGlyph("+", "Longer") { onChange((minutes + STEP).coerceAtMost(MAX_MINUTES)) }
    }
}

@Composable
private fun StepperGlyph(symbol: String, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(27.dp)
            .fillMaxHeight()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = label,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        BasicText(text = symbol, style = TextStyle(color = Theme.colors.textPrimary, fontSize = 15.sp))
    }
}
