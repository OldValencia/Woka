# Woka 1.1.0

## Scope

The release tickets cover saved GIF timing, viewer resource release during editing, GIF and audio export, editor lane acceleration, external audio tracks, optional timeline snapping, and the viewer and Settings redesign. Chapter editing has a draft ticket for discussion.

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R110-001](tickets/R110-001-save-gif-speed.md) | Save and replay an animated GIF's edited speed | Done (2026-11-30) |
| [R110-002](tickets/R110-002-release-viewer-player-under-editor.md) | Release the viewer's video resources and restore playback on return | Specified, measurement first |
| [ME-296](tickets/ME-296-render-gif.md) | Select up to 30 seconds of an edited video, preview the GIF and its exact size, and save it under a chosen name | Done (2026-12-01, reworked after the author's first check) |
| [R110-005](tickets/R110-005-stream-gif-playback.md) | Play a long GIF in the viewer from one forward decode | Done (2026-12-01) |
| [ME-245](tickets/ME-245-export-edited-audio.md) | Export the current video's edited audio in a user-selected format | Draft, format research first |
| [ME-236](tickets/ME-236-hardware-decode-for-lanes.md) | Reduce editor lane pre-roll with hardware HEVC decoding | Specified, editor benchmark before enabling |
| [ME-244](tickets/ME-244-external-audio-tracks.md) | Add and mix external audio on tracks below the video | Specified, playback and export parity first |
| [R110-003](tickets/R110-003-viewer-settings-and-video-menus.md) | Show file identity and opening-size zoom, reorganize Settings and shorten the video drop-ups | Done (2026-12-04) |
| [R110-004](tickets/R110-004-chapter-lane.md) | Edit chapters on their own lane in the video editor, import embedded ones, show them in the viewer and write them on render | Implemented (2026-12-05), awaiting the author's check |
| [ME-220](tickets/ME-220-optional-timeline-snapping.md) | Optionally snap the playhead and trim edges to timeline boundaries | Specified, after R110-004 and ME-244; shortcut or checkbox decision at implementation |

Suggested order is R110-001, R110-002, then ME-296. The GIF tickets share an encoder and can be verified in either order. ME-220 follows R110-004 and ME-244: its audio edges exist only once ME-244 ships (author, 2026-12-04).

## Remaining planning

| Item | Next decision |
|---|---|
| [F5](../video-editor/review-1.0.7.md#f5--the-test-jvm-dies-in-native-ffmpeg-inside-a-renders-decode--open-intermittent) | Recheck the intermittent Windows render crash on the current build before adding export routes. |

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-11-27 | Treat GIF editor speed as a saved edit | Undo, the Woka viewer and finished copies need to reflect the edit |
| 2026-11-27 | Measure releasing the viewer's player under the editor | The paused viewer keeps video resources while the editor decodes independently |
| 2026-11-29 | Use the current copy dialog as the entry point for ME-296 | RD-401 moved secondary exports out of the old `Done ▾` menu |
| 2026-11-30 | Apply the GIF duration limit to a range chosen in the export dialog | A short GIF can come from any part of a long edit without changing the edit |
| 2026-11-30 | Put video, GIF and audio in the video editor's `Export` menu. Open photo and animated GIF export settings directly from `Export…` | The available formats are visible from the editor header |
| 2026-11-29 | Group window options under Viewer and playback options under Playback | The prototype keeps opening size and filmstrip separate from viewing progress and stream preferences |
| 2026-11-29 | Snap the zoom track to the file kind's opening preset | Each kind already has a Fit/Fill default, and Actual remains a selectable preset |
| 2026-11-29 | Use the existing source-audio row as the first audio track and retire the standalone ME-242 detach action | Audio editing belongs on the audio rows, and adding tracks can start from ME-241 |
| 2026-12-01 | Encode a video GIF with one shared palette over two decode passes; always pack frames; error diffusion only | A palette per frame was ~95 % of the encode time and switched packing off; the dithers and the packing switch were choices with one right answer (ME-296) |
| 2026-12-01 | Default the GIF export to 480 px on the long side and 15 fps | The author's choice; 30 s of a busy concert is ≈ 30 MB there against 390 MB at 1280 × 720 / 25 fps |
| 2026-12-01 | `Show in Woka` replaces `Show in folder` on the export toast | The author: the app is where the files are looked at; open editors leave through their own exit first |
