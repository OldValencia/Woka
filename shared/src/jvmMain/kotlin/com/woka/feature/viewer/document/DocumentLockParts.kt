package com.woka.feature.viewer.document

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.theme.Theme

private val FIELD_SHAPE = RoundedCornerShape(8.dp)
private val BUTTON_SHAPE = RoundedCornerShape(18.dp)

/** `.pdf-password`: 36 dp, radius 8, on `background`; `accent` when focused, `danger` when wrong. */
@Composable
internal fun PasswordField(
    value: String,
    wrong: Boolean,
    focus: FocusRequester,
    onTyping: (Boolean) -> Unit,
    onEnter: () -> Unit,
    onChange: (String) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val edge = when {
        wrong -> Theme.colors.danger
        focused -> Theme.colors.accent
        else -> Theme.colors.border
    }
    // `box-shadow: 0 0 0 3px`: a ring outside the field, which moves nothing around it.
    val ring = when {
        wrong -> Theme.colors.dangerSoft
        focused -> Theme.colors.accentSoft
        else -> null
    }
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = TextStyle(Theme.colors.textPrimary, 14.sp),
        cursorBrush = SolidColor(Theme.colors.accent),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focus)
            .onFocusChanged {
                focused = it.isFocused
                onTyping(it.isFocused)
            }
            .onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                if (enter && event.type == KeyEventType.KeyDown) onEnter()
                enter
            }
            .testTag(PDF_PASSWORD_TAG),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .height(36.dp)
                    .drawBehind { ring?.let { drawRing(it) } }
                    .clip(FIELD_SHAPE)
                    .background(Theme.colors.background)
                    .border(1.dp, edge, FIELD_SHAPE)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) BasicText("Password", style = TextStyle(Theme.colors.textSecondary, 14.sp))
                inner()
            }
        }
    )
}

/** [color]'s 3 dp ring round the field's 8 dp corners, drawn outside its bounds. */
private fun DrawScope.drawRing(color: Color) {
    val width = 3.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(-width / 2, -width / 2),
        size = Size(size.width + width, size.height + width),
        cornerRadius = CornerRadius(8.dp.toPx() + width / 2),
        style = Stroke(width)
    )
}

/** `.pdf-lock .primary`: the whole width, radius 18, `accent`; `border` while there is nothing to try. */
@Composable
internal fun OpenButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(BUTTON_SHAPE)
            .background(if (enabled) Theme.colors.accent else Theme.colors.border)
            .pointerHoverIcon(if (enabled) PointerIcon.Hand else PointerIcon.Default)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag(PDF_OPEN_TAG)
    ) {
        BasicText("Open", style = TextStyle(Theme.colors.onAccent, 14.sp, FontWeight.SemiBold))
    }
}
