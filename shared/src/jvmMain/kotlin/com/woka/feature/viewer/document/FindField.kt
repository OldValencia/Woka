package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import com.woka.feature.viewer.shell.MediaViewerState
import org.jetbrains.compose.resources.painterResource

private val FIELD_SHAPE = RoundedCornerShape(8.dp)

/** `.pdf-find-field`: the magnifier and the field on the hover's wash, 28 dp high. */
@Composable
internal fun FindField(
    value: TextFieldValue,
    focus: FocusRequester,
    state: MediaViewerState,
    find: DocumentFind,
    onChange: (TextFieldValue) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .height(28.dp)
            .background(Theme.colors.surfaceHover, FIELD_SHAPE)
            .padding(horizontal = 8.dp)
    ) {
        Image(
            painter = painterResource(Icons.Static.Search),
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            colorFilter = ColorFilter.tint(Theme.colors.textSecondary)
        )
        val style = TextStyle(Theme.colors.textPrimary, 13.sp)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Theme.colors.accent),
            modifier = Modifier
                .width(170.dp)
                .focusRequester(focus)
                .onFocusChanged { state.typing = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Enter, Key.NumPadEnter -> if (event.isShiftPressed) find.previous() else find.next()
                        Key.Escape -> state.finding = false
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }
                .testTag(PDF_FIND_FIELD_TAG),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.text.isEmpty()) BasicText("Find in this PDF", style = style.copy(color = Theme.colors.textTertiary))
                    inner()
                }
            }
        )
    }
}
