package com.woka.app.shell

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.woka.app.navigation.Router
import com.woka.app.navigation.Screen
import com.woka.feature.editor.EditorRenderStatus
import java.io.File

/**
 * `Show in Woka` (ME-296 rework): the saved file's folder, with the file marked and scrolled to.
 *
 * It waits for every editor to have left through its own exit (`EditorRevealEffect`), so
 * nothing unsaved is dropped on the way. A fresh [Screen.Folder] — the nonce makes it one even
 * for the folder already shown — closes the viewer too: the folder view is composed anew,
 * the way a search hit opens (`openHit`).
 */
@Composable
internal fun RevealSavedFileEffect(router: Router) {
    val path = EditorRenderStatus.revealing
    val editors = EditorRenderStatus.openEditors
    LaunchedEffect(path, editors) {
        if (path == null || editors > 0) return@LaunchedEffect
        EditorRenderStatus.dropReveal()
        val file = File(path)
        val folder = file.parent ?: return@LaunchedEffect
        router.navigateTo(Screen.Folder(folder, highlightFile = file.name, nonce = System.nanoTime()))
    }
}
