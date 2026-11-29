# Viewer and Editor Redesign — 1.0.9

## Goal and status

Build in the app what `docs/mockups/design/woka.html` draws for the viewer and both editors. The
1.0.9 task in `next_steps.md` is the editors' redesign — the current editor did not justify itself
in UX terms — with the viewer brought in line so the two stop diverging. The prototype is the spec
(`feature-docs.md` §6); a disagreement found while building changes the prototype first.

**Status, 2026-11-29: shipped in 1.0.9, moved to `implemented/`.** Every ticket below is done and
checked by the author on screen; RD-801 and RD-802 were small enough to build from their backlog
blocks without a ticket (author, 2026-11-29). The open questions were answered on 2026-11-25
(below). The prototype it was built from —
[`app-prototype`](../app-prototype/app-prototype.md), PT-001…PT-301.

| Part | Status |
|---|---|
| Open questions answered | done 2026-11-25 |
| [RD-101 — Theme colours](tickets/RD-101-theme-colours.md) | **done** 2026-11-25 |
| [RD-201 — Editor frame](tickets/RD-201-editor-frame.md) | **done** 2026-11-25 |
| [RD-202 — Scrub rows and wells](tickets/RD-202-scrub-rows-wells.md) | **done** 2026-11-25 |
| [RD-203 — Styles, Transform, Markup](tickets/RD-203-styles-transform-markup.md) | **done** 2026-11-25 |
| [RD-204 — Frame sets: the strip and the scope line](tickets/RD-204-frame-sets.md) | **done** 2026-11-26 |
| [RD-205 — Straighten](tickets/RD-205-straighten.md) | **done** 2026-11-26 |
| [RD-301 — Timeline](tickets/RD-301-timeline.md) | **done** 2026-11-26 |
| [RD-302 — Clip and Sound tabs, the scope line](tickets/RD-302-clip-sound-tabs.md) | **done** 2026-11-26 |
| [RD-401 — Ways out](tickets/RD-401-ways-out.md) | **done** 2026-11-27 |
| [RD-501 — One transport and the GIF](tickets/RD-501-one-transport-gif.md) | **done** 2026-11-27 |
| [RD-502 — Carousel badges and Original](tickets/RD-502-carousel-badges-original.md) | **done** 2026-11-28 |
| [RD-601 — Fullscreen pill and the compact PiP](tickets/RD-601-fullscreen-pill-compact-pip.md) | **done** 2026-11-29 |
| [RD-701 — Opening size per kind, and one Viewer in Settings](tickets/RD-701-opening-size-viewer-settings.md) | **done** 2026-11-29 |
| RD-801 — Minimum window size, RD-802 — Keep the system awake ([backlog](tickets/backlog.md), no ticket) | **done** 2026-11-29 |

## The spec, scene by scene

| Surface | Scenes in `woka.html` |
|---|---|
| Photo editor | `#editor/photo`, `#editor/crop`, `#editor/frames`, `#editor/gif` |
| Video editor | `#editor/video`, `#editor/audio` |
| Editor dialogs | `#dialogs/copy`, `#dialogs/keep`, `#dialogs/revert` |
| Viewer | `#viewer/photo`, `#viewer/palm`, `#viewer/frames`, `#viewer/gif`, `#viewer/video`, `#viewer/track` |
| Fullscreen, PiP | `#viewer/fullscreen`, `#viewer/pip` |

The library and the viewer's own dialogs are drawn as the app already has them and are not part of
this redesign.

## What changes, by surface

Named by the app's seams as read on 2026-11-25; a ticket re-reads them before it names a file.

**Editor shell** (`EditorScreen`, `EditorRail`, `EditorTopBarControls`, `DoneButton`/`DoneMenu`):
one header — Cancel and undo/redo on the left; the viewer's pill (size, HDR, Info) in the middle;
Original, help, hide-panel (F6), `Create a copy…` and `Done` (orange, dark text) on the right. The
rail becomes tabs at the top of a right-hand inspector, with a scope line above them for video
("Whole video › Clip 2") and for frame sets ("All frames | Frame N"), and `Revert to original…` at
its foot. The picture keeps its place when the editor opens; the panels arrive around it. The room
dims to the editor's palette (`--e-*` in the prototype).

**Inspector controls** (`EditorInspector*`, the `Param*` rows): the scrub row — icon, label, value
field, reset, a detent at the default that the slider sticks to — grouped in wells; segmented
controls with a sliding indicator; style tiles that preview on hover; Auto-enhance; crop shape tiles,
orientation, the straighten dial, rotate and flip; the markup panel (types, text, font, colour,
size, opacity, background, fade for video); the sound panel.

**Video timeline** (the editor's band and bottom panel): transport row (play, time, Split, Audio,
zoom ±), ruler, clip lane with thumbnails, waveforms and trim handles, audio and text lanes,
playhead with scissors, skim preview and badge, snapping with a guide, drop-to-add audio, the clip
context menu, a resizable height.

**Editor dialogs**: `Create a copy` (size presets, Standard colours (SDR), Audio only…), `Keep your
changes?` (Keep editing / Discard / Keep changes), `Revert to original?`, the help sheet; toasts
with Undo and a progress toast with Cancel.

**Viewer** (`MediaViewerToolbar`, `MediaViewerVideoControls`, the frame strip, `MediaViewerCarousel`):
one transport for video, GIF and audio with per-kind right-hand slots, a 32 px round play button and
a fixed-width time label; a GIF gets play/pause, time ↔ frame number, frame step, loop and speed;
`,` and `.` step a frame (GIF always, video paused). Carousel badges (duration, GIF, frame count,
music, edited dot). `Original` in the pill for an edited file — click, hold, `\`.

**Fullscreen and PiP** (`MediaViewerFullscreenControls`, `PipWindowMode`): the pill is size | PiP
without the inert carousel button; PiP drops the size control, keeps a compact transport (no ±5 s,
subtitles or settings), resizes from its free corner at the film's proportions and freely with Alt
— the 1.0.9 PiP items in `next_steps.md`.

**Tokens** (`Theme.kt`, `EditorTokens`): the six colours where the prototype differs from
`Theme.kt` (PT-001's gap list) and the editor's room palette, settled before any surface is built.

## Answered questions (2026-11-25)

1. **Colours** — the author left it to judgement. `Theme.kt` takes the prototype's dark
   `surfaceHover` (white 5.5 %), `textSecondary` (#9A9FAA) and `border` (white 7 %): Theme's own
   dark `textSecondary` (#515764) is darker than its `textTertiary` (#838893), an inverted
   hierarchy, and its 2 % hover and 3.9 % hairline barely show. The prototype takes Theme's `danger`
   (#FF5C5C / #E5484D, near Apple's system red; the prototype's pastel came from an abandoned first
   palette). `accentEditor` stays #FF9F0A as a fill in both themes; light gets a text tone, #AD6500,
   because #FF9F0A text on white is 2.1 : 1. The prototype's extra colours (`surfaceRaised`,
   `accentEditorSoft`, `canvas`, `glass`, `sound`, the room's `--e-*`) join Theme in the ticket that
   first draws them — the room `--e-*` in RD-201 (`core/ui/theme/EditorRoom.kt`), `sound` in RD-301,
   the rest with the viewer (re-cut when RD-101 was written, `tickets.md` §4).
2. **Tabs.** The tab is **Transform**, not Crop — crop is one action, Transform the family: crop,
   straighten, rotate, flip. Resize goes to `Create a copy`'s size; **HDR goes to saving** —
   `Create a copy` offers Standard colours (SDR) for an HDR file, photo or video — and Settings →
   Editor keeps a switch that turns the HDR option off for anyone who does not need it. Cover goes to
   the clip menu. Prototype updated: the tab reads Transform; the SDR switch shows for HDR media only.
3. **A separate `Create a copy…` button**, no `Done ▾` menu — a drop-down menu is bad UX.
4. **Order in 1.0.9:** the editors, then the viewer (it ships in 1.0.9), then the zoom/size block.
   The keep-awake fix for fullscreen ships in the same release.
5. **Per-kind size:** discussed 2026-11-29 — nothing remembered between files, Pictures and Videos
   each `Fit | Fill` (Fit), small pictures at actual size unless `Enlarge small pictures`, one
   `Viewer` category in Settings. See RD-701.
6. **Primary button in dialogs:** by context — the editor's orange with dark text in the editor
   (as `Done`), the app's accent over the viewer and the library. The prototype already draws it so;
   the `#FFB34C` noted in PT-001 is never drawn (checked 2026-11-25) and its tokens are removed.

**Also settled:** narrow windows are capped. The editor's header stops overlapping at 1024 px (the
pill with HDR met `Original` at 960 px, measured 2026-11-25), so the window's minimum becomes
1024 × 700 (RD-801).

## Decision log

| Date | Question | Choice | Why |
|---|---|---|---|
| 2026-11-25 | What the redesign builds from | `woka.html`, scene by scene | The author: the prototype is the target design; it replaced `FINAL_design_mockup.html` (PT-301) |
| 2026-11-25 | One viewer per media kind | No — one shell, per-kind slots | `app-prototype.md`; the code already models it (`ViewerMedia`, `FrameStripModel`) |
| 2026-11-25 | Frame strip position | Left, in viewer and editor | `app-prototype.md`; the picture must not move on entering the editor |
| 2026-11-25 | Play button | One 32 px round knob in viewer and editor | PT-002, accepted by the author |
| 2026-11-25 | How the tickets are cut | One surface per ticket, end to end, after the open questions | `tickets.md` §4; the questions decide what several surfaces contain |
| 2026-11-25 | Colours that differ between the prototype and `Theme.kt` | Theme takes the prototype's dark hover, secondary text and border; the prototype takes Theme's danger; editor orange gets a light text tone | Readability: Theme's dark secondary/tertiary are inverted, its hover and hairline barely show; the prototype's danger was a leftover |
| 2026-11-25 | Name of the crop tab | Transform | The author: crop is one action, Transform is the family |
| 2026-11-25 | Where HDR goes | Saving (`Create a copy`), with a Settings switch to hide it | The author |
| 2026-11-25 | `Done ▾` menu | Replaced by a separate `Create a copy…` button | The author: drop-down menus are bad UX |
| 2026-11-25 | Order in 1.0.9 | Editors, viewer, then zoom/size; keep-awake in the same release | The author |
| 2026-11-25 | Dialog primary colour | Editor orange in the editor, app accent elsewhere | Matches `Done` in the editor and the app's accent elsewhere; already so in the prototype |
| 2026-11-25 | Minimum window size | 1024 × 700 | The author allows a cap; 1024 px is where the editor header stops overlapping |
| 2026-11-25 | Where the prototype's extra colours land | In the ticket that first draws them (RD-201, RD-301), not RD-101 | `tickets.md` §4: in RD-101 nothing would read them |
| 2026-11-25 | Resize, HDR, Cover until their new homes | Leave the tabs in RD-201, unreachable until RD-401 / RD-301 | The author: 1.0.9 ships only whole, no stopgaps |
| 2026-11-25 | Crop and Transform | One Transform tab in RD-201: crop frame, Crop's rows, then rotate/flip | The author |
| 2026-11-25 | Straighten | Its own block, RD-205 — a new engine feature, not part of RD-203's panels | The author |
| 2026-11-25 | Transform on open | The crop frame at the whole picture, nothing written until a drag | The author: Done right after must not crop |
| 2026-11-25 | Styles' groups | One row of four tiles each, with ← / → | The author: the strips showed two previews at a time |
| 2026-11-25 | Styles' content | The app's: Undertone, Look, Palette, Intensity, Vividness, Brightness — in the prototype's form | The author |
| 2026-11-25 | Ticket size | A backlog block is one ticket, built whole | The author: «не разбивай тикет на меньшие тикеты» |
| 2026-11-25 | Editor orange in the light prototype | `--accent-editor` back to #FF9F0A as the fill; new `--accent-editor-text` #AD6500 for text and focus | Answer 1; the prototype had #AD6500 on its fills too (edited dots) |
| 2026-11-26 | Click on a frame in the editor | Walks to the frame; scope changes only on the switch | The author: switching scope on click is a hidden action |
| 2026-11-26 | All frames' consequence line | Only when it would replace other frames' own edits | The author |
| 2026-11-26 | Frame strip restyle | Viewer and editor together, one component in two colour sets | The author; the strip must not change on entering the editor |
| 2026-11-26 | Film's scope line | In RD-204 with the frame set's, `Whole video › Clip N` | The author |
| 2026-11-26 | GIF in the editor | Edited whole, no scope (ME-138); the viewer's transport and the frame strip, in the room's colours — in the app with RD-501 | The author: a per-frame edit on an animation is a flicker; the editor should still let one stop on a frame |
| 2026-11-26 | Straighten's output size | Real pixels only: the largest picture of the same shape the turned one fills, nothing scaled up | The author |
| 2026-11-26 | Straighten and a later flip | The angle belongs to the original and folds before every turn and flip; the dial keeps its value | The author: no control rewrites another's value |
| 2026-11-26 | Straighten's range | ±45°, the prototype's dial | The backlog's ±15° misread the prototype |
| 2026-11-26 | Music lane, drop-to-add, Detach sound | Not in 1.0.9; with ME-244 / ME-242 (1.1.0) | The author: the engine mixes no outside sound; the prototype keeps it in `#editor/audio` only |
| 2026-11-26 | Markup on the timeline | A lane, a bar per shape (untimed across the film), drag and edges with snapping | The author |
| 2026-11-26 | Skim | Line and a badge with the nearest filmstrip still; the canvas does not seek | The author: a seek per hover costs a heavy HEVC's pre-roll |
| 2026-11-26 | Timeline readout | `m:ss:ff`, no frame-step buttons | The author: frame accuracy kept, keys still step |
| 2026-11-26 | A click on a clip | Selects it (no seek); from Transform/Markup opens Clip, on its wave opens Sound; clip tabs go | The author: as the prototype |
| 2026-11-26 | Trim handles | On the selected clip in every tab; trimmed source dimmed only during an outer-end drag | The author |
| 2026-11-26 | The clip bar | A context menu: the prototype's plus Duplicate and Join; ❄ into the menu; speed to RD-302 | The author |
| 2026-11-26 | Resetting the cut | `Undo all cuts` in the empty-place menu; right-click opens the menu | The author |
| 2026-11-26 | Wave and height | Wave always in each clip (speaker toggle removed); height in `settings.json` | Left to judgement by the author |
| 2026-11-26 | Clip speed row | 0.25–4×, log track, 1× at the centre, the old detents | The author; the prototype's 0.25–3× linear row corrected |
| 2026-11-26 | Ways out (RD-401) | `Done` confirms with the size (photo), a film's only confirms; SDR only in `Create a copy`; frame as PNG; Revert irreversible; no SDR switch in Settings; `Audio only…` disabled until ME-245 | The author |
| 2026-11-27 | SDR in `Create a copy` | No switch: a copy follows the pill's colour mode, with a note when that retones the picture | The author: every encode is SDR with the screen's tone map; a separate switch moved nothing for a photo and only a cuts-only film for a video |
| 2026-11-27 | `Custom` limits | Photo 1–16384 px a side; video even, within 4096 × 2304; enlarging allowed | The author |
| 2026-11-27 | `Create a copy` and the editor | The editor stays open; the progress toast reports over it | As the prototype; only a `RenderOnly` file's `Done` closes first |
| 2026-11-27 | GIF Loop | On at every open, not remembered; the file's repeat count is not read by the clock; Off stops on the last frame | The author: a GIF is a looping picture; finite ones are not met in practice |
| 2026-11-27 | GIF speed | `PlayerSpeedSlider` in a popover, the animation's own value, 1× at every open in viewer and editor; kept as an edit in 1.1.0 | The author: no saving yet, many tickets left |
| 2026-11-27 | Loop On colours | Viewer accent on `accentSoft`; editor in the room (`accentText` on `accentFill`, seek `accent`, the timeline's knob) | The prototype's accent-on-`accentEditorSoft` was an accident of `button.selected` |
| 2026-11-27 | Transport time labels | 15 sp, the prototype follows (15 px, 60 px fixed width) | The author: at 13 the label read as a caption |
| 2026-11-27 | GIF speed scale | 0.25–5×, two log halves with 1× at the centre, detents 0.5…5×; the film's slider stays 0.5–2× | The author, after trying 0.5–2× |
| 2026-11-27 | GIF into the editor | Frame, play/pause, Loop and the label's mode carried; speed starts at 1× | The author |
| 2026-11-26 | Markup and a clip | Markup is the whole film's: opening it clears the clip, a shape is a crumb; a clip's stored markup left to the readers | The author: as the prototype; the Markup lane is in film time |
| 2026-11-28 | A film's `Original` in the viewer | The same moment without the look; cuts, speed and sound stay | The author: as the editor's `Original`; no seek into the uncut source |
| 2026-11-28 | The editor's `Original` | The prototype's: click toggles, hold, `\`, the label, Esc — one control with the viewer's | The author; RD-201 had kept it hold-only |
| 2026-11-28 | An animation's carousel badge | The file's format, from its extension (`GIF`, `WEBP`) | The author |
| 2026-11-28 | A cut film's carousel length | The result's length, as the transport reads it | The author |
| 2026-11-28 | PiP resize | All four corners and sides, the opposite one anchored; the film's ratio, Alt frees it; no setting | The author |
| 2026-11-29 | Size between files | Nothing remembered; each file opens at its kind's default; `Remember zoom & size` and the default zoom % removed | The author: a 300 % zoom or a film's Fill leaking onto unrelated files is unacceptable; Photos and others always open whole |
| 2026-11-29 | Opening defaults | Pictures and Videos, each Fit or Fill, default Fit; no Actual; no short-video/film boundary | The author: Actual opens a large file at an absurd zoom |
| 2026-11-29 | Small pictures | Actual size unless `Enlarge small pictures` (off) | The author: as Photos |
| 2026-11-29 | Settings layout | One `Viewer` category for Media Viewer, Video Player and PiP | The author: two categories read as two windows for one |
| 2026-11-28 | Windows' own resize on the fullscreen window | Off; Woka's handles in PiP only, into PiP by the button alone | The author: Windows keeps no ratio, and two mechanisms on one edge fight |
