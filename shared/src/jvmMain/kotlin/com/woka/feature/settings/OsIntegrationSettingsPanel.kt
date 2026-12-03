package com.woka.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.woka.core.data.ALL_SUPPORTED_MEDIA_EXTENSIONS
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings
import com.woka.core.system.FolderContextMenu
import com.woka.core.system.WindowsFileAssociations
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/**
 * Operating system integration settings panel: the file associations and Explorer's
 * folder context menu, together under `Windows Explorer` (R110-003). The system media
 * keys switch is under Playback, beside the player it controls.
 */
@Composable
actual fun OsIntegrationSettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        val isWindows = remember { FolderContextMenu.isSupported() }
        var isContextMenuRegistered by remember { mutableStateOf(FolderContextMenu.isRegistered()) }
        var isAssociating by remember { mutableStateOf(false) }
        var assocStatus by remember { mutableStateOf<String?>(null) }
        val coroutineScope = rememberCoroutineScope()

        SettingsSection("Windows Explorer") {
            SettingsActionRow(
                title = "Default Media App",
                subtitle = if (isWindows) {
                    "Associate supported media formats with Woka."
                } else {
                    "Available on Windows only"
                },
                buttonText = if (isAssociating) "Associating…" else "Associate Formats",
                enabled = isWindows && !isAssociating,
                statusMessage = assocStatus,
                onClick = {
                    isAssociating = true
                    coroutineScope.launch {
                        val success = withContext(Dispatchers.IO) { WindowsFileAssociations.register() }
                        assocStatus = if (success) {
                            "Registered ${ALL_SUPPORTED_MEDIA_EXTENSIONS.size} formats. Set Woka as default in Windows › Default apps."
                        } else {
                            "Could not register file associations."
                        }
                        isAssociating = false
                        delay(4000.milliseconds)
                        assocStatus = null
                    }
                }
            )

            SettingsToggleRow(
                title = "Explorer Context Menu",
                subtitle = if (isWindows) {
                    "Show \"Open with Woka\" on folders in Windows Explorer"
                } else {
                    "Available on Windows Explorer only"
                },
                checked = isContextMenuRegistered && isWindows,
                onCheckedChange = { enable ->
                    if (!isWindows) return@SettingsToggleRow
                    if (enable) {
                        if (FolderContextMenu.register()) {
                            isContextMenuRegistered = true
                        }
                    } else {
                        if (FolderContextMenu.unregister()) {
                            isContextMenuRegistered = false
                        }
                    }
                }
            )
        }
    }
}
