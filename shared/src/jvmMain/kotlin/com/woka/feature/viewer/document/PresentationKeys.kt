package com.woka.feature.viewer.document

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import com.woka.feature.viewer.shell.ChromeVisibility
import kotlinx.coroutines.delay

/** How long everything must hold still before the controls and the pointer go, as fullscreen's. */
private const val IDLE_MS = 2500L

/**
 * The page [key] turns a presentation to, from [page] of [count] (R111-133): →, ↓, Space and
 * Page Down go on; ←, ↑, Shift+Space ([shift]) and Page Up go back; Home and End go to the first
 * and the last. Past either end it stays where it is. Null for a key it does not take; Esc is the
 * window's.
 */
internal fun presentationMove(key: Key, shift: Boolean, page: Int, count: Int): Int? {
    val target = when (key) {
        Key.DirectionRight, Key.DirectionDown, Key.PageDown -> page + 1
        Key.DirectionLeft, Key.DirectionUp, Key.PageUp -> page - 1
        Key.Spacebar -> if (shift) page - 1 else page + 1
        Key.MoveHome -> 0
        Key.MoveEnd -> count - 1
        else -> return null
    }
    return target.coerceIn(0, (count - 1).coerceAtLeast(0))
}

/** The controls' visibility: up on a poke, away after 2.5 s of stillness, kept while [held]. */
@Composable
internal fun rememberPresentationChrome(held: Boolean): ChromeVisibility {
    val chrome = remember { ChromeVisibility() }
    LaunchedEffect(chrome.lastInteraction, held) {
        chrome.isVisible = true
        if (held) return@LaunchedEffect
        delay(IDLE_MS)
        chrome.isVisible = false
    }
    return chrome
}
