# Video editor — the 1.0.7 review of the base

`next_steps.md` §1.0.7, first item: before anything new, every step of the base 1.0.6 built is
checked against its tickets. **The result is a list of findings; what needs work becomes tickets
before the rest of 1.0.7.** Done 2026-11-10 in one sitting; F1 and F3 were fixed the same day
rather than ticketed, since the fix turned out to be one rule in the fold and two reads.

## Areas

| # | Area | State |
|---|------|-------|
| 1 | Architecture — session, layers (film / clip), recipe fold, engine, the shell ↔ video seam | **done** — F1, F2, F3. The shell names no tool id and branches on no `MediaKind`; the video engine names only Trim, Sound, Cover and Resize, whose meaning (time, sound, cover, render size) is the engine's |
| 2 | Tool isolation — manifest, schema, pure `stage()`; no tool knows another; no special cases by id in the shell | **done**, clean. Every `stage()` is pure. One tool knows another: Cover reads `TrimTool.clipsIn` to pin itself to a clip (1.0.6 review). The shell's film rules go by `ToolDomain`, never by id (`FilmScope.kt`, `EditorBottomPanel.kt`) |
| 3 | Undo — every user action one Ctrl+Z / Ctrl+Y step; nothing changes the document past history | **done**, clean. Every write goes through `record`; the strip's delete, duplicate, join, split, freeze, reorder and reset select inside their own step; a revert restarts the line on purpose (ME-107). One path skips history and is never called in the app — `EditorTimelineScope.select`, kept as the test fake's hook |
| 4 | Save and read — what is written reads back the same in editor, player, grid, hover preview, render; old edits open | **done** at the composition level: the editor, `RecipeVideoEdits` (player, PiP, grid, poster) and `VideoRender` all compose `shared + own` and fold it, and diverged only on the open clip — F1. The carriers themselves were not re-read; the 1.0.6 review covered them on 2026-11-05 |
| 5 | Join playback, sound, render — against their tickets | **done** for sound (F3) and for what the render composes. Join playback and the render's encode were not re-read; the 1.0.6 review covered them on 2026-11-05 |

## Findings

### F1 — a clip's own picture op was applied on top of the film's, but shown alone while the clip was open — **fixed 2026-11-10**
Film with Adjust exposure 0.5 for the whole film; select a clip, set its Adjust to 0.8.
- While the clip was open the document was `[adjust 0.8]`: `commitPending(Single)` drops every
  `adjust` op, the film's included.
- Deselected, in the player, the grid and the render, it was `[adjust 0.5, adjust 0.8]` —
  `base.ops + own` everywhere — and `fold` applied both. Reopened, the picture was the stacked one
  while the panel showed 0.8.
- And while that clip was open, **every other clip lost the film's Adjust**: `ClipLooks` took the
  shared layer as `document − own`, and the document no longer held the film's op.

Confirmed by a probe test (removed). **Decision (author, 2026-11-10): the clip's op replaces the
film's.** The trade-off accepted: a later change to the film's Adjust does not reach a clip with
its own.

**Fix.** `fold` keeps only the last op of each `Single` tool (`FoldLayers.kt`, `lastOfEachSingle`);
every composition puts the clip's half after the shared one, so the clip's wins wherever the two
meet — editor, player, grid, render, a GIF's frames alike. `ClipLooks` is handed the session's
shared layer (`EditorSession.sharedOps`) instead of subtracting, and shows a drag in flight on
other clips only when the shared layer is what is being dragged. Files written by 1.0.6 now render
as they were edited. Tests: `ClipLayeringTest`.

Markup is `Single` too — one op holds every shape — so a clip's own markup now replaces the
film's on that clip, as it already did on screen while the clip was open. Its op was seeded from
the film's shapes when the panel opened, so the film's shapes are in it; a film shape added after
that does not reach the clip.

### F3 — the same split broke a clip's own sound, the other way round — **fixed 2026-11-10**
Sound **multiplies**: the film's mute, volume and fades over the whole timeline, times the playing
clip's own (ME-240; `soundGain`, `VideoRender`, `MixClipSound`).
- Opening a clip under a film with Sound, the panel showed the **film's** values, and changing one
  copied all of them into the clip's op — film at 50 % and a clip nudged to 60 % played at 30 %, a
  2 s film fade-in was applied twice on the first clip.
- While the clip was open, `MixClipSound` found no film op (`document − own` again) and played the
  clip's alone.

**Fix.** `ToolManifest.multipliesShared` (true for Sound): on an open clip such a tool's panel
reads and writes from the clip's own work alone (`EditorSession.panelDocument`), so it starts at
the defaults. `MixClipSound` takes the film's half from `EditorTimelineScope.sharedOps`.

### F5 — the test JVM dies in native FFmpeg inside a render's decode — **fixed 2026-12-05**
Found 2026-11-10 in a full `:shared:build`: twice in about eight runs, once with a dump
(`shared/hs_err_pid30068.log`). `EXCEPTION_ACCESS_VIOLATION` at pc 0 in `avutil-60.dll`, under
`avcodec_send_packet` ← `FrameRender.recordClips` ← `FreshFrameGrabber.grabFrame`, in
`RenderSoundSyncTest` "cuts off keyframes keep the sound as long as the picture" — a cut render,
no area, no markup. The rerun passes. No native frames in the dump, so the cause is not known;
the next step is to run that test alone in a loop until it fails, then narrow it.

**Again 2026-11-21:** two full runs in a row died the same way (`avutil-60.dll+0x4fe03`,
`hs_err_pid3468` and `hs_err_pid23604` in `shared/`, `DoviFrameGrabber` on the stack in one); the
third passed, 1746/0. Alone three times and with every other render test it passes — so it needs
something an earlier test leaves behind, about 320 tests into the suite, not only a loop of the
test. The path is `Render video…` in the app, where it would take the process down. Briefly tracked
as ST-007 in the startup feature before it was moved back here.

**Rechecked 2026-12-05 ([R110-006](../../implemented/release-1.1.0/tickets/R110-006-recheck-f5-render-crash.md)).**
JBR 25.0.4.1, FFmpeg 8.1.2 with JavaCV 1.5.14, one run after another:

| Run | Times | Native crash |
|---|---|---|
| Full `:shared:jvmTest --rerun` | 5 | 1 — the 4th, at 84 s, in `VideoRenderTest` "a clip's own look renders on that clip alone" (`hs_err_pid18280`, `avutil-60.dll+0x4fe03`) |
| `RenderSoundSyncTest` alone | 3 | 1 — the 1st, within 5 s; no `hs_err`, Windows logged `java.exe` `0xc0000005` at offset `0x0` |
| `VideoRenderTest` alone | 3 | 1 — the 2nd, in "a clip's own look…" (`hs_err_pid2736`, `avutil-60.dll+0x4fd53`) |

- **It does not need an earlier test.** Two of six runs of one class alone died. The 2026-11-21
  reading, "something an earlier test leaves behind", does not hold.
- **Where, by the loaded `avutil-60.dll`'s export table:**
  - `+0x4fe03` is `av_refstruct_replace` + 0x63, with `pc` 0, a call through a null function
    pointer, reached from `avcodec_send_packet`;
  - `+0x4fd53` is `av_refstruct_unref` + 0x23, a write, reached from `avcodec_free_context` ←
    `FFmpegFrameGrabber.release` ← `DoviFrameGrabber.release` ← `FreshFrameGrabber.stop` ← `encodeClips`.

  Both count references on one of the decoder's reference-counted objects, which fits an object
  freed before its last reference was dropped. That is a reading of two addresses, not a proof.
- **All seven dumps since 2026-11-10** carry the same FFmpeg build. Six are at `+0x4fe03` in
  `avcodec_send_packet`, the new one at `+0x4fd53` in `avcodec_free_context`. Only two tests ever
  died: `RenderSoundSyncTest` "cuts off keyframes…" and `VideoRenderTest` "a clip's own look…",
  both in a render's `encodeClips` (decoding in `recordClips`, or the grabber's `stop` after it).
- **`FreshFrameGrabber` on every stack singles nothing out:** every picture Woka decodes goes
  through it — the viewer's player, previews, thumbnails, the render and the GIF export.

**Cause and fix (2026-12-05).** Found by repeating parts of a render in one JVM until it died,
each variant in its own JVM (TEMPORARY probes, removed since):

| Repeated | Iterations | Died |
|---|---|---|
| A whole render of the three cuts | 3 × 400 | every JVM, at 8–66 |
| `encodeClips` alone | 3 × 400 | every JVM, at 38–104 |
| A copy of `recordClips` | 2 × 400 | both, at 43 and 56 |
| The same copy without its sound | 2 × 400 | none |
| The same copy without `RenderAudio.padTo`'s silence | 1 × 400 | none |
| The cuts decoded, no recorder | 6 × 3,000 | none |
| The cuts decoded and encoded, every sound frame as decoded | 3 × 400 | none |
| With JavaCPP's pointer GC off (`nopointergc`, the deallocator thread confirmed absent) | 3 × 400 | 3 of 3 |

The mechanism, read in JavaCV 1.5.14's sources and confirmed by reading both objects' private
pointers around the calls:

1. `FFmpegFrameRecorder.recordSamples` keeps a pointer to the last buffer it was given
   (`samples_in`). For a direct buffer that pointer is **the caller's memory**: here, the
   grabber's converted sound (`samples_ptr_out`).
2. Given an array-backed buffer next that fits, it writes it **into that kept pointer**
   (`samples_in[i].position(0).put(b.array(), …)`). The probe saw the silence land at the
   grabber's buffer address.
3. The grabber `av_free`s that buffer and allocates another on every sound frame: its check
   compares the input's plane count with the output's (`samples_buf.length != planes_out`,
   2 against 1 for stereo AAC into interleaved 16-bit), which is always true.
4. So `padTo`'s silence, written after a decoded frame, could land in a block FFmpeg had
   already handed to something else. Zeros over a function pointer give exactly the crash:
   `pc` 0 inside `av_refstruct_*`.

The test JVM's two crashing tests were the ones with several cuts, whose sound is padded
between clips. `Render video…` in the app takes the same path; the author never saw it there.

**The fix** is in `RenderAudio.count`: every block is copied into an array of the render's own
before the recorder sees it, so the pointer the recorder keeps is to its own copy. Guarded by
`RenderAudioTest`, which fails on the old path ("a direct buffer reached the recorder"). After
the fix, nothing died: the copy, `encodeClips` and the whole render, 3 × 400 each.

### F2 — `EditorSession.reset()` has no caller outside tests — minor, left
`EditorSessionResets.kt:19`. Only `EditorSessionTest` calls it.

## Observations (not defects)

- The session is two state machines in one class: the frame walk (a history per frame, for a GIF
  and a still) and the film's one linear line (`FilmLine`, `SessionShot`). The film rides on the
  frame structures — `FrameEdit.history` is kept but never read on a film — and branches on
  `film.linear` in `commit`, `moveTo`, `pasteOnClip`, `revertedToOriginal`.
- A layer's own half is recovered by list subtraction (`ops - base.ops.toSet()`), so an own op
  equal to a shared one vanishes from the delta. Harmless since F1: the two drew the same picture.
- Undoing the deselect a whole-film tool made on opening (Crop, Transform, Resize, Cover) leaves
  that tool open with the clip selected again. Its op still goes to the shared layer
  (`film.sharedTools`), so nothing is mis-written; only the "no selection under a whole-film tool"
  look is broken until the tool is reopened.
- `RenderTarget.kt:84` spells `"resize"` where everything else says `ResizeTool.manifest.id`.
- `rememberEditScope` makes the session linear in a `LaunchedEffect`, after the first composition;
  nothing can be edited before it runs, so it holds — but the rule lives in a comment.
