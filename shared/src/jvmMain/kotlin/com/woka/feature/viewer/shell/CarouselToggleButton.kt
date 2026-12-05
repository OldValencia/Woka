package com.woka.feature.viewer.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.MediaItem
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource
import java.text.NumberFormat

private const val TOGGLE_LABEL = "Toggle Carousel"

/** Where the open file stands in the list the carousel draws: [index] counts from 0. */
@Immutable
data class CarouselPosition(val index: Int, val total: Int) {
    /** `3 of 1,204`, in the user's locale (`fileCountFormat` in the prototype). */
    fun label(): String {
        val format = NumberFormat.getIntegerInstance()
        return "${format.format(index + 1)} of ${format.format(total)}"
    }
}

/** The position of [currentId] in [items], or null while it cannot be found there. */
fun carouselPosition(currentId: String, items: List<MediaItem>): CarouselPosition? {
    val index = items.indexOfFirst { it.file.absolutePath == currentId }
    return if (index < 0) null else CarouselPosition(index, items.size)
}

/**
 * The carousel toggle, cycling Auto Hide → Always On → Hidden. Its tooltip and
 * accessible state carry the open file's place in the folder (R110-003), so the
 * position reads with the carousel hidden and adds no row under it.
 */
@Composable
fun ToggleCarouselButton(
    carouselMode: CarouselVisibility,
    onToggleCarousel: () -> Unit,
    position: CarouselPosition? = null
) {
    val positionLabel = position?.label()
    ViewerTooltip(if (positionLabel != null) "$TOGGLE_LABEL · $positionLabel" else TOGGLE_LABEL) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable { onToggleCarousel() }
                .semantics { if (positionLabel != null) stateDescription = positionLabel },
            contentAlignment = Alignment.Center
        ) {
            val tint = when (carouselMode) {
                CarouselVisibility.ALWAYS_ON -> Theme.colors.accentFolders
                else -> Theme.colors.textPrimary
            }
            Image(
                painter = painterResource(
                    when (carouselMode) {
                        CarouselVisibility.HIDDEN -> Icons.Static.EyeSlash
                        else -> Icons.Static.Eye
                    }
                ),
                contentDescription = TOGGLE_LABEL,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(tint)
            )
        }
    }
}
