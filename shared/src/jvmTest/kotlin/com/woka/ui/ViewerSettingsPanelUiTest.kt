package com.woka.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.woka.core.data.ScalePreset
import com.woka.feature.settings.ViewerOpeningSection
import com.woka.feature.settings.ViewerSettingsPanel
import com.woka.support.onUiWithSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The `Viewer` category (RD-701), composed over a throwaway repository — which is
 * why the panel takes its value and repository rather than resolving them itself.
 *
 * Its own file rather than more cases in `SettingsOverlayUiTest`, which was already
 * past the 150-line mandate (author, 2026-11-29); that file only checks that the
 * category is there and swaps in.
 *
 * `Pictures` and `Videos` draw the same two segments, so a segment is found inside
 * its row's test tag. The switch is the one clickable that carries no text:
 * `SliderSwitch` is a bare `clickable`, while each segment merges its label.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerSettingsPanelUiTest {

    @Test
    fun `the panel opens on Opening size and ends on Fullscreen and PiP`() = onUiWithSettings { repository ->
        setContent {
            val settings by repository.settings.collectAsState()
            // Shorter than the panel, so its last section is out of view until scrolled.
            Box(Modifier.size(420.dp, 300.dp)) { ViewerSettingsPanel(settings, repository) }
        }
        onNodeWithText("Opening size").assertIsDisplayed()
        onNodeWithText("Keep picture-in-picture on top").assertIsNotDisplayed()
        onNodeWithText("Keep picture-in-picture on top").performScrollTo().assertIsDisplayed()
        onNodeWithText("Fullscreen & picture-in-picture").assertIsDisplayed()
        // Playing a file is the Playback category's since R110-003.
        onNodeWithText("Resume playback").assertDoesNotExist()
    }

    @Test
    fun `Fill in the Videos row reaches the videos default and leaves pictures alone`() =
        onUiWithSettings { repository ->
            setContent {
                val settings by repository.settings.collectAsState()
                Column { ViewerOpeningSection(settings, repository) }
            }
            onNode(hasText("Fill") and hasAnyAncestor(hasTestTag("settings-videos-size"))).performClick()
            waitForIdle()
            assertEquals(ScalePreset.Fill, repository.settings.value.videoSize, "the click never reached videoSize")
            assertEquals(ScalePreset.Fit, repository.settings.value.pictureSize, "Videos wrote the Pictures default")
        }

    @Test
    fun `Fill in the Pictures row reaches the pictures default`() = onUiWithSettings { repository ->
        setContent {
            val settings by repository.settings.collectAsState()
            Column { ViewerOpeningSection(settings, repository) }
        }
        onNode(hasText("Fill") and hasAnyAncestor(hasTestTag("settings-pictures-size"))).performClick()
        waitForIdle()
        assertEquals(ScalePreset.Fill, repository.settings.value.pictureSize)
        assertEquals(ScalePreset.Fit, repository.settings.value.videoSize)
    }

    @Test
    fun `the switch reaches Enlarge small pictures`() = onUiWithSettings { repository ->
        assertFalse(repository.settings.value.enlargeSmallPictures, "the fixture assumed the shipped default")
        setContent {
            val settings by repository.settings.collectAsState()
            Column { ViewerOpeningSection(settings, repository) }
        }
        onNode(hasClickAction() and !hasText("Fit") and !hasText("Fill")).performClick()
        waitForIdle()
        assertTrue(repository.settings.value.enlargeSmallPictures, "the click never reached the repository")
    }
}
