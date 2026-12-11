package com.woka.feature.viewer.document

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.woka.core.ui.image.MediaInvalidation
import com.woka.feature.viewer.shell.MediaViewerState
import kotlinx.coroutines.launch
import java.io.File

/**
 * The password form, centred on the stage. The right password is kept by the document cache; the
 * file is invalidated, so the poster and the strip decode again with it, and [onOpened] reopens the
 * stage. A wrong one keeps the form, saying so.
 */
@Composable
internal fun DocumentPassword(
    file: File,
    state: MediaViewerState,
    bitmaps: PageBitmaps,
    modifier: Modifier,
    onOpened: () -> Unit
) {
    var wrong by remember(file) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        DocumentLock(
            name = file.name,
            wrong = wrong,
            onOpen = { typed ->
                scope.launch {
                    if (bitmaps.unlock(file, typed)) {
                        MediaInvalidation.invalidate(file.absolutePath)
                        onOpened()
                    } else {
                        wrong = true
                    }
                }
            },
            onEdit = { wrong = false },
            onTyping = { state.typing = it }
        )
    }
}
