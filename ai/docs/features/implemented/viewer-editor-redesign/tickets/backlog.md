# Viewer and Editor Redesign — backlog

Blocks are promoted into ticket files when they are next, re-cut against the tree as it then is
(`tickets.md` §1, §4). No file lists here. The feature doc's questions were answered on
2026-11-25; RD-101…RD-701 are tickets, RD-801 and RD-802 were built without one. Nothing is left. Each block is promoted and built
whole — the author's call, 2026-11-25 (`tickets.md` §4a waived).

## Release tail

### RD-801 — Minimum window size
The window cannot be made smaller than 1024 × 700 — the width where the editor's header stops
overlapping (measured in the prototype, 2026-11-25). It shrank to 800 × 580.
**Done 2026-11-29, no ticket** (author: too small for one): `MIN_WINDOW_WIDTH` / `MIN_WINDOW_HEIGHT`
in `desktopApp/…/WindowDefaults.kt`, read by `window.minimumSize` and the first-launch size.

### RD-802 — Keep the system awake in fullscreen
While a film plays in fullscreen (not exclusive fullscreen, so the OS does not know), Windows must not
sleep or blank the screen; released on pause, exit or close. Other platforms where the API allows.
From `next_steps.md` 1.0.9; a small task in the same release.
**Done 2026-11-29, no ticket.** Widened by the author: a video playing **anywhere** — viewer,
fullscreen, PiP, editor — keeps the screen on; a playing track keeps only the system up, the screen
may go dark. Windows only (`SetThreadExecutionState`); other platforms are not built. `KeepAwake` in
`core/system/` holds one claim per player and tells Windows the strongest.
