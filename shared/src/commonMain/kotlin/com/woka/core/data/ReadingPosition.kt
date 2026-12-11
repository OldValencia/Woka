package com.woka.core.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Where a PDF was left (R111-120): the first page of the row in view, how far into that row the
 * top edge was as a fraction of the row's height, and how many pages a row held. [pages] is the
 * document's page count, which 1.1.5's "Continue" needs to show progress.
 *
 * Keyed by absolute path in `WokaSettings.readingPositions`, as `watchRecords` is, so a folder's
 * unlink sweeps them and its undo brings them back.
 */
@Immutable
@Serializable
data class ReadingPosition(
    val page: Int = 0,
    val offset: Float = 0f,
    val across: Int = 1,
    val pages: Int = 0
)

internal fun WokaSettings.withReadingPosition(path: String, position: ReadingPosition): WokaSettings =
    copy(readingPositions = readingPositions + (path to position))
