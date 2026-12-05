# R117-001 — Pick the audio track the video editor plays, draws and edits

| | |
|---|---|
| **State** | Draft, prototype first |
| **Order** | First audio ticket of 1.1.7. Before [R117-002](R117-002-encoded-export-keeps-every-track.md), which renders the track picked here, and [ME-244](ME-244-external-audio-tracks.md), whose external rows sit under this one |
| **Depends on** | Nothing in 1.1.7. [ME-245](../../release-1.1.0/tickets/ME-245-export-edited-audio.md) (1.1.0) already picks a track in its own dialog |
| **Feature** | [Woka 1.1.7](../release-1.1.7.md) |
| **Related** | [Audio](../../video-editor/audio/audio.md), [Render](../../video-editor/render/render.md) |

**Goal.** On a film with several audio tracks, the author picks one in the editor from a dropdown.
The editor plays that track, draws its waveform, applies the sound edits to it, and the render
writes it.

**Why now.** The editor names no track, and three readers can disagree about which one it is:
- the editor's player plays `tracks.selectedAudioIndex`, which the viewer's track preferences
  choose (`selectAudioTrack`, `VideoPlayerGrabber.kt`);
- `AudioPeaks` opens the file with JavaCV's default audio stream;
- so does the render's `FrameRender`.

On a film whose first track is a dub while another is picked, the waveform and the export may not
be what the author hears. Step 1 confirms this before anything is built on it.

## Decided (the author, 2026-12-05)

- **The edits and the export follow the picked track only.** Every other track is left as it
  is; R117-002 carries the others into the render.
- **A dropdown picks the track.** It goes into the prototype first.
- **The waveform shows the track that plays.**

## Open — settle in the prototype step

- **Edits when the track changes.** Two options:
  - one set of edits that moves to the new track;
  - each track keeps its own edits.

  The second needs the recipe to key sound edits by track.
- **Where the dropdown sits.** On the source audio row's label, or in the Clips tab. The prototype
  draws the source sound inside the video clips (`clip-wave`, `timeline.js`) and external sound
  on rows below it.
- **What a track's entry says.** Title, language, codec and channels, as the ⚙ → Tracks page
  names them (R110-003). Name both in one place.

## Steps

0. **Prototype.** Add the dropdown to `docs/mockups/design/woka/` (`timeline.js` or `panels.js`,
   per the open point). Show it only on a film with more than one audio track. Check it headless
   with `docs/mockups/tools/shot.mjs` and have the author approve it before step 2.
1. **Measure the disagreement.** On `WokaSample.S01E01.2160p.HDR.TEST.mkv` (8 audio tracks), with
   a preference that picks a track other than the first, log three stream indices:
   - the editor player's `selectedAudioIndex`;
   - the stream `AudioPeaks` decodes;
   - the stream `encodeClips` opens.

   Write them into this ticket. Mark the log `TEMPORARY (R117-001)` and remove it afterwards.
2. **Keep the pick in the edit.** Store the picked track's absolute stream index in the document,
   beside the sound edits it governs (`SoundTool`, `ToolOp` params). An edit with no index means
   the track the player resolves, so documents written before this ticket keep their meaning.
   Shape it per the open point on edits.
3. **Play it.** The editor's `VideoPlayerState` switches to the stored track without touching the
   viewer's track preferences. `selectAudioTrack` persists them (`persistTrackPrefs`), so add a
   variant that does not, or a flag.
4. **Draw it.** `AudioPeaks` takes the stream index and sets `audioStream` on its grabber. The key
   in `measured`/`keyOf` includes the index, so two tracks of one file do not share peaks.
5. **Render it.** `FrameRender`'s grabber (`FreshFrameGrabber(source).apply { … }`) sets
   `audioStream` to the stored index, so `RenderAudio`, `RenderSound` and `RenderPace` work on that
   track. Until R117-002 the encoded file still has this one audio track.
6. **The dropdown.** Draw it per the approved prototype. Use the existing drop-up or menu
   component, not a new one. Picking a track is one history step.

## Files

`docs/mockups/design/woka/*.js` (edit), `feature/editor/tools/sound/SoundTool.kt` (edit),
`feature/viewer/video/engine/decode/VideoPlayerGrabber.kt` (edit),
`feature/editor/engine/video/AudioPeaks.kt` (edit),
`feature/editor/engine/video/render/FrameRender.kt` (edit), the dropdown's composable (new, under
`feature/editor/engine/video/`). Plus whichever editor file holds the player (`VideoPlayerHolder`).

## Done when

- The prototype shows the dropdown, and the author approved it.
- The step 1 indices are recorded here.
- On the 8-track fixture, picking a track changes what plays, the waveform and the rendered audio.
  An integration test renders with track 3 picked and compares the output's audio with that
  track's audio, not with track 1's.
- Picking a track in the editor leaves the viewer's track preference unchanged (unit test).
- A document saved before this ticket opens and renders as before.
- `./gradlew.bat :shared:build` is green.
