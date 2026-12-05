# R110-002 — Release the viewer player while the editor is open

| | |
|---|---|
| **Order** | Baseline measurement first, implementation next |
| **Depends on** | Existing viewer/editor handoff and [RD-201](../../../implemented/viewer-editor-redesign/tickets/RD-201-editor-frame.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Release the covered viewer's video decoder, queued frames and audio output during editing, then restore the same viewer at its previous position.

**Why now.** `FolderScreen` mounts the editor over the viewer. `EditorPauseEffect` pauses playback, and the viewer's decoder, queues and audio output remain allocated while the editor opens its own decoder. `PipManager` can also own the video state during PiP or a transition.

## Code map (2026-12-05, for the implementing session)

Nothing releases a player and restores it today. PiP and fullscreen hand the same live
`VideoPlayerState` over. Paths are under `shared/src/jvmMain/kotlin/com/woka/`.

- **Who owns the viewer's player.**
  - `MediaViewerScreen.kt:59` calls `rememberViewerVideoState`.
  - `MediaViewerVideoSource.kt:56` keys `remember(playedItem, itemReady)`, calls
    `AudioSession.stopForVideo()` and then `PipManager.createOrGetState`.
  - It is freed in `onDispose` (:69) through `PipManager.releaseState`.
- **Teardown is not awaited.**
  - `VideoPlayerState.dispose()` (`feature/viewer/video/engine/VideoPlayerState.kt:144`) only
    cancels four jobs.
  - The release happens in their `finally` blocks: `finishVideoDecoder`
    (`decode/VideoDecodeFailure.kt:33`), and the audio decoder's `disposeAudioLine()`
    (`audio/VideoPlayerAudioDecoder.kt:137`).
  - A quick reopen races the native release.
- **The editor over the viewer today.**
  - `FolderScreen.kt:124-137` keeps the viewer mounted with `isFrozen = editorTarget != null`.
    `isFrozen` reaches only the filmstrip effects.
  - The pause is `EditorPauseEffect` (`MediaViewerAmbient.kt:81-101`), keyed on the global
    `EditorPresence.isOpen`.
  - The editor opens a second player in `VideoPlayerHolder.open` (`VideoPlayerHolder.kt:58`).
  - `EditorTarget` carries no play head, only `chapterAtMs`.
- **What the viewer's player holds.**
  - frame `Channel` capacity 8, audio `Channel` capacity 500 (`decode/VideoPlayerDecodeStart.kt:123`);
  - `currentFrame` with `FrameRetention`;
  - `SourceDataLine`, 100 ms (`audio/VideoPlayerAudio.kt:28`);
  - a video grabber, an audio grabber, join lanes (`join/LanePool.kt`, `MAX_LANES = 3`, closed
    after 3 s idle);
  - the seek preview's two grabbers and a thread (`preview/RememberSeekPreview.kt`), keyed on
    `videoState`;
  - hover grabbers.
- **What already comes back by itself on reopen.**
  - tracks from the per-file and per-folder preferences (`track/VideoPlayerTrackPrefs.kt:41`);
  - speed and repeat (`PlaybackModeEffects`, `MediaViewerPlaylist.kt:104`);
  - volume (`MediaViewerAmbient.kt:41`);
  - the position, but only from the watch record (`decode/VideoPlayerDecoder.kt:51`,
    `resumePositionMs()`).
- **Tests to extend.** `ui/ViewerUnderEditorUiTest.kt` (pause and resume around
  `EditorPauseEffect`), `integration/PipReturnTest.kt`, `ui/EditorLeavesForVideoUiTest.kt`,
  `unit/EditorPresenceTest.kt`.

**Risks found in the code — each needs a decision or a test:**

- **Two "editor open" signals.** `isFrozen` clears when `Done` starts (`EditorActions.kt:59`,
  before the write). `EditorPresence` is global, is also true for an editor opened from the grid,
  and clears only after the exit animation.
- **The restore seek races the new player's own `resumePositionMs()`.**
- **The watch record can be overwritten after `Done`.** Teardown's `saveResumePosition()`
  (`VideoDecodeFailure.kt:39`) and the 5 s saver (`PlaybackResume.kt:21`) can undo the
  `clearWatchRecord` that a length-changing save makes (`VideoEditorOutputs.kt:61`). The
  editor's player writes records for the same path too.
- **Recreating the player stops independent audio** (`AudioSession.stopForVideo()`).
- **Everything keyed on `videoState` reacts to it becoming null:**
  - `rememberViewerMedia` falls back to a still with a ≤400 px poster, which changes the native
    size and so "Actual size" zoom (`ViewerMedia.kt:115-131`);
  - `viewerEditAction(videoState != null)` (`MediaViewerScreen.kt:73`);
  - `KeepAwakeWhile`, the system media controls, the seek preview holder, `PlayEditedRanges` and
    `PlayEditedSound` (`MediaViewerFrame.kt:80`).
- **After `Done`.** `AppliedVideoEdits.changed()` (`VideoEditorWrites.kt:79`) moves the edit
  generation, and the save runs asynchronously in `EditorSaveStatus.scope`, so a restore can run
  against the old edit. The position should come back on the result's clock (`ResultClock.kt`).
- **PiP.** `releaseState`'s exemptions for an active PiP and the transition must hold.

**Where to hook in:**

- the `remember` key and `DisposableEffect` of `rememberViewerVideoState`, with the editor
  signal passed down from `MediaViewerScreen`;
- `EditorPauseEffect`, for the snapshot of position and play state;
- `PipManager.releaseState`, plus an awaitable dispose;
- a switch in `VideoPlayerDecoder.kt:51` that skips resume and saving;
- `rememberViewerMedia`, to keep a full-size poster while no player exists.

## Steps

1. Measure the existing Edit → return path on Windows with 1080p H.264 and 4K HEVC. For each file start at a known position, test playing and paused, repeat five times and record peak and settled process Private Bytes plus time from return to the first correct frame. Keep the build configuration, files and window size fixed across the comparison. Record whether the first frame matches the saved position and whether the prior play state resumes.
2. In `MediaViewerScreen` and `rememberViewerVideoState`, use the actual editor overlay signal passed by `FolderScreen`. Snapshot the covered video's file identity, result-time cursor, play/pause and track choices before detaching it. Retain one displayable poster with its colour information in the viewer shell. Preserve the mounted viewer's zoom, pan and selection. Scope the snapshot to the currently played file, including a Live Photo's motion file if that is what the viewer was playing.
3. Release the viewer's ownership through `PipManager.releaseState`. Keep the owner's existing PiP and transition exceptions. For an exclusively held player, ensure cancellation closes the video, lane and audio jobs and drops their buffered frames and native handles. Wait for that teardown before reopening the same player on a rapid return. Separate this temporary release from ordinary watch-position persistence so teardown cannot overwrite the watch-record update made by `Done`. Gate the underlying playback controls while editing.
4. Recreate the viewer player on exit and restore the position after duration, edited timeline and stream information are available. Use the latest applied edit and `seekOnResult`, with the saved result-time cursor clamped to the current duration. Restore available track choices and resume only if playback was active on entry and the restored position allows it. Keep the poster visible until the first frame produced for the restore seek. Handle `Done` explicitly because `saveAction` closes the overlay before its background write finishes. Apply the current result on success and restore normally on a failed save. Discard stale snapshots when the viewer closes or moves to a different file.
5. Repeat the baseline after implementation. Record memory and return-time differences and any PiP or decoder-specific limits. Use the recorded trade-off to decide whether to ship the release behaviour on the measured workloads.

## Files

- Under `shared/src/jvmMain/kotlin/com/woka/`: `feature/viewer/shell/{MediaViewerScreen,MediaViewerVideoSource,MediaViewerAmbient,ViewerMedia}.kt`, a new handoff state beside them, `feature/viewer/pip/PipManager.kt`, `feature/viewer/video/ResultClock.kt`, `feature/viewer/video/engine/VideoPlayerState.kt` and `feature/viewer/video/engine/decode/{VideoPlayerDecodeStart,VideoDecodeFailure}.kt`.
- Existing overlay and save seams to verify are `shared/src/commonMain/kotlin/com/woka/feature/folder/FolderScreen.kt` and `shared/src/jvmMain/kotlin/com/woka/feature/editor/shell/EditorActions.kt`.

## Done when

- `ui/ViewerUnderEditorUiTest` checks a video paused before Edit, a playing video that resumes, and a late start attempt while the editor covers it. Add coverage for a quick reopen and a save that shortens the result past the saved position. Retain the PiP ownership behaviour.
- Manual Edit → Cancel and Edit → Done checks cover normal and already edited videos, a failed save, a viewer closed during restore, and independent audio playback. There is at most one retained viewer poster while editing. The exclusive viewer's video and audio resources are released, and the watch record reflects the save outcome.
- Attach the before/after measurements for both files and the decision on whether the memory gain justifies the return latency.
- `./gradlew.bat :shared:build` passes.
