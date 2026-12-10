package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.woka.core.data.ReadingPosition
import com.woka.core.data.SettingsRepository
import com.woka.core.pdf.PdfPageSize
import com.woka.feature.viewer.shell.MediaViewerState
import com.woka.feature.viewer.shell.SizeMode
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File

/** Resolved here rather than threaded down, as `HdrModeControl` resolves its own. */
internal class DocumentDependencies : KoinComponent {
    val bitmaps: PageBitmaps by inject()
    val settings: SettingsRepository by inject()
}

/** The stage's root, tagged for tests. */
const val DOCUMENT_STAGE_TAG = "document-stage"

/**
 * A PDF read as a scroll of pages (R111-120), in `MediaViewerContent`'s place; the toolbar, the
 * strip and the pill stay the viewer's. It opens the document for its page sizes, puts the stored
 * reading position into the viewer's state, and only then draws [DocumentScroll], so a file does
 * not open at page 1 and jump.
 *
 * A file that does not open draws nothing: the poster stays behind the toolbar, as R111-119 left
 * a PDF without a picture.
 */
@Composable
internal fun DocumentStage(
    file: File,
    state: MediaViewerState,
    onSizeModeChange: (SizeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val dependencies = remember { DocumentDependencies() }
    val pages by produceState<List<PdfPageSize>?>(null, file) { value = dependencies.bitmaps.pages(file) }
    val sizes = pages?.takeIf { it.isNotEmpty() } ?: return
    var opened by remember(file) { mutableStateOf<ReadingPosition?>(null) }
    LaunchedEffect(file, sizes) {
        val stored = dependencies.settings.settings.value.readingPositions[file.absolutePath]
        val position = stored?.takeIf { it.page in sizes.indices } ?: ReadingPosition(pages = sizes.size)
        state.pagesAcross = position.across.coerceIn(1, MAX_ACROSS)
        state.frameIndex = position.page
        opened = position
    }
    val start = opened ?: return
    // One instance per file: what is saved when it leaves is that file's position, not the next's.
    key(file) {
        DocumentScroll(
            file = file,
            pages = sizes,
            opening = start,
            state = state,
            dependencies = dependencies,
            onSizeModeChange = onSizeModeChange,
            modifier = modifier
        )
    }
}
