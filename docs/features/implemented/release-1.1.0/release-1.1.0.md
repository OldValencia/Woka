# Woka 1.1.0

**Shipped 2026-12-05.** Every ticket below is done. [Release notes](release-notes-1.1.0.md).

## Scope

The release tickets cover saved GIF timing, viewer resource release during editing, GIF export, the viewer and Settings redesign, chapter editing, and the folder's file operations. Editor lane acceleration, external audio tracks, optional timeline snapping, the editor's audio track choice and exporting one audio track (ME-245) moved to [1.1.7](../../pending/release-1.1.7/release-1.1.7.md) (the author, 2026-12-05).

## Status

✅ done · 📏 measurement first · 📝 draft, research or prototype first · ⬜ specified, not started

| Ticket | Status | Outcome | State |
|---|:---:|---|---|
| [R110-001](tickets/R110-001-save-gif-speed.md) | ✅ | Save and replay an animated GIF's edited speed | Done (2026-11-30) |
| [R110-002](tickets/R110-002-release-viewer-player-under-editor.md) | ✅ | Release the viewer's video player (≥ 1440p) and still (≥ 24 MP) under the editor and restore them on return | Done (2026-12-05); failed save, closed viewer and independent audio not checked by hand |
| [ME-296](tickets/ME-296-render-gif.md) | ✅ | Select up to 30 seconds of an edited video, preview the GIF and its exact size, and save it under a chosen name | Done (2026-12-01, reworked after the author's first check) |
| [R110-005](tickets/R110-005-stream-gif-playback.md) | ✅ | Play a long GIF in the viewer from one forward decode | Done (2026-12-01) |
| [R110-003](tickets/R110-003-viewer-settings-and-video-menus.md) | ✅ | Show file identity and opening-size zoom, reorganize Settings and shorten the video drop-ups | Done (2026-12-04) |
| [R110-004](tickets/R110-004-chapter-lane.md) | ✅ | Edit chapters on their own lane in the video editor, import embedded ones, show them in the viewer and write them on render | Done (2026-12-05) |
| [R110-006](tickets/R110-006-recheck-f5-render-crash.md) | ✅ | Recheck the intermittent native render crash (F5) on the current build | Done (2026-12-05): found and fixed; 0 crashes in 11 runs after, 3 in 11 before |
| [R110-007](tickets/R110-007-editor-return-memory.md) | ✅ | Measure memory and return time around the editor, to decide R110-002 | Done (2026-12-05), table in R110-002 |
| [R110-008](tickets/R110-008-folder-file-operations.md) | ✅ | Confirm Delete, show and cancel long copies, keep a folder alive after a failed file operation | Done (2026-12-05), checked by hand |

Suggested order is R110-001, R110-002, then ME-296. The GIF tickets share an encoder and can be verified in either order.

## Remaining planning

| Item | Next decision |
|---|---|
| [F5](../../pending/video-editor/review-1.0.7.md#f5--the-test-jvm-dies-in-native-ffmpeg-inside-a-renders-decode--fixed-2026-12-05) | Fixed 2026-12-05 (R110-006). |
| Strict native audit | Automated part clean 2026-12-05: `nativeImageAudit` over 11 runs, no missing registration. It showed the image held 6 of the JVM's 173 charsets, without `windows-1251` (external subtitles) or `windows-1252`; the image now includes all (`-H:+AddAllCharsets`, 197.5 → 203.9 MB). The author's pass through the strict image (editor, PiP, GIF export, export with chapters, folder file operations, viewer, CP1251 subtitles) reported nothing missing. Done 2026-12-05. |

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
| 2026-12-05 | Release under the editor by resolution: video from 1440p, stills from 24 MP; never stop independent audio | R110-007: what the viewer holds follows decoded pixels (≤ ~1.5 GiB at 4K HDR, ~1 GiB for 36 MP), not file size |
| 2026-12-05 | Move ME-236, ME-244, ME-220 and the multi-track audio work (R117-001, R117-002) to 1.1.7; keep ME-245 with a track picker and an "apply the editor's changes" checkbox | The multi-track export showed how much audio work remains; 1.1.0 keeps only exporting one track |
| 2026-12-05 | Move ME-245 to 1.1.7 too | Its default track and its "as in a video export" promise rest on R117-001; it is the largest open 1.1.0 ticket |
| 2026-12-05 | Fix F5 in 1.1.0, then run the strict native audit | The crash was in the render's sound path, which `Render video…` takes too; the audit should see the fixed code |
| 2026-12-05 | Build the native image with all charsets | Without them a CP1251 sidecar subtitle cannot be read in the shipped app; ~6 MB is the cost |
