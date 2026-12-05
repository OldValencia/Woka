# R110-007 — Measure memory and return time around the editor

| | |
|---|---|
| **State** | Specified, measurement only |
| **Order** | Before [R110-002](R110-002-release-viewer-player-under-editor.md), which it decides |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Measure what keeping the viewer's player under the editor costs, so R110-002 is built only if it pays.

## Steps
1. On a 1080p H.264 and a 4K HEVC film, run open video → Edit → leave twice: once paused and once playing.
2. Record:
   - Private Bytes, peak and settled, at each stage;
   - the time from leaving to the first correct frame;
   - the position after return.
3. Repeat for `Done` after a timeline change and with PiP active.
4. Use R110-002's code map for the ownership points (`EditorPauseEffect`, `rememberViewerVideoState`, `PipManager.releaseState`).

## Done when
- The measurements are a table in R110-002, with scenarios for `ViewerUnderEditorUiTest` and a decision on whether releasing the player pays.
