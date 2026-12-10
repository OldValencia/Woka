package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.woka.core.data.ReadingPosition
import com.woka.core.data.SettingsRepository
import kotlinx.coroutines.delay
import java.io.File
import kotlin.time.Duration.Companion.seconds

private val SAVE_INTERVAL = 5.seconds

/**
 * Where [file] is left (R111-120), written as `PlaybackResume` writes a film's: every five seconds
 * while it changed, for an app killed outright, and when the file is left.
 */
@Composable
internal fun ReadingPositionEffect(file: File, view: DocumentView, settings: SettingsRepository) {
    val current by rememberUpdatedState(view)
    val path = file.absolutePath
    LaunchedEffect(file) {
        var saved = settings.settings.value.readingPositions[path]
        while (true) {
            delay(SAVE_INTERVAL)
            val now = current.position()
            if (now != saved) {
                settings.setReadingPosition(path, now)
                saved = now
            }
        }
    }
    DisposableEffect(file) {
        onDispose { settings.setReadingPosition(path, current.position()) }
    }
}

/** The top row's first page and how far into the row the top edge is, as a share of its height. */
internal fun DocumentView.position(): ReadingPosition {
    val row = list.firstVisibleItemIndex.coerceIn(0, (rows.rowCount - 1).coerceAtLeast(0))
    val height = rows.rowHeightPt(row) * scale
    val offset = if (height > 0f) list.firstVisibleItemScrollOffset / height else 0f
    return ReadingPosition(
        page = rows.pagesIn(row).first,
        offset = offset.coerceIn(0f, 1f),
        across = rows.across,
        pages = rows.pages.size
    )
}
