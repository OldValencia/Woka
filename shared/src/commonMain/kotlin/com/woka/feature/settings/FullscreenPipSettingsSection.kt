package com.woka.feature.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings

/**
 * `Fullscreen & PiP`: the two switches that act only outside the main window. It was
 * `AmbientSettingsSection`, ambient fill alone, split from `VideoPlayerSettingsPanel`
 * under the §2 size mandate; Always on Top joined it from the one-switch `PiP` panel
 * when `Media Viewer`, `Video Player` and `PiP` became one `Viewer` category (RD-701).
 *
 * Each is also offered where it is wanted in the moment — ambient fill in the player's
 * ⚙ popover, Always on Top on the PiP window's right-click menu — one global flag with
 * two entry points, the way Repeat, Shuffle and Playback Speed already work (§6). This
 * is where they are found when no film is up.
 */
@Composable
fun FullscreenPipSettingsSection(settings: WokaSettings, repo: SettingsRepository) {
    SectionLabel("Fullscreen & PiP")
    Spacer(modifier = Modifier.height(10.dp))
    SettingsToggleRow(
        title = "Ambient fill",
        subtitle = "Fill the black bars beside a fullscreen video with a soft glow " +
            "taken from the picture",
        checked = settings.ambientFill,
        onCheckedChange = { repo.setAmbientFill(it) }
    )
    Spacer(modifier = Modifier.height(12.dp))
    SettingsToggleRow(
        title = "Always on Top",
        subtitle = "Keep the picture-in-picture window above other apps. " +
            "Not applied while it fills the screen",
        checked = settings.pipAlwaysOnTop,
        onCheckedChange = { repo.setPipAlwaysOnTop(it) }
    )
}
