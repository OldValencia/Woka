package com.woka.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.dp
import com.woka.core.ui.theme.Theme
import com.woka.core.ui.components.SliderSwitch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * A title, a subtitle and a switch — the row every settings panel is built from,
 * flat between hairlines since R110-003 ([SettingsRow], `.set-row`).
 *
 * [icon] is last and defaults to null because exactly one caller wants it: the
 * editor's tool list (ME-115), where the row carries the same glyph the tool's rail
 * button draws, so the switch and the button it governs are recognisably the same
 * thing. Null leaves the row laid out exactly as it was.
 */
@Composable
fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: DrawableResource? = null
) {
    SettingsRow(
        title = title,
        description = subtitle,
        leading = icon?.let { glyph ->
            {
                // 16.dp and tinted `textSecondary`, exactly as `SidebarItem` draws its
                // own: the two are read one above the other on the same card.
                Image(
                    painter = painterResource(glyph),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(Theme.colors.textSecondary),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    ) {
        SliderSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
