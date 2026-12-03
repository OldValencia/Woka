package com.woka.feature.settings

import androidx.compose.runtime.Composable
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
    SettingsSection("Fullscreen & picture-in-picture") {
        SettingsToggleRow(
            title = "Ambient fill in fullscreen",
            subtitle = "Fill the black bars around a video with colour from the picture.",
            checked = settings.ambientFill,
            onCheckedChange = { repo.setAmbientFill(it) }
        )
        SettingsToggleRow(
            title = "Keep picture-in-picture on top",
            subtitle = "Keep the floating window above other apps.",
            checked = settings.pipAlwaysOnTop,
            onCheckedChange = { repo.setPipAlwaysOnTop(it) }
        )
    }
}
