package com.woka.feature.viewer.document

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.feature.viewer.shell.ViewerTooltip
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The presentation's controls and their buttons, for tests. */
const val PDF_PRESENT_BAR_TAG = "pdf-present-bar"
const val PDF_PRESENT_PREVIOUS_TAG = "pdf-present-previous"
const val PDF_PRESENT_NEXT_TAG = "pdf-present-next"
const val PDF_PRESENT_EXIT_TAG = "pdf-present-exit"

private val BAR_SHAPE = RoundedCornerShape(12.dp)
private val EXIT_SHAPE = RoundedCornerShape(8.dp)
/** `.pdf-present-bar`: rgba(44, 44, 46, .9) with a white edge at 12 %. */
private val BAR_FILL = Color(0xE62C2C2E)
private val BAR_EDGE = Color.White.copy(alpha = 0.12f)

/**
 * The presentation's controls (`.pdf-present-bar`, R111-133): ‹, "4 / 24", ›, the zoom pill (1.1.2),
 * a divider and Exit.
 * ‹ is dim on the first page and › on the last. Faded out and gone while not [visible]; [onHeld]
 * says whether the pointer is on them.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PresentationBar(
    page: Int,
    count: Int,
    visible: Boolean,
    onPage: (Int) -> Unit,
    onExit: () -> Unit,
    onHeld: (Boolean) -> Unit,
    zoom: PresentationZoom,
    modifier: Modifier = Modifier
) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(300))
    if (shown == 0f) return
    Row(
        modifier = modifier
            .alpha(shown)
            .clip(BAR_SHAPE)
            .background(BAR_FILL)
            .border(1.dp, BAR_EDGE, BAR_SHAPE)
            .onPointerEvent(PointerEventType.Enter) { onHeld(true) }
            .onPointerEvent(PointerEventType.Exit) { onHeld(false) }
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(PDF_PRESENT_BAR_TAG),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BarArrow(Icons.Static.ChevronLeft, "Previous page", page > 0, PDF_PRESENT_PREVIOUS_TAG) { onPage(page - 1) }
        BasicText(
            text = "${page + 1} / $count",
            modifier = Modifier.widthIn(min = 64.dp),
            style = TextStyle(color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center, fontFeatureSettings = "tnum")
        )
        BarArrow(Icons.Static.ChevronRightMac, "Next page", page < count - 1, PDF_PRESENT_NEXT_TAG) { onPage(page + 1) }
        PresentationZoomPill(zoom)
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(18.dp).background(Color.White.copy(alpha = 0.2f)))
        ViewerTooltip("Exit presentation (Esc)") {
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(EXIT_SHAPE)
                    .background(Color.White.copy(alpha = 0.12f))
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(onClick = onExit)
                    .padding(start = 9.dp, end = 12.dp)
                    .testTag(PDF_PRESENT_EXIT_TAG),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BarIcon(Icons.Static.Close, 12)
                BasicText("Exit", style = TextStyle(color = Color.White, fontSize = 13.sp))
            }
        }
    }
}

@Composable
private fun BarArrow(icon: DrawableResource, title: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(EXIT_SHAPE)
            .alpha(if (enabled) 1f else 0.35f)
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        BarIcon(icon, 16, title)
    }
}

@Composable
private fun BarIcon(icon: DrawableResource, side: Int, title: String? = null) {
    Image(
        painter = painterResource(icon),
        contentDescription = title,
        modifier = Modifier.size(side.dp),
        colorFilter = ColorFilter.tint(Color.White)
    )
}
