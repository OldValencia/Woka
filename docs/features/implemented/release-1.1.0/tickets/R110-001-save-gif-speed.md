# R110-001 — Save GIF speed as an edit

| | |
|---|---|
| **Status** | Done (2026-11-30). Manual verification confirmed by the author. |
| **Order** | Suggested first in 1.1.0 |
| **Depends on** | [RD-501](../../../implemented/viewer-editor-redesign/tickets/RD-501-one-transport-gif.md), [ME-138](../../../implemented/image-editor/tickets/implemented/ME-138-gif-carrier.md), [ME-184](../../../implemented/image-editor/tickets/implemented/ME-184-copy-edited-photo.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Make speed a whole-animation edit for animated GIFs, with undo, saved playback in Woka and baked timing in a finished GIF copy.

**Why now.** RD-501 already supplies the slider, clock and frame strip. `Done` writes a GIF recipe, and the existing clipboard bake can encode all frames. `Create a copy…` currently goes through the still-photo exporter, so it also needs to reach the GIF bake.

## Steps

1. Define a GIF timing operation in the existing `ToolOp` payload. Read it from the animation-wide `EditDocument`, including a pending slider preview. Use the current 0.25–5× range from `FrameSpeedScale`. Read absent, malformed or unsupported values as 1×. Returning to 1× removes the operation. Recognise it as timing in the raster fold so a timing-only edit leaves pixels and output dimensions unchanged.
2. Wire `EditorScreen` → `EditorFrameBand` → `EditorAnimationBand` and `FrameSpeedPopover` to preview and settle the operation through `EditorSession`. A drag previews live and settles as one undo step. Undo, redo, reset and reopening derive the slider value from the session document. Start from the GIF's saved value when present. Retain the session-only slider behaviour for animated WebP and for speed changes made in the viewer.
3. Derive effective GIF frame delays from the original delays and the edit factor. Share the timing calculation between editor playback, viewer playback and the GIF bake. Quantise the edited timing to GIF's 10 ms units and distribute rounding over the cumulative timeline. Apply the 20 ms minimum used by Woka's current playback so an exported copy reopens with the same effective timing. At the minimum, preserve each frame and accept the reachable speed. Use the resolved delays once in the clock, time labels, seek preview and encoder. Keep the viewer's temporary speed as a separate multiplier and preserve the existing frame stepping and Loop behaviour. In Woka, `Original` uses the original timing while held.
4. Keep the operation in the existing GIF recipe on `Done`. Read the saved timing through the still-edit seam (`StillEdits`, `RecipeStillEdits`) when `rememberFrameStrip` builds the GIF timer model. Key the timing read on the existing media reload signal, so saving or reverting refreshes the mounted viewer for the same path. Use the same stored edit when the editor opens that file again.
5. Route GIF `Create a copy…` through `bakeGif` from `ImageEditorOutputs.export`, with the current session recipe and chosen output size. Reuse the same baked timing for the existing edited-file clipboard path. Make the finished copy use a fresh filename beside the source and clean up partial output on cancellation or failure. Preserve frame order, transparency and the GIF's file loop count.

## Files

- Under `shared/src/commonMain/kotlin/com/woka/`: `feature/editor/core/EditorSessionEdits.kt` if needed for a settled reset, `core/ui/image/StillEdits.kt`, and a new shared GIF timing helper under `core/data/`.
- Under `shared/src/jvmMain/kotlin/com/woka/`: `feature/editor/engine/image/{EditorAnimatedProxy,ImageEditorEngine,ImageEditorOutputs,RasterFoldOrder,RecipeStillEdits}.kt`, `feature/editor/shell/{EditorScreen,EditorFrameBand,EditorAnimationBand}.kt`, `feature/editor/save/{BakeGif,GifWriter}.kt`, `feature/viewer/shell/frames/{FrameStripState,FramePlayback}.kt` and `feature/viewer/video/{FrameTransportBar,FrameSpeedPopover,FrameSpeedSlider}.kt`.

## Done when

- `ui/EditorGifTransportUiTest` covers one drag, one undo and redo, 1× reset, and the existing frame stepping. Animated WebP retains its current behaviour.
- `integration/GifRecipeFramesTest` and `integration/CopyGifTest` cover a timing-only edit, a file with varied frame delays and a very short frame, and a copy reopened through the decoder. The saved source keeps its original GIF frame delays in the file. The finished copy carries the resolved delays in its GIF frames and applies them once when reopened.
- Manually verify `Done`, returning to the mounted viewer, reopening the editor, `Original`, and `Create a copy…` on a GIF that already carried a visual edit. Check the copied animation in a second player.
- `./gradlew.bat :shared:build` passes.
