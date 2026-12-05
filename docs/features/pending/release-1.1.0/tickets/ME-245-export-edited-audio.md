# ME-245 — Export an audio track to a file

| | |
|---|---|
| **State** | Draft, format research first |
| **Depends on** | [ME-240 sound edits](../../video-editor/audio/audio.md), [ME-291 video render](../../video-editor/render/tickets/ME-291-render-video.md), [RD-401 copy dialog](../../../implemented/viewer-editor-redesign/tickets/RD-401-ways-out.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Export one audio track of the current video, picked in the dialog, as a standalone file in a format the user chooses. It goes out either as the edit made it or as it is in the file.

## Decided (the author, 2026-12-05)

- **The track is picked in the `Export audio…` dialog** (`Export` → `Export audio…`, beside `Done`). The editor gets its own track dropdown only in 1.1.7 ([R117-001](../../release-1.1.7/tickets/R117-001-pick-the-edited-audio-track.md)), so this dialog lists the tracks itself. The default is the track the editor plays.
- **A checkbox decides whether the editor's changes apply.** On: the timeline's cut, order, speed, silence on holds, gain, mute and fades apply to the picked track, and the result matches the sound a video export of the edit would carry. Off: the whole track goes out as it is in the file.
- Everything else audio — external tracks (ME-244), snapping (ME-220), lane decoding (ME-236), and the editor's track choice and multi-track video export (R117-001, R117-002) — moved to 1.1.7.

## Research

- Start with MP3 as a candidate for an everyday listening copy, FLAC for lossless output, and M4A for the previously measured AAC and ALAC paths. Check which combinations the bundled build can write reliably and which reopen in Woka and in Windows players. Compare output size and elapsed time on the same source. Include stereo, multichannel and higher-bit-depth inputs. Record the decoded sample rate, channel layout and bit depth so the format label and any conversions are accurate.
- Choose the initial format list, default format and quality defaults from those results. Decide whether the first dialog needs a quality control. Show user-facing format names and file extensions. If both AAC and ALAC ship in M4A, make their quality difference visible in the choice labels.
- Use the [November 10 extraction probe](../../video-editor/audio/audio.md#me-245--extract-edited-audio-to-m4a) as the baseline. It verified whole-track AAC and ALAC copy to M4A, found inaccurate boundaries when copying packets across arbitrary cuts, and found that the recorder can use another stream's codec parameters when given the full input context. Reuse `AudioExtractProbe` for additional formats and verify the selected stream on readback.

## Workflow and implementation

0. **Prototype first.** In `audioExportDialog` (`docs/mockups/design/woka/dialogs.js`), add the track list and the checkbox. Show a track as title, language, codec and channels, named as ⚙ → Tracks names them. Show the list only on a film with more than one track. Check it headless and have the author approve it.
1. Enable `Export` → `Export audio…` in the video editor for video with an eligible audio stream. Open a compact dialog with the researched format choices, the track list and the checkbox. The prototype shows MP3, AAC in M4A and FLAC as examples. The default track is the one the editor's player plays (`tracks.selectedAudioIndex`). With the checkbox on, confirming exports the current edit, including unsaved changes. Disable the action with an explanation when the source has no usable audio. [Interactive prototype](../../../../mockups/design/woka.html#dialogs/export-audio).
2. With the checkbox on, use the current timeline and the existing render audio path for clip order, cut boundaries, speed, silence during holds, and gain, mute and fades. Reuse sample slicing, tempo processing and duration accounting from `RenderAudio` and the envelope from `RenderSound`. Stream bounded PCM blocks directly to an audio writer. The first version uses the sound edits already supported in the editor and can ship independently of ME-242 and ME-244.
3. With the checkbox off, export the whole picked track as it is in the file. Allow packet copy only for an entire unchanged selected stream whose codec fits the chosen output and whose own codec parameters and timing reach the muxer. If any of those checks fail, encode the selected stream's PCM in the chosen format. Use timeline PCM for arbitrary cuts and all edits that change the resulting sound. Validate the presentation duration and account for codec priming and padding when checking lossy outputs.
4. Reuse the existing copy naming, progress, cancellation and publish flow. Write a new audio file with the extension shown in the dialog. Publish after successful encoder finalization. On failure or cancellation, release resources and clean up the partial output. Route the audio export independently of video size and colour settings.

## Done when

- The ticket records the chosen formats, default and quality policy with readback and playback results. The dialog uses those choices and keeps the existing video copy path available.
- With the checkbox off, the output is the whole picked track as it is in the file, with no edit applied.
- Integration checks reopen the output to verify the selected track, expected join points, clip speed, hold silence, gain and fades. Include a source with two distinguishable streams that differ in sample rate or channel count, and short cuts that fall between packet boundaries. If packet copy ships, verify its output against the selected input and verify the encode fallback.
- Verify the export from an unsaved edit, a source with no audio, a long source with bounded memory, a filename collision, cancellation and encoder failure. The successful result appears in the library.
