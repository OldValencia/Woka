package com.woka.feature.editor.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.woka.feature.editor.EditorRenderStatus

/**
 * `Show in Woka` pressed while this editor is open (ME-296 rework): the editor leaves the way
 * `Cancel` leaves it — straight out when nothing is unsaved, through `Keep your changes?`
 * otherwise. The app shows the file once no editor is left (`RevealSavedFileEffect`).
 */
@Composable
internal fun EditorRevealEffect(leave: () -> Unit) {
    val currentLeave by rememberUpdatedState(leave)
    val path = EditorRenderStatus.revealing
    LaunchedEffect(path) {
        if (path != null) currentLeave()
    }
}
