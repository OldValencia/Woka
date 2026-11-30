# ME-245 — Export edited audio to a file

| | |
|---|---|
| **State** | Draft, format research first |
| **Depends on** | [ME-240 sound edits](../../video-editor/audio/audio.md), [ME-291 video render](../../video-editor/render/tickets/ME-291-render-video.md), [RD-401 copy dialog](../../../implemented/viewer-editor-redesign/tickets/RD-401-ways-out.md) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Export the sound of the current video edit as a standalone file in a format the user chooses.

## Research

- Start with MP3 as a candidate for an everyday listening copy, FLAC for lossless output, and M4A for the previously measured AAC and ALAC paths. Check which combinations the bundled build can write reliably and which reopen in Woka and in Windows players. Compare output size and elapsed time on the same source. Include stereo, multichannel and higher-bit-depth inputs. Record the decoded sample rate, channel layout and bit depth so the format label and any conversions are accurate.
- Choose the initial format list, default format and quality defaults from those results. Decide whether the first dialog needs a quality control. Show user-facing format names and file extensions. If both AAC and ALAC ship in M4A, make their quality difference visible in the choice labels.
- Use the [November 10 extraction probe](../../video-editor/audio/audio.md#me-245--extract-edited-audio-to-m4a) as the baseline. It verified whole-track AAC and ALAC copy to M4A, found inaccurate boundaries when copying packets across arbitrary cuts, and found that the recorder can use another stream's codec parameters when given the full input context. Reuse `AudioExtractProbe` for additional formats and verify the selected stream on readback.

## Workflow and implementation

1. Enable `Export` → `Export audio…` in the video editor for video with an eligible audio stream. Open a compact dialog with the researched format choices. The prototype shows MP3, AAC in M4A and FLAC as examples. Confirming exports the current edit, including unsaved changes. Use the editor's current audio stream by default and make the selected stream clear when the source has several. Check how the editor resolves that stream before deciding whether the dialog needs a track picker. Disable the action with an explanation when the source has no usable audio. [Interactive prototype](../../../../mockups/design/woka.html#dialogs/export-audio).
2. Use the current timeline and the existing render audio path for clip order, cut boundaries, speed, silence during holds, and gain, mute and fades. Reuse sample slicing, tempo processing and duration accounting from `RenderAudio` and the envelope from `RenderSound`. Stream bounded PCM blocks directly to an audio writer. The first version uses the sound edits already supported in the editor and can ship independently of ME-242 and ME-244.
3. Allow packet copy only for an entire unchanged selected stream whose codec fits the chosen output and whose own codec parameters and timing reach the muxer. If any of those checks fail, encode the selected stream's PCM in the chosen format. Use timeline PCM for arbitrary cuts and all edits that change the resulting sound. Validate the presentation duration and account for codec priming and padding when checking lossy outputs.
4. Reuse the existing copy naming, progress, cancellation and publish flow. Write a new audio file with the extension shown in the dialog. Publish after successful encoder finalization. On failure or cancellation, release resources and clean up the partial output. Route the audio export independently of video size and colour settings.

## Done when

- The ticket records the chosen formats, default and quality policy with readback and playback results. The dialog uses those choices and keeps the existing video copy path available.
- Integration checks reopen the output to verify the selected track, expected join points, clip speed, hold silence, gain and fades. Include a source with two distinguishable streams that differ in sample rate or channel count, and short cuts that fall between packet boundaries. If packet copy ships, verify its output against the selected input and verify the encode fallback.
- Verify the export from an unsaved edit, a source with no audio, a long source with bounded memory, a filename collision, cancellation and encoder failure. The successful result appears in the library.
