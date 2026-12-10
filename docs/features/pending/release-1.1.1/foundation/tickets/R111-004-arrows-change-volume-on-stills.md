# R111-004 — ↑/↓ on a still image show the volume slider

| | |
|---|---|
| **State** | Done 2026-12-10, checked by the author (bug, reported by the author 2026-12-10) |
| **Order** | Any time; before R111-101, which gives ↑/↓ to page scrolling in a PDF |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.1 — foundation](../foundation.md) |

**Goal.** ↑/↓ change the volume only on a video or an audio file.

**Why now.** Viewing an image, ↑ or ↓ shows the volume popover over the picture (the author's
screenshot: "90 %", Boost) and silently changes the saved media volume the next film will play at.
R111-101 needs ↑/↓ free in the viewer to scroll a PDF's pages.

## Cause

`MediaViewerKeyHandler.kt:91–102`: the volume step runs when `videoState?.hasAudio != false`. On a
still image `videoState` is `null`, so the condition holds; `onVolumeChange` writes the setting and
`MediaViewerShortcutEffect` raises `state.volumeEvent`, which shows the popover.

`null` cannot simply mean "no audio": `rememberViewerVideoState` (`MediaViewerVideoSource.kt`)
also returns `null` for a video or an audio file until `itemReady`, during the slide-in, and ↑/↓
should work there.

## Steps

1. In `handleMediaViewerKeyEvent`, find the current item (`mediaItems` by `currentId`); step the
   volume only when it is `MediaItem.Video` or `MediaItem.Audio` and `videoState?.hasAudio != false`.
2. For any other item, ↑/↓ stay consumed (`true`) and do nothing. Releasing them to the page scroll
   is R111-101's decision, not this fix's: unconsumed, they would reach whatever holds focus.

## Files

`shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/MediaViewerKeyHandler.kt` (edit, 140 lines),
a UI test under `shared/src/jvmTest/kotlin/com/woka/ui/` (new, on `ViewerHarness`).

## Done when

- On an image, ↑/↓ show no popover, and `mediaVolume` in settings is unchanged (UI test).
- On a video with sound and on an audio file, ↑/↓ still step the volume and show the popover. That
  includes the moment before the player is ready (UI test).
- On a silent video, ↑/↓ do nothing, as before.
- `./gradlew.bat :shared:build` green; checked on the native MSI.

**Result (2026-12-10).** `stepsVolume` in `MediaViewerKeyHandler.kt` picks the item by `currentId`;
`ViewerVolumeKeysUiTest` covers an image, a film before its player is ready and a track. The silent
film is not covered by a test: its logic is unchanged. The full build was red, but not because of
this ticket: [R111-005](R111-005-viewer-navigation-test-needs-koin.md).
