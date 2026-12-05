package com.woka.feature.viewer.shell

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.rememberWindowState
import com.woka.core.data.MediaItem
import com.woka.core.data.SettingsRepository
import com.woka.core.system.AwakeLevel
import com.woka.core.system.KeepAwakeWhile
import com.woka.core.ui.icons.appWindowIcon
import com.woka.feature.viewer.pip.PipManager
import com.woka.feature.viewer.video.engine.VideoPlayerState
import com.woka.feature.viewer.pip.handlePipKeyEvent
import com.woka.feature.viewer.pip.rememberPipWindowMode

@Composable
fun MediaViewerFullscreenWindow(
    item: MediaItem,
    videoState: VideoPlayerState?,
    settingsRepo: SettingsRepository
) {
    val windowState = rememberWindowState(placement = WindowPlacement.Maximized)

    // Declared outside the window content: the key preview runs as a Window
    // parameter, so anything it touches has to exist before the content lambda.
    val fsSettings by settingsRepo.settings.collectAsState()
    val fsZoomHud = remember { ViewerEvent() }
    // Here rather than in the body: Esc, read by the window, releases a pinned popover first.
    val fsHover = remember { PopoverHoverState() }
    // A film in fullscreen or PiP keeps the screen on while it plays (RD-802).
    KeepAwakeWhile(AwakeLevel.Display, videoState) { videoState?.isPlaying == true }
    // Lasts while this film is up; nothing is written back (RD-701).
    val onFsSizeModeChange: (SizeMode) -> Unit = { mode -> PipManager.sizeMode = mode }

    Window(
        onCloseRequest = { PipManager.closePip() },
        undecorated = true,
        transparent = true,
        // PiP draws its own handles, which keep the film's ratio; Windows' edges
        // cannot, and the fullscreen window no longer shrinks by its edge (RD-601).
        resizable = false,
        state = windowState,
        // Only while the window is PiP-sized: over one that fills the screen the
        // flag would pin the whole desktop.
        alwaysOnTop = fsSettings.pipAlwaysOnTop && PipManager.isPipWindow,
        title = item.file.name,
        icon = appWindowIcon(),
        // Preview phase so shortcuts fire before any focused button in the
        // window gets the key (and consume it), matching the main window.
        onPreviewKeyEvent = {
            val escape = it.key == Key.Escape && it.type == KeyEventType.KeyDown
            (escape && fsHover.unpin()) || handlePipKeyEvent(
                event = it,
                videoState = videoState,
                onSizeModeChange = { mode -> onFsSizeModeChange(mode) },
                onZoomHud = { fsZoomHud.raise() }
            )
        }
    ) {
        var appear by remember { mutableStateOf(false) }
        // Grab OS focus when the window opens; it is created while the main
        // window is active, so without this it never receives key events
        // (Space, arrows, Escape).
        LaunchedEffect(Unit) {
            appear = true
            window.toFront()
            window.requestFocus()
        }
        // Now Playing's row asks from the main window, where this frame is out of reach.
        LaunchedEffect(PipManager.frontRequests) {
            if (PipManager.frontRequests == 0) return@LaunchedEffect
            window.toFront()
            window.requestFocus()
        }

        val pipMode = rememberPipWindowMode(window, windowState, PipManager.nativeSize)

        // No media session of its own: this window's video holds the Now Playing slot,
        // and the slot owns the session (AP-007).
        // The player carried in from the main window keeps its own repeat/speed
        // fields; without this, changing either in this window's ⚙ popover writes
        // settings that never reach it (§6).
        PlaybackModeEffects(videoState, fsSettings)

        AnimatedVisibility(
            visible = appear,
            enter = fadeIn(tween(250)) + scaleIn(tween(250), initialScale = 0.95f),
            exit = fadeOut(tween(250)) + scaleOut(tween(250), targetScale = 0.95f)
        ) {
            MediaViewerFullscreenBody(
                windowState = windowState,
                pipMode = pipMode,
                videoState = videoState,
                settingsRepo = settingsRepo,
                hover = fsHover,
                zoomHud = fsZoomHud,
                onSizeModeChange = onFsSizeModeChange
            )
        }
    }
}
