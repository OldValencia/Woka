package com.woka.feature.folder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.woka.core.ui.components.AccessoryPill
import com.woka.core.ui.components.STATUS_SETTLE_MS
import com.woka.core.ui.components.StatusPill
import com.woka.core.ui.components.floatingPanel
import com.woka.core.ui.theme.Theme
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import java.nio.file.FileSystemException as NioFileSystemException

internal const val FILE_OPERATION_TAG = "file-operation-pill"

/**
 * The folder's file operations among the status banners (R110-008).
 *
 * While bytes are being copied: `Duplicating “…” — 42 %` and a Cancel, in
 * `UnlinkUndoBanner`'s shape — the one pill here that carries a control. Its outcome then
 * settles in a plain [StatusPill] after [STATUS_SETTLE_MS], as `FrameExportBanner`'s does.
 */
@Composable
fun FileOperationBanner() {
    val run = FileOperations.running
    if (run != null && run.copying) {
        Row(
            modifier = Modifier.floatingPanel().testTag(FILE_OPERATION_TAG),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BasicText(
                runningLine(run, FileOperations.queued),
                modifier = Modifier.padding(horizontal = 12.dp),
                style = TextStyle(color = Theme.colors.textPrimary, fontSize = 13.sp)
            )
            AccessoryPill("Cancel", isSmall = true, onClick = { FileOperations.cancel() })
        }
        return
    }
    val outcome = FileOperations.outcome
    LaunchedEffect(outcome) {
        if (outcome != null) {
            delay(STATUS_SETTLE_MS.milliseconds)
            FileOperations.settle(outcome)
        }
    }
    StatusPill(outcome)
}

/** `Copying 3 items — 42 % · 1 queued`. */
internal fun runningLine(run: FileOperationRun, queued: Int): String {
    val line = "${run.verb.running} ${run.subject} — ${run.percent} %"
    return if (queued > 0) "$line · $queued queued" else line
}

/**
 * `Couldn't duplicate “…”: <reason>`. The reason is the one a filesystem exception carries as
 * a field; otherwise the line ends at the name and the trace is on stderr.
 *
 * **Rejected: a reason cut out of `message`.** Its shape differs by source — a path, two
 * paths, an OS sentence — and a guessed reason is worse than none.
 */
internal fun failureLine(verb: FileVerb, subject: String, error: Throwable): String {
    val reason = when (error) {
        is NioFileSystemException -> error.reason
        is FileSystemException -> error.reason
        else -> null
    }
    val head = "Couldn't ${verb.noun} $subject"
    return if (reason.isNullOrBlank()) head else "$head: $reason"
}
