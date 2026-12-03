package com.woka.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.woka.core.data.CarouselVisibility
import com.woka.core.data.SettingsRepository
import com.woka.core.data.WokaSettings

/**
 * Everything about looking at a file, in the order a file meets it (RD-701): how it
 * opens, the filmstrip under it, and the two windows outside the main one. Playing a
 * file — time, resume, tracks, media keys — is [PlaybackSettingsPanel] since R110-003,
 * which split one long list into the two questions it was answering.
 *
 * Takes its value and repository rather than reaching for `AppDependencies`, so it
 * composes over a throwaway repository in a UI test.
 */
@Composable
fun ViewerSettingsPanel(settings: WokaSettings, repo: SettingsRepository) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ViewerOpeningSection(settings = settings, repo = repo)

        SettingsSection("Navigation") {
            SettingsPickRow(
                label = "Filmstrip",
                options = listOf(AUTO_HIDE, ALWAYS_ON, HIDDEN),
                selected = when (settings.mediaViewerCarouselMode) {
                    CarouselVisibility.AUTO -> AUTO_HIDE
                    CarouselVisibility.ALWAYS_ON -> ALWAYS_ON
                    CarouselVisibility.HIDDEN -> HIDDEN
                },
                onSelect = { selected ->
                    repo.setCarouselMode(
                        when (selected) {
                            ALWAYS_ON -> CarouselVisibility.ALWAYS_ON
                            HIDDEN -> CarouselVisibility.HIDDEN
                            else -> CarouselVisibility.AUTO
                        }
                    )
                },
                modifier = Modifier.testTag("settings-filmstrip"),
                width = 250.dp
            )
        }

        FullscreenPipSettingsSection(settings = settings, repo = repo)
    }
}

private const val AUTO_HIDE = "Auto Hide"
private const val ALWAYS_ON = "Always On"
private const val HIDDEN = "Hidden"
