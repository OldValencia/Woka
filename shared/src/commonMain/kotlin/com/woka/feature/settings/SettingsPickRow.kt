package com.woka.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.woka.core.ui.components.SegmentedControl

/**
 * A choice between a few named values (`pick` in the prototype's settings): the label
 * on the left, a [SegmentedControl] [width] wide on the right. A test tag on
 * [modifier] tells rows with identical segments apart.
 */
@Composable
internal fun SettingsPickRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    width: Dp = 160.dp
) {
    SettingsRow(title = label, description = description, modifier = modifier) {
        Box(modifier = Modifier.width(width)) {
            SegmentedControl(options = options, selected = selected, onSelect = onSelect)
        }
    }
}
