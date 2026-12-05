# ME-244 — Add external audio tracks to the video timeline

| | |
|---|---|
| **State** | Specified, playback and export parity first |
| **Depends on** | [ME-233 audio across joins](../../video-editor/playback/tickets/ME-233-sound-across-a-join.md), [ME-241 source audio row](../../video-editor/audio/audio.md#36-the-waveform-is-a-peak-file-computed-once) |
| **Feature** | [Woka 1.1.7](../release-1.1.7.md) |

**Goal.** Add one or more audio files on their own rows under the video strip and mix them with the movie's existing sound. The source audio row is the first audio track. Users work with audio on the rows below the picture strip.

## Workflow

1. Use `Add audio…` in the audio area to pick a file and place it on a new row at the playhead. Show its filename and waveform. Select the entry to move it, trim either edge, adjust gain or remove it. Each committed action participates in the existing undo and redo history. Keep the source track synchronized with picture edits using the existing behavior.
2. Lay out all rows on the same result clock. When the external audio extends past the last video frame, the first-pass proposal is to play up to the end of the video. Keep the source file and its stored trim intact so a later change to video length can expose more of the entry. An external entry can play across reordered clips, picture joins and freeze holds.
3. Save each entry's file reference, source interval, result start and gain in the video recipe. Use a relative reference for audio beside the video, and an absolute path otherwise. On reopen, keep a missing file's row and show which file is missing. Allow replacing or removing the reference while retaining the rest of the edit. Propose continuing preview with the available audio and requiring the missing reference to be resolved or removed before export.

## Playback and export

- Use one bounded PCM mixer for preview and render. First deliver one external track over the source sound through the full flow: add, move, trim, seek, save, reopen and export. Compare preview with the reopened and exported audio before extending the same flow to overlapping external rows. Reuse the clip audio timing in `AudioSplice` and the render gain and fade behavior in `RenderSound`. Normalize incoming PCM to the mix format, use absolute result sample positions, and trim or pad each contribution at its planned boundaries.
- Reset source, buffer and filter state on seeks and edits to the timeline. Use incoming timestamps to align the first sample after a seek. Keep monitoring volume independent of authored gain. Choose and verify the overload behavior with overlapping loud inputs before enabling the feature. Start from the [November 10 mix probe](../../video-editor/audio/audio.md#me-244--mixing-external-audio).
- `Done` preserves the edit for the viewer and the reopened editor. `Create a copy…` bakes the mix into a standalone video. Carry the same mix into [ME-245 audio export](../../release-1.1.0/tickets/ME-245-export-edited-audio.md) when both features are available. The release scope of ME-244 is adding, moving, trimming and mixing external entries. Split and speed controls for audio entries belong on those same rows and can be scoped separately.

## Done when

- Add, move, trim and adjust external audio on a video with sound and a video without sound. Verify undo/redo, overlapping tracks, save/reopen and playback of a finished copy with the original external files moved away.
- Compare preview and rendered PCM for start offsets, gain, joins, speed changes in the picture, freezes and the last video frame. Seek into an overlap and across a cut, then compare with continuous playback at those positions. Verify long runs with bounded buffers and exercise the agreed overload behavior.
- Move an external audio file and verify the planned missing-file behavior in the editor, viewer and export. Replace or remove the reference and verify playback and export recover. Moving a video and its sibling audio file together preserves the relative reference.
