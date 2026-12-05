package com.woka.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings

/** One labelled row for the colour scheme (`Theme` in the prototype, R110-003). */
@Composable
fun AppearanceSettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSection("Theme") {
            SettingsPickRow(
                label = "Colour scheme",
                options = listOf("System", "Light", "Dark"),
                selected = settings.theme,
                onSelect = { repo.setTheme(it) },
                width = 210.dp
            )
        }
    }
}

/** The grid's two switches under `File grid` (R110-003). */
@Composable
fun LibrarySettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSection("File grid") {
            SettingsToggleRow(
                title = "Show file names",
                subtitle = "Display names under thumbnails.",
                checked = settings.showTitles,
                onCheckedChange = { repo.setShowTitles(it) }
            )
            SettingsToggleRow(
                title = "Show hidden files",
                subtitle = "Include files and folders hidden by Windows.",
                checked = settings.showHiddenFiles,
                onCheckedChange = { repo.setShowHiddenFiles(it) }
            )
        }
    }
}
