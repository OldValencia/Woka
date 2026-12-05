package com.woka.feature.viewer.video

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.painterResource

/** The ⚙ popover's pages (R110-003): a compact first page and three to drill into. */
internal enum class PlayerSettingsPage(val title: String) {
    Main("Settings"),
    Chapters("Chapters"),
    Sync("Sync"),
    Tracks("Tracks")
}

/** Test tags of the drill-in rows and the detail pages' Back. */
internal fun playerSettingsLinkTag(page: PlayerSettingsPage) = "player-settings-link-${page.name.lowercase()}"
internal const val PLAYER_SETTINGS_BACK_TAG = "player-settings-back"

/** A detail page's head (`.player-menu-header`): Back, the page's title, [trailing]. */
@Composable
internal fun PlayerMenuHeader(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MenuIconButton(Icons.Static.ChevronLeft, "Back", onBack, Modifier.testTag(PLAYER_SETTINGS_BACK_TAG))
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = Theme.viewer.onScrim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        )
        trailing()
    }
}

/** A row that opens [page] (`.player-settings-link`): its name, a chevron at the end. */
@Composable
internal fun PlayerSettingsLink(page: PlayerSettingsPage, onOpen: (PlayerSettingsPage) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (hovered) Theme.viewer.onScrimHover else Color.Transparent)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(interaction, indication = null, role = Role.Button) { onOpen(page) }
            .testTag(playerSettingsLinkTag(page))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(
            text = page.title,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = Theme.viewer.onScrim, fontSize = 12.sp)
        )
        Image(
            painter = painterResource(Icons.Static.ChevronRightMac),
            contentDescription = null,
            modifier = Modifier.size(13.dp),
            colorFilter = ColorFilter.tint(Theme.viewer.onScrimSecondary)
        )
    }
}

/** The rule between the first page's groups (`.transport-dropup hr`). */
@Composable
internal fun PlayerMenuDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .height(1.dp)
            .background(Theme.viewer.onScrimBorder)
    )
}
