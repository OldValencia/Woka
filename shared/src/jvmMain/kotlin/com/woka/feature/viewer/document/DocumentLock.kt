package com.woka.feature.viewer.document

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource

/** The form's parts, tagged for tests. */
const val PDF_LOCK_TAG = "pdf-lock"
const val PDF_PASSWORD_TAG = "pdf-password"
const val PDF_OPEN_TAG = "pdf-open"
const val PDF_LOCK_ERROR_TAG = "pdf-lock-error"

/** The mockup's error under the field (`#viewer/pdf-wrong`). */
const val WRONG_PASSWORD = "That password is not right. Try again."

private val CARD_SHAPE = RoundedCornerShape(14.dp)

/**
 * A protected PDF's form in the stage's place (R111-102, `#viewer/tax`, `pdf.css` `.pdf-lock`): the
 * lock, `“name” is protected`, the password field and Open. [wrong] draws the field red and says so
 * under it, keeping the text to correct; the next keystroke clears it through [onEdit]. Enter opens,
 * as Open does. [onTyping] reports the field's focus, so the viewer's keys stand aside.
 */
@Composable
internal fun DocumentLock(
    name: String,
    wrong: Boolean,
    onOpen: (String) -> Unit,
    onEdit: () -> Unit,
    onTyping: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var password by remember(name) { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(name) { focus.requestFocus() }
    val open = { if (password.isNotEmpty()) onOpen(password) }
    Column(
        modifier = modifier
            .width(340.dp)
            .clip(CARD_SHAPE)
            .background(Theme.colors.surfaceElevated)
            .border(1.dp, Theme.colors.border, CARD_SHAPE)
            .testTag(PDF_LOCK_TAG)
            .padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Theme.colors.accentSoft), Alignment.Center) {
            Image(
                painter = painterResource(Icons.Static.Lock),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(Theme.colors.accent)
            )
        }
        Spacer(Modifier.height(14.dp))
        BasicText(
            "“$name” is protected",
            style = TextStyle(Theme.colors.textPrimary, 15.sp, FontWeight.SemiBold, textAlign = TextAlign.Center)
        )
        Spacer(Modifier.height(6.dp))
        BasicText("Enter its password to open it.", style = TextStyle(Theme.colors.textSecondary, 13.sp))
        Spacer(Modifier.height(16.dp))
        PasswordField(password, wrong, focus, onTyping, onEnter = open) {
            password = it
            onEdit()
        }
        if (wrong) {
            BasicText(
                WRONG_PASSWORD,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag(PDF_LOCK_ERROR_TAG),
                style = TextStyle(Theme.colors.danger, 12.sp)
            )
        }
        Spacer(Modifier.height(18.dp))
        OpenButton(enabled = password.isNotEmpty(), onClick = open)
    }
}
