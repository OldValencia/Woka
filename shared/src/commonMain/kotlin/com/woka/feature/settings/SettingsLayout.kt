package com.woka.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

/**
 * The building blocks of a settings panel since R110-003, as the prototype draws
 * them (`#library/settings`): a heading over a hairline (`.set-section > h3`), then
 * flat rows divided by hairlines (`.set-row`) — the label and its description on
 * the left, the control on the right.
 */
@Composable
internal fun SettingsPanelTitle(text: String) {
    BasicText(
        text = text,
        modifier = Modifier.padding(bottom = 18.dp),
        style = TextStyle(color = Theme.colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    )
}

/** A titled group of rows, 20 dp above the next one (`.set-section`). */
@Composable
internal fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val line = Theme.colors.border
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        BasicText(
            text = title,
            modifier = Modifier.fillMaxWidth().hairlineBelow(line).padding(bottom = 7.dp),
            style = sectionTitleStyle()
        )
        Spacer(modifier = Modifier.height(4.dp))
        content()
    }
}

/**
 * One setting: [title] with an optional [description] under it, and [control] at
 * the right edge. A description only where it says something the title does not.
 */
@Composable
internal fun SettingsRow(
    title: String,
    description: String? = null,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    control: @Composable () -> Unit
) {
    val line = Theme.colors.border
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .hairlineBelow(line)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        leading?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            BasicText(
                text = title,
                style = TextStyle(color = Theme.colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            )
            description?.let {
                BasicText(text = it, style = TextStyle(color = Theme.colors.textSecondary, fontSize = 12.sp))
            }
        }
        control()
    }
}

@Composable
internal fun sectionTitleStyle(color: Color = Theme.colors.textSecondary) =
    TextStyle(color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

/** A 1 dp rule along the bottom edge, drawn inside the bounds. */
internal fun Modifier.hairlineBelow(color: Color): Modifier = drawBehind {
    val y = size.height - 0.5.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}

/** A 1 dp rule along the top edge, drawn inside the bounds. */
internal fun Modifier.hairlineAbove(color: Color): Modifier = drawBehind {
    val y = 0.5.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}
