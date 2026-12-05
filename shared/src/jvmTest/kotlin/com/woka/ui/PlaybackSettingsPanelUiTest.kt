package com.woka.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.woka.core.data.ResumeMode
import com.woka.core.data.SettingsRepositoryImpl
import com.woka.core.data.TrackPrefs
import com.woka.feature.settings.PlaybackSettingsPanel
import com.woka.support.onUiWithSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The `Playback` category (R110-003), split from `Viewer`: rows that only mean
 * something under another choice appear with it, and the two clears of saved data
 * sit closed by default, each with a confirmation of its own.
 */
@OptIn(ExperimentalTestApi::class)
class PlaybackSettingsPanelUiTest {

    @Test
    fun `resume's rows follow the resume choice`() = onUiWithSettings { repository ->
        assertEquals(ResumeMode.Off, repository.settings.value.resumeMode, "the fixture assumed the default")
        panel(repository)
        listOf("Resume videos longer than", "Mark as watched", "Dim watched thumbnails")
            .forEach { onNodeWithText(it).assertDoesNotExist() }

        resume("Long videos")
        listOf("Resume videos longer than", "Mark as watched", "Dim watched thumbnails")
            .forEach { onNodeWithText(it).assertExists() }

        resume("Always")
        onNodeWithText("Resume videos longer than").assertDoesNotExist()
        onNodeWithText("Mark as watched").assertExists()
    }

    @Test
    fun `saved data opens on demand and each clear confirms on its own`() = onUiWithSettings { repository ->
        repository.setWatchPosition("C:/films/a.mkv", positionMs = 60_000L, durationMs = 600_000L)
        repository.setTrackPrefs(
            filePath = "C:/films/a.mkv",
            folderPath = "C:/films",
            filePrefs = TrackPrefs(subtitleOff = true),
            folderPrefs = TrackPrefs(subtitleOff = true)
        )
        panel(repository)
        onNodeWithText("Clear watch history").assertDoesNotExist()
        onNodeWithTag("settings-disclosure").performScrollTo().performClick()
        waitForIdle()

        onNodeWithText("Clear watch history").performScrollTo().performClick()
        waitForIdle()
        // Arming one leaves the other as it was: no shared confirmation to misread.
        onNodeWithText("Clear saved track choices").assertExists()
        onNodeWithText("Clear choices").assertDoesNotExist()
        onNodeWithText("Clear history").performScrollTo().performClick()
        waitForIdle()

        assertTrue(repository.settings.value.watchRecords.isEmpty(), "the confirm never cleared the history")
        assertTrue(repository.settings.value.trackPrefsPerFile.isNotEmpty(), "clearing history took the tracks too")
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.panel(repository: SettingsRepositoryImpl) {
    setContent {
        val settings by repository.settings.collectAsState()
        Box(Modifier.size(560.dp, 900.dp)) { PlaybackSettingsPanel(settings, repository) }
    }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.resume(option: String) {
    onNode(hasText(option) and hasAnyAncestor(hasTestTag("settings-resume"))).performClick()
    waitForIdle()
}
