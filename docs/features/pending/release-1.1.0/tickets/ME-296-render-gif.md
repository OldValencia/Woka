# ME-296 — Render a short edited video as GIF

| | |
|---|---|
| **Order** | After the existing video render and copy-dialog flows |
| **Depends on** | [ME-291 / ME-292](../../video-editor/render/tickets/ME-291-render-video.md), [ME-184](../../../implemented/image-editor/tickets/implemented/ME-184-copy-edited-photo.md), [RD-401](../../../implemented/viewer-editor-redesign/tickets/RD-401-ways-out.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Export a short video edit as a standalone animated GIF from `Create a copy…`.

**Why now.** Video render already folds cuts and visual edits. `GifWriter` already streams frames through the bundled FFmpeg palette and GIF encoder. The existing copy dialog can expose GIF alongside its primary video action.

## Steps

1. Update the prototype's [copy dialog](../../../../mockups/design/woka.html#dialogs/copy) and `CreateCopyDialog` with a secondary `Render GIF…` action for video. Show it when the edited result is positive and at most 30 seconds, inclusive. Use the current output size controls and their validation. Mention that GIF has no audio, a limited palette and can be larger than a muted video. Keep the video action primary. Use 30 seconds as the initial limit from the backlog.
2. Add a named `RenderGif` export in the video render package. In `EditorHostControls` and `EditorHostDialogs`, find the GIF export by ID. Use `EditorEngine.timelineMs(document)` with the current session document for eligibility, including unsaved cuts, speed and holds. Keep the existing primary export in `DoneChoices.instead` for render-only inputs. Run GIF through `exportAction` with the chosen dimensions and the same progress and cancel handling as a video copy. In `VideoEditorOutputs.export`, route explicitly by export ID and recheck duration on the export side.
3. Reuse the clip order, source-to-result time mapping and `RecipePicture` drawing from the video encode path. Extract only the shared frame selection and drawing needed by both paths from `FrameRender` and `RenderPace`. Feed `GifWriter` directly from the rendered frames, without an intermediate video. Use a video-only decode for GIF. Preserve crop, output size, per-clip looks, timed markup and the existing video render's colour conversion to display SDR.
4. Sample on the result clock with a first-pass cap of 25 fps (40 ms between samples, aligned to GIF ticks). At each sample, show the frame of the active clip at that time. Keep holds and retimed clips on their result intervals and evaluate timed markup at the sample time. Use only a bounded number of working frames. Derive the last frame's delay from the rounded result end. Export a looping GIF with no audio stream. Reuse the palette chain and ensure an encoder finalisation failure is reported before publishing the file.
5. Write to a scratch file beside the source and publish a numbered `.gif` on success, using the existing target naming and avoiding collisions with concurrent file creation. On cancellation, decode failure or write failure close the decoder, buffers and writer and remove the scratch output. Keep `onSaved` on the successful path so the new GIF appears in the library.

## Files

- `docs/mockups/design/woka/dialogs.js` for the prototype copy dialog.
- Under `shared/src/jvmMain/kotlin/com/woka/feature/editor/`: `shell/{CreateCopyDialog,EditorHostControls,EditorHostDialogs}.kt`, `engine/video/VideoEditorOutputs.kt`, `engine/video/render/{VideoRender,FrameRender,RenderPace,RenderTarget}.kt`, new `engine/video/render/GifRender.kt`, and `save/GifWriter.kt` if the writer needs a direct rendered-frame input.

## Done when

- A UI test in `jvmTest/ui` verifies that the action appears for a short edited result, including a long source trimmed to 30 seconds, and is absent above the limit. `Create copy` and the primary render-only action still produce video.
- A video-to-GIF integration test in `jvmTest/integration` decodes the output and checks clip order, a cut off a keyframe, speed, a hold, timed markup, selected dimensions and the final frame delay. Check total duration against the rounded result duration. A second export chooses a different name, and an interrupted or failed export leaves no output.
- Verify a short HDR source in SDR output and run existing video render, sound-sync and GIF copy tests as regression checks. Check the rendered GIF in Woka and one other player.
- `./gradlew.bat :shared:build` passes.
