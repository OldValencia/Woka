package com.woka.feature.viewer.shell

import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.IntSize
import com.woka.app.AppDependencies
import com.woka.core.data.MediaItem
import com.woka.core.system.AwakeLevel
import com.woka.core.system.KeepAwakeWhile
import com.woka.feature.editor.EditorTarget
import com.woka.feature.viewer.document.pagesAcrossFor
import com.woka.feature.viewer.shell.frames.rememberFrameExportEntry
import com.woka.feature.viewer.shell.frames.rememberFrameStrip
import com.woka.feature.viewer.video.engine.probe.toColour

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MediaViewerScreen(
    initialMediaId: String,
    mediaItems: List<MediaItem>,
    onClose: (String) -> Unit,
    onEdit: (EditorTarget) -> Unit,
    thumbnails: ViewerThumbnails,
    isFrozen: Boolean = false
) {
    val settingsRepo = remember { AppDependencies.settingsRepository }
    val settings by settingsRepo.settings.collectAsState()
    val state = rememberMediaViewerState(initialMediaId)
    val activeItem = remember(state.currentId, mediaItems) {
        mediaItems.find { it.file.absolutePath == state.currentId }
    }
    var isFullscreen by remember { mutableStateOf(false) }
    var showConflictDialog by remember { mutableStateOf(false) }

    MediaViewerActiveItemEffects(
        state = state,
        activeItem = activeItem,
        settings = settings,
        showConflictDialog = showConflictDialog,
        onConflictChange = { showConflictDialog = it },
        onClose = onClose,
        thumbnails = thumbnails
    )

    // Restored from settings and written back on change, so the chosen volume
    // survives switching files and app restarts.
    var mediaVolume by remember { mutableStateOf(settings.mediaVolume) }

    // The gate is "*this* item cleared the PiP conflict check", not the path being
    // non-null: activeItem changes a frame before activeItemPath catches up, so
    // keying on the raw path built — and probed — the player twice per file.
    val itemReady = state.activeItemPath != null &&
        state.activeItemPath == activeItem?.file?.absolutePath

    // Hoisted above the player because a Live Photo's motion frame plays a
    // *different file* from the one being viewed — see [rememberPlayedItem].
    val strip = rememberFrameStrip(activeItem)
    val playedItem = rememberPlayedItem(activeItem, state.frameIndex, strip)

    // Let go under a covering editor and built again after it (R110-002).
    val handoff = remember(playedItem) { VideoHandoff() }
    StillHandoffEffect(state, activeItem, isFrozen, thumbnails)
    val videoState = rememberViewerVideoState(
        playedItem, itemReady, mediaVolume, state, settings, mediaItems, handoff, isFrozen
    )

    // A film keeps the screen on; a track's hold is `AudioSession`'s, which outlives the viewer (RD-802).
    val filmPlayer = videoState.takeIf { activeItem !is MediaItem.Audio }
    KeepAwakeWhile(AwakeLevel.Display, filmPlayer) { filmPlayer?.isPlaying == true }

    val focusRequester = remember { FocusRequester() }
    MediaViewerAmbientEffects(state, videoState, mediaVolume, settingsRepo, focusRequester)

    var showInfoDialog by remember { mutableStateOf(false) }
    val copyAction = rememberCopyAction(activeItem, state.frameIndex)
    val infoAction = { if (activeItem != null) showInfoDialog = true }
    val editAction = viewerEditAction(videoState != null, activeItem, state, strip, onEdit)
    val editChapters = viewerEditChapters(editAction, state, onEdit)
    val onSizeModeChange = sizeModeSetter(state, activeItem, settings)
    val toggleFullscreen = { enterFullscreen(state, videoState, activeItem, onClose) }

    val playerModifier = viewerKeyedModifier(
        state, mediaItems, videoState, mediaVolume, isFullscreen, focusRequester,
        onClose, copyAction, infoAction, onSizeModeChange,
        setVolume = { mediaVolume = it },
        onToggleFullscreen = toggleFullscreen,
        soundBoost = settings.soundBoost
    )

    // Offered only when the file actually holds more than one picture — the
    // strip already knows, so nothing is opened twice to find out.
    val exportEntries = rememberFrameExportEntry(activeItem, strip)

    val media = rememberViewerMedia(
        state.imageBitmap, videoState, state.sourceSize, state.stillColor, handoff.snapshot?.nativeSize ?: IntSize.Zero
    )

    ViewerOriginalEffect(state, activeItem)

    // A still compares through its loader; a film's frame reads this (RD-502).
    val playerContent = @Composable {
        CompositionLocalProvider(LocalViewerOriginal provides state.original.active) {
            MediaViewerPlayer(
                modifier = playerModifier,
                state = state,
                media = media ?: documentStandIn(activeItem),
                mediaItems = mediaItems,
                activeItem = activeItem,
                mediaVolume = mediaVolume,
                chrome = ViewerChromeState(settings.mediaViewerCarouselMode, isFullscreen, settings.ambientFill),
                actions = ViewerActions(editAction, copyAction, infoAction, extra = exportEntries, onEditChapters = editChapters),
                showInfoDialog = showInfoDialog,
                onShowInfoDialogChange = { showInfoDialog = it },
                onVolumeChange = { mediaVolume = it },
                soundBoost = settings.soundBoost,
                onSoundBoostChange = soundBoostSetter(settingsRepo, { mediaVolume }) { mediaVolume = it },
                onSizeModeChange = onSizeModeChange,
                onToggleFullscreen = toggleFullscreen,
                thumbnails = thumbnails,
                strip = strip,
                isFrozen = isFrozen
            )
        }
    }

    MediaViewerLayoutWrapper(
        sizeMode = state.sizeMode,
        containerSize = state.containerSize,
        nativeSize = state.nativeSize,
        onSizeModeChange = onSizeModeChange,
        onOffsetReset = { state.offsetX = 0f; state.offsetY = 0f },
        carouselMode = settings.mediaViewerCarouselMode,
        settingsRepo = settingsRepo,
        currentId = state.currentId,
        onClose = onClose,
        onEdit = editAction,
        onInfo = infoAction,
        isInfoOpen = showInfoDialog,
        // On an HDR film or still, never a track — `hdrControlApplies` holds why (ME-303, ME-304).
        showHdrMode = activeItem !is MediaItem.Audio && hdrControlVisible(videoState?.streamHdrInfo?.toColour() ?: state.stillColor),
        showSizeControl = activeItem !is MediaItem.Audio && !state.documentLocked,
        original = state.offeredOriginal(),
        // From the list the carousel draws, so the two never disagree (R110-003).
        position = remember(state.currentId, mediaItems) { carouselPosition(state.currentId, mediaItems) },
        opening = startSizeMode(settings, activeItem),
        pagesAcross = pagesAcrossFor(state, activeItem, settings.pdfNightReading, settingsRepo::setPdfNightReading),
        playerContent = playerContent
    )
}
