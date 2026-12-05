package com.woka.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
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
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings
import com.woka.core.ui.icons.Icons
import com.woka.core.ui.theme.Theme
import org.jetbrains.compose.resources.DrawableResource

/** The category list in order (`settings.js` `SETTINGS`): Playback after Viewer, a file is viewed then played. */
private val CATEGORIES: List<Pair<String, DrawableResource>> = listOf(
    "Appearance" to Icons.Static.Image,
    "Library" to Icons.Static.Folder,
    "Viewer" to Icons.Static.Eye,
    "Playback" to Icons.Static.Play,
    "Editor" to Icons.Static.Editor,
    "OS Integration" to Icons.Static.Settings,
    "About" to Icons.Static.InfoCircle
)

/**
 * The settings card itself (`.set-card`, R110-003): a fixed header, the categories
 * on a well at the left, and the selected panel on the right under its name — the
 * panel scrolls by itself, the header and the categories stay. Split out of
 * [SettingsOverlay] per the §2 file-size mandate, which keeps the scrim and the
 * open/close animation in that file and the contents here.
 *
 * [selectedCategory] stays owned by [SettingsOverlay]: held here it would live
 * only as long as the card is composed, so reopening Settings would always land
 * back on the first category instead of where the user left off.
 */
@Composable
internal fun SettingsOverlayContent(
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onClose: () -> Unit,
    settings: WokaSettings,
    repo: SettingsRepository
) {
    val line = Theme.colors.border
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().hairlineBelow(line).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicText(
                text = "Settings",
                style = TextStyle(color = Theme.colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            )
            Spacer(Modifier.weight(1f))
            CloseIconButton(onClick = onClose)
        }
        Row(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .width(166.dp)
                    .fillMaxHeight()
                    .background(Theme.colors.surface)
                    .hairlineEnd(line)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CATEGORIES.forEach { (name, icon) ->
                    SidebarItem(text = name, icon = icon, isSelected = selectedCategory == name) { onSelectCategory(name) }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = selectedCategory,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "CategoryTransition"
                ) { category ->
                    Column(modifier = Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = 18.dp)) {
                        SettingsPanelTitle(category)
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            SettingsCategoryPanel(category, settings, repo)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryPanel(category: String, settings: WokaSettings, repo: SettingsRepository) {
    when (category) {
        "Appearance" -> AppearanceSettingsPanel(settings, repo)
        "Library" -> LibrarySettingsPanel(settings, repo)
        "Viewer" -> ViewerSettingsPanel(settings, repo)
        "Playback" -> PlaybackSettingsPanel(settings, repo)
        // `expect`/`actual`: the tool registry is `jvmMain` and this file is not.
        "Editor" -> EditorSettingsPanel()
        "OS Integration" -> OsIntegrationSettingsPanel(settings, repo)
        "About" -> AboutSettingsPanel()
    }
}

/** A 1 dp rule along the end edge — the category well's border (`.set-categories`). */
private fun Modifier.hairlineEnd(color: Color): Modifier = drawBehind {
    val x = size.width - 0.5.dp.toPx()
    drawLine(color, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
}
