# Woka 1.1.0

## Scope

The implementation tickets cover saved GIF timing, releasing the viewer's video resources while editing, exporting a short edited video as a GIF, and bringing the revised viewer and Settings prototype to the desktop app. Further candidates stay in the release planning backlog until selected.

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R110-001](tickets/R110-001-save-gif-speed.md) | Save and replay an animated GIF's edited speed | Specified |
| [R110-002](tickets/R110-002-release-viewer-player-under-editor.md) | Release the viewer's video resources and restore playback on return | Specified, measurement first |
| [ME-296](tickets/ME-296-render-gif.md) | Export a short edited video as an animated GIF | Specified |
| [R110-003](tickets/R110-003-viewer-settings-and-video-menus.md) | Show file identity and opening-size zoom, reorganize Settings and shorten the video drop-ups | Prototype complete, desktop implementation pending |

Suggested order is R110-001, R110-002, then ME-296. The GIF tickets share an encoder and can be verified in either order.

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-11-27 | Treat GIF editor speed as a saved edit | Undo, the Woka viewer and finished copies need to reflect the edit |
| 2026-11-27 | Measure releasing the viewer's player under the editor | The paused viewer keeps video resources while the editor decodes independently |
| 2026-11-29 | Use the current copy dialog as the entry point for ME-296 | RD-401 moved secondary exports out of the old `Done ▾` menu |
| 2026-11-29 | Group window options under Viewer and playback options under Playback | The prototype keeps opening size and filmstrip separate from viewing progress and stream preferences |
| 2026-11-29 | Snap the zoom track to the file kind's opening preset | Each kind already has a Fit/Fill default, and Actual remains a selectable preset |
