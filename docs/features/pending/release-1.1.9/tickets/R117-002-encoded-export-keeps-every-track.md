# R117-002 — An encoded export keeps every audio and subtitle track

| | |
|---|---|
| **State** | Draft, prototype and encoder research first |
| **Order** | After [R117-001](R117-001-pick-the-edited-audio-track.md) |
| **Depends on** | R117-001 (the edited track). `CopyMuxer` and `copySpan` from [R110-004](../../../implemented/release-1.1.0/tickets/R110-004-chapter-lane.md), which already copy every track on the copy path |
| **Feature** | [Woka 1.1.9](../release-1.1.9.md) |
| **Related** | [Render](../../video-editor/render/render.md) §3.2 |

**Goal.** An encoded export writes the picked track with its edits, every other audio and
subtitle track copied, and the chapters. All of them are cut, ordered and moved with the picture,
each in its own stream with its title, language and default flag.

**Why now.** A copy keeps everything since R110-004. An encode does not: `encodeRecorder`
(`RenderEncoder.kt`) opens `FFmpegFrameRecorder` with one audio stream, AAC at 192 kbit/s
whatever the channel count. Every other dub and every subtitle track is dropped. An encode
happens on any pixel work, any sound edit, any speed or freeze, and on a cut that is not on a
keyframe. So a single colour tweak on a film with nine dubs leaves one dub and no subtitles.

## Decided (the author, 2026-12-05)

- **Edits apply to the picked track only.** R117-001 decides which one.
- **A track nothing changes is copied, never encoded.** That keeps EAC3 Atmos, 5.1 and the
  original bitrate.
- **The encoded track's codec and quality are a choice, best possible by default.**
- **Subtitles are copied packets,** cut and moved as on the copy path.
- **The cost is accepted:** an encode reads every track.

## Open — settle before step 2

- **Other tracks under a speed change or a freeze.** A copied track cannot be retimed or stretched
  with silence, so it would drift from the picture. Recommendation: in such an edit, the other
  tracks are encoded too, with timing only — `atempo`, and silence on holds — and no sound edits.
  Every track still lasts as long as the picture.
- **"Best possible" for the encoded track.** Candidates:
  - lossless FLAC (MKV, and MP4 if players accept it);
  - the source's own codec at its top bitrate, where the bundled FFmpeg has an encoder (`ac3`,
    `eac3`);
  - AAC at ~96 kbit/s per channel.

  The default may differ per container. Step 1 measures them.
- **Where the choice sits.** An Audio group in the Export video dialog, shown only when a track is
  encoded. It goes into the prototype first (`docs/mockups/design/woka/dialogs.js`).

## Steps

0. **Prototype.** Add the Audio group to the Export video dialog. Check it headless; the author
   approves it.
1. **Research.** Run a probe over the bundled build (`com.woka.probe`, run through
   `:shared:probeTest`):
   - which audio encoders open (`aac`, `ac3`, `eac3`, `flac`, `libopus`);
   - which target muxers accept their output (`avformat_query_codec`, as `CopyMuxer.holds` asks);
   - size and encode time for stereo and 5.1;
   - whether the result reopens in Woka and in a Windows player.

   Record the default and the choices here.
2. **Encode into separate files.** In `encodeClips` (`FrameRender.kt`), the recorder writes the
   picture only, into a scratch file: `encodeRecorder` gets 0 audio channels. The picked track
   goes through `RenderAudio`/`RenderSound`/`RenderPace` into its own scratch file. That is an
   audio-only `FFmpegFrameRecorder` with the chosen codec, so the clip walk stays one pass.
   `RenderAudio` keeps writing to a recorder, just another one.
3. **Merge.** A new `TrackMerge` (`render/`) builds the result on FFmpeg's own muxer, as
   `CopyMuxer` does:
   - streams in the source's order: the picture from scratch, the picked track from scratch in the
     picked track's own position, every other accepted track from the source;
   - each track keeps its title, language and default flag (`ownTags`, disposition);
   - chapters go in before the header (`attach`).

   Read the inputs side by side, always taking the packet with the smallest dts, so memory stays
   bounded. The source's untouched tracks are copied per clip: from the first packet at or after
   the clip's start, shifted to the clip's place in the result. Subtitle lines are clipped at the
   cut, as `copySpan` clips them. `writeChapters`' second pass is no longer needed for an encode;
   delete it if nothing else calls it.
4. **Size.** `VideoRender.kt` is at 144 lines and `FrameRender.kt` at 122. Split whichever the
   steps push past 150 before adding to it (mandate).

## Files

`render/RenderEncoder.kt`, `render/FrameRender.kt`, `render/RenderAudio.kt`,
`render/VideoRender.kt`, `render/RenderChapters.kt` (edit), `render/TrackMerge.kt` (new), the
probe (new, `jvmTest/.../probe/`), the dialog's Audio group (edit, export dialog), the prototype
(edit). Over §4a's eight on purpose: the picture, the picked track and the others make one export
the author can check.

## Done when

- The prototype's Audio group was approved. The step 1 results, the default and the choices are
  recorded here.
- Integration tests (`integration/`), with sound edits and a tint on `WokaSample.S01E01` (8 dubs,
  3 subtitle tracks) and on `WokaSample.BitmapSubs.mkv` cut on and off keyframes, check that:
  - every track comes out with its title, language and default flag;
  - the picked track carries the edits in the chosen codec;
  - the others are bit-identical to the source's packets within each clip;
  - subtitle events are at their result times;
  - the duration matches the picture.
- The speed and freeze case behaves as the open point decided, and has a test.
- Measured on a long 4K multi-dub film: the export finishes with bounded memory, and
  `ffmpeg -f null` decodes every audio track without error.
- `./gradlew.bat :shared:build` is green.
