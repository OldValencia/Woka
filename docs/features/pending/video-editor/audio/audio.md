# Feature: Video Editor — Audio

Source audio follows the cuts and appears on the first sound row. External files go on additional
rows, and the resulting sound can be exported to a file. Independent edits to source audio belong
on its existing row. The older `Detach audio` proposal in §3.3 has been superseded.

Umbrella: [`../video-editor.md`](../video-editor.md) §4.4. Ticket ids: **ME-240…ME-259**.

---

## 1. Status

| Ticket | Title | State |
|---|---|---|
| [ME-240](tickets/ME-240-mute-volume-fades.md) | Mute, volume and fades | **done 2026-11-04**, build and tests green — *awaiting the by-hand pass* |
| [ME-244](../../release-1.1.7/tickets/ME-244-external-audio-tracks.md) | Add and mix external audio tracks | Specified for 1.1.7 |
| [ME-245](../../release-1.1.7/tickets/ME-245-export-edited-audio.md) | Export the edited mix | Draft for 1.1.7, format research first |

Every other block is in [the shared backlog](../backlog.md) §240.

The first two blocks depend only on [`timeline/`](../timeline/timeline.md). The second row depends on
[`playback/`](../playback/playback.md), because two sound sources at once is a change to the same
audio path a seamless join is changing.

---

## 2. Scope

**In.** Mute, volume and fade in/out per clip and for the whole video. A waveform on the source-audio
row. Add external audio files on their own rows. Export the edited audio to a file.

**Out.** Equalisation, compression, noise reduction, ducking, and
anything that needs a mixer with more than a gain per source. `SoundBoost` already exists in the
player for the one case that came up before (a quiet film), and it is a viewer control, not an edit.

---

## 3. Architecture

### 3.1 Audio following the cuts is free

The clip list is a list of source ranges, and the audio decoder reads the same ranges. Cutting the
picture cuts the sound because there is one list and both streams obey it. There is nothing to build
here beyond what [`playback/`](../playback/playback.md) builds anyway, which is why this folder starts
at "per-clip volume" rather than at "make audio follow the cut".

### 3.2 Per-clip sound is an op in the clip's layer

Mute, volume and the two fades are an ordinary tool: a manifest and four `ParamSpec`s, with **no UI
code at all**. Under **All Clips** the op lands in the file-wide layer and mutes the whole video;
under **This Clip** it lands in the selected clip's layer and mutes one clip. That is `EditLayers`
doing exactly what ME-175 built it for, with a clip id where a frame index used to be
([`../video-editor.md`](../video-editor.md) §3.3).

**Mute is still the acceptance test of the tool architecture.** The old doc said so and it stays
true: if a manifest plus one `BoolParam` is not enough to put a mute switch in the inspector, §3.4 of
the image editor's design is wrong and the fix belongs in the shell, not in a branch here.

Fades are seconds, not a curve, and there is one shape (linear-in-amplitude). A fade editor is the
kind of control that turns a simple editor into a professional one for the sake of a difference
nobody hears at 300 ms.

### 3.3 Historical proposal for a shared extra row

The 1.1.7 workflow is specified in [ME-244](../../release-1.1.7/tickets/ME-244-external-audio-tracks.md).
The original proposal below records why a standalone detach action was considered.

Author's decision, 2026-09-03: the default is one row with the sound inside it. Two things summon a
second row, and it disappears again when emptied:

- **Detach audio.** The clip's own sound stops following the picture and becomes an entry on the
  audio row, trimmable and draggable on its own. This is the operation that makes a reply carry
  across a cut.
- **Add audio…** An external file, laid on the same row.

**The row is one row, and it holds either kind of entry.** Two rows for "detached" and "external"
would be a track list, which is the line §2 of the umbrella refuses to cross. One row means one
selection concept, one waveform renderer and one set of gestures — and it is enough for every case
the brief names.

**Detaching does not duplicate the audio anywhere.** A detached entry is still a range of the same
source file; what changes is that its position on the timeline is no longer tied to the picture
clip's.

### 3.3a Historical proposal for entry settings

Author's point, 2026-09-03: the second row was drawn with no controls, and an entry needs the same
kind of panel a markup shape gets. It does — and **it is the same panel**, which is the useful part.

A markup shape asks three questions: *when does it start, how long does it last, how does it fade.*
A sound entry asks exactly those three and adds two of its own:

| Row | Type | |
|---|---|---|
| Volume | `FloatParam`, detent at 100 % | the entry's gain |
| Starts at | `FloatParam` in timeline seconds | where it sits; the same number a drag on the row writes |
| Fade in | `FloatParam`, detent 0 | seconds |
| Fade out | `FloatParam`, detent 0 | seconds |
| Repeat | `BoolParam` | loop until the video ends, for a track shorter than the film |

**So `TimeWindow` is one shared param group and one shared envelope function** — `(atMs, holdMs,
fadeInMs, fadeOutMs)` in, a `0f..1f` envelope for a timeline position out, in `commonMain`, called by
the canvas and by the renderer. Markup multiplies it into an alpha; audio multiplies it into a gain.
Two implementations of the same curve would drift, and the drift would show as an exported file that
does not match the preview — which is the one thing [`../render/render.md`](../render/render.md) §3.3
declares a requirement rather than an aspiration.

`holdMs` is redundant for a sound entry — its length is the entry's own range on the row, which the
user sets by dragging its edge — so the group is used with that field taken from the entry rather
than from a slider. That is a *reading* of the same four numbers, not a second type.

**The strip and the panel are two views of those numbers, and the drag vocabulary is the picture
row's own** — body moves, edge trims, left button, described once in
[`../video-editor.md`](../video-editor.md) §4.3a. A left-drag on the entry's right edge is therefore
the same gesture as a drag on a join's grip, and `Starts at` in the panel is the same number a
body-drag writes. **Not the right button**, which §4.1b spent on resetting a control.

**The envelope is drawn on the entry**, as a shaded ramp at each end with an accent line over it, so
a fade is visible where the sound is rather than only in a panel. It is the same argument as drawing
a markup shape's span on the strip.

**`Repeat` needs a stop, and the stop is the video.** A looping track ends when the timeline does;
there is no second number, because "loop three times" is a thing a user counts and a thing the
editor would then have to explain when the video gets longer.

### 3.3b Three volumes, and they are three different things

Author's note, 2026-09-03, raised against the seeker the band will grow. Naming them apart now is
cheap; discovering later that one control was doing two jobs is not.

| | Whose | Where it lives | Who hears it |
|---|---|---|---|
| **A clip's gain** | the edit | an op in that clip's layer (§3.2) | everyone who ever plays the result |
| **The whole video's gain** | the edit | the same op under **All Clips** | everyone who ever plays the result |
| **Monitoring volume** | *not* the edit | the app's own `mediaVolume`, which the viewer already persists | only the person editing, on this machine |

**The third is the one to keep out of the document.** It is the number the editor's canvas already
opens the player at (ME-207), it belongs beside the seeker in the band, and it must never reach a
recipe or a render: turning the monitor down to spare the neighbours cannot be allowed to write a
quiet file. Whoever builds the band's volume control (ME-206 or its follow-on) has to point it at
`mediaVolume` and at nothing else, and the audio tool has to leave that number alone.

The first two are one control and one op, separated by the scope switch — which is the whole point
of §3.2's rule and the reason there is no third op here.

### 3.4 An external file makes the recipe stop being self-contained, and that has to be said out loud

Every other edit in this app is a description of the file it lives in. An external track is a
**reference to a second file**, so:

- the recipe stores that path, and a moved or renamed file means the edit can no longer be rendered;
- the editor must have an honest **missing audio** state — the entry drawn as absent, with the path
  it wanted, and everything else still working;
- a path relative to the video's own folder is stored when the two are in the same folder, so moving
  a folder does not break it, and an absolute path otherwise;
- `Render video…` **bakes it in**, which is the escape: once rendered, the result needs nothing but
  itself.

This is a genuine cost, not a detail, and it is the first thing in the whole editor that can break
because of something outside the file. It is accepted because the alternative — copying the audio
into the video's metadata — would put megabytes into a slot designed for a few hundred bytes.

### 3.5 Two sources at once needs a mixer, and today there is not one

The player decodes one audio stream into one `SourceDataLine`. An external track over an unmuted
original is two streams, which means summing samples with a gain each before the line — a small,
well-understood piece of work, and one that lands in the same code
[`playback/`](../playback/playback.md) is changing for the join. The two must be sequenced, not
written in parallel by two tickets.

### 3.6 The waveform is a peak file, computed once

A row with no waveform cannot be cut usefully — the whole reason to detach audio is to see where the
speech is. Audio decodes far faster than video, so the peaks for a whole file are one pass, cached
by path plus length plus mtime, exactly as the poster is (`SaveEviction`'s key). Drawing is a
min/max column per pixel.

**Built 2026-11-10 (ME-241) as a row the author opens** — reshaped the same day. A band over each
clip's foot read as decoration and had nowhere to grow; instead a **speaker right of the readout**
puts a **sound row** under the strip (`SoundRow`, `SoundRows.shown`, kept while Woka runs): one
segment under each clip on the strip's own geometry, so zoom and scroll move both, each holding its
clip's wave (`ClipWave`) from the source under each column — trims and speeds move it, a freeze
draws none. A press on the row seeks and drags nothing. **It is the first of the rows under the
strip**, and the place later sound work goes (music over the film, ME-244) rather than the clips.
`AudioPeaks` is one audio-only pass on a low-priority thread, one byte per 20 ms (360 KB for two
hours), filling from the start so a long film's wave grows; kept in memory for the last four films.

### 3.7 Export edited audio

See [ME-245](../../release-1.1.7/tickets/ME-245-export-edited-audio.md) for `Export` →
`Export audio…`, edited-audio timing, stream-copy eligibility and format research.

---

## 4. Open questions

- **Independent source-audio edits.** Define how a split or speed change on the first audio row
  interacts with subsequent picture edits and with the clip's saved gain.
- **Whether an external track can be longer than the video.** Trimming it to the video is the simple
  answer; extending the video with black is the other, and it is the beginning of a title card.
- **Does adding audio while the original is unmuted need a duck?** Nobody asked for one. Two gains
  and a note in the inspector is the cheap answer.

---

## 5. Decision log

| Date | Question | Decision | Why |
|---|---|---|---|
| 2026-09-03 | Where do mute, volume and fades live? | **An ordinary tool's op, in the clip's layer** | It is `EditLayers` doing what it was built for, and it makes "mute everything" and "mute this clip" one control with the scope switch already beside it (§3.2) |
| 2026-11-10 | How many extra rows, after all? | **A rows area under the strip that grows — several tracks in time, a simplified desk in the spirit of FL Studio; the sound row (ME-241) is its first** | The author: the rows must read as their own place, apart from the clips, so later sound work (several tracks, an entry's own speed) is done there. Reverses 2026-09-03 below |
| 2026-09-03 | How many extra rows? | **One, holding both detached and external entries** — *reversed 2026-11-10, above* | Two rows is a track list, which is the line the feature refuses to cross. One row is one selection, one waveform, one set of gestures (§3.3) |
| 2026-09-03 | Is a second row shown by default? | **No — only after Detach or Add** | Author's call: someone who never asks never sees it |
| 2026-09-03 | May a recipe reference another file? | **Yes, for the external track only, with a missing-audio state and a relative path where possible** | The alternative puts megabytes of audio into a metadata slot designed for hundreds of bytes. The cost is stated in §3.4 rather than discovered later |
| 2026-09-03 | Fade shape? | **Linear, in seconds, one shape** | A curve editor is a professional control for a difference nobody hears at 300 ms |
| 2026-09-03 | What settings does a second-row entry get? | **`TimeWindow` — the same group markup takes — plus volume and repeat** | The two ask the same three questions, and one envelope function called by both the canvas and the renderer is what keeps the export matching the preview (§3.3a) |
| 2026-09-03 | Does `Repeat` take a count? | **No — a loop ends when the video does** | A count is a thing the editor would then have to explain every time the video's length changed |
| 2026-09-03 | How many volumes are there? | **Three, and only two are the edit** | A clip's gain and the file's are one op under the scope switch; monitoring volume is the app's `mediaVolume` and must never reach a recipe or a render, or turning the monitor down would write a quiet file (§3.3b) |

---

## Measured — ME-244 and ME-245, 2026-11-10

**Probes only; both features remain pending.** Windows, bundled JavaCV 1.5.14 / FFmpeg 8.1.2-1.5.14.
System FFmpeg 8.0 generates deterministic fixtures and provides an independent selected-stream remux
and packet inventory. The decode, resample, tempo, `amix` comparison, encode and direct copy probes
use the application's bundled libraries. No system FFmpeg dependency is proposed for the app.

```powershell
./gradlew.bat :shared:jvmTest --rerun --tests "*AudioMixProbe" --tests "*AudioExtractProbe" --info
```

Fixtures, outputs and raw logs: `shared/build/audio-244-245/`. The full probe run passes.
Read `mix-results.txt`, `extract-results.txt`, `cut-edges.txt`, and `gradle.log`; a reported muxer
rejection is a measured result rather than a failed probe. The two tests and their three helpers
are under `shared/src/jvmTest/kotlin/com/woka/probe/` and can be discarded independently of the app.

### ME-244 — mixing external audio

Source fixture: 12 s stereo 48 kHz WAV; external fixtures: 6 s mono 44.1 kHz WAV and 6 s 5.1
96 kHz FLAC. Decode to one stereo 48 kHz PCM clock. The test timeline is 4970 ms: two non-aligned
source cuts, a 2× clip and 500 ms of freeze silence. Three external entries overlap it: a trimmed
1.25× entry with fades and an offset, a repeating entry and the downmixed surround source.

| Check | Result |
|---|---|
| Decode and normalise the three fixtures | ~33 ms with libraries warm; 576000, 287983 and 287984 stereo sample frames |
| Four-source mixing, 4.970 s result | ~28 ms of in-memory mixing, 238560 sample frames |
| Same clock in 240 / 960 / 4096-frame blocks | No sample differences from a whole pass |
| Restart at five result positions, including two clip joins | Same samples as continuous mix at those positions |
| Independent two-source comparison against bundled FFmpeg `amix` | Equal length, max difference 1 unit of 16-bit PCM, RMS 0.501 |
| Lossless export and fresh readback | WAV and ALAC: all 477120 interleaved samples identical |
| AAC export and fresh readback | Container length 4.970 s; decoded PCM 32 sample frames longer (+0.67 ms), lossy differences as expected |

The schedule comparison is of already decoded PCM and a shared mixer. It establishes block/offset
arithmetic and the export boundary, **not** parity of a running editor with a rendered video.
The bundled `amix` comparison is independent of that mixer. For the filter probe, use position-zero
buffer slices and explicitly request the S16 output after `amix`'s float stage: the initial harness
fed unsliced buffers and reported a false mismatch. The corrected reference is the result above.

**Three details matter more than the cost of addition:**

1. **Clock and seek.** WAV seeks returned the requested positions in this fixture. FLAC's first
   buffer arrived 31–65 ms after the three requested positions even though the calls took 0–1 ms.
   Fast seek is not exact seek. Schedule by absolute result sample position; seek early enough,
   honour incoming PTS, trim or pad to the target, reset decoder/filter state and verify the
   actual samples after a seek. Do not start a track's next returned buffer blindly at the cursor.
2. **Exact length and seams.** After drain, `atempo` yielded 47719 rather than 48000 frames at 2×
   and 115250 rather than 115200 at 1.25×. Resampled 6 s files also ended 16–17 frames short.
   Fit each entry or clip to its planned frame count rather than letting rounding move later
   audio. Abrupt source joins jumped 6849 / 4992 PCM units, and the repeat seam jumped 1918.
   Applying the existing 5 ms edge ramp to the test slices reduced all measured boundary jumps
   to zero. This is a discontinuity measurement, not a listening test or a choice of repeat UI.
3. **Headroom.** Adding two deliberately overdriven sources clipped 54748 of 96000 interleaved
   samples. Accumulate before clipping; keep explicit per-entry gain. A limiter, automatic
   normalisation or other overload policy has not been chosen by this probe.

**Recommendation:** proceed with ME-244. One sample clock and one bounded PCM mixer for preview
and render are supported by the experiment. The test keeps short clips in memory; do not turn it
into whole-film buffering. Production still needs streaming buffers, decoder seek/reset, edit
and missing-file handling, playback/export parity, and a long run with the real audio device.
The probe does not decide whether ME-242 is needed alongside external entries.

### ME-245 — extract edited audio to M4A

Bundled JavaCV `start(inputFormatContext)` + `recordPacket`, audio-only output, explicit `ipod`
M4A muxer. Generated 12-second samples. Read every output back as PCM to check more than a
success return from the muxer.

| Whole-track input | Direct M4A copy | Readback / fallback |
|---|---|---|
| AAC | Accepted | Identical decoded samples to original AAC |
| ALAC | Accepted | Identical decoded samples to original ALAC |
| AC-3 | Accepted by this muxer | Identical decoded samples; external player compatibility not measured |
| MP3, FLAC, Opus, PCM S16 | Rejected by this muxer | All decode and encode to AAC successfully (~0.20–0.28 s for 12 s on a warm run) |

For cuts, select whole packets with PTS in each requested span, rebase them and concatenate
their actual durations. No hidden silence or partial packet editing was added. Source packet
sizes in these fixtures: AAC ~21.33 ms; ALAC ~85.33 ms. The short case is 24 kept spans of 73 ms.

| Input / cuts | Requested | Packet-copy PCM | Worst start late / end error | Empty spans |
|---|---:|---:|---:|---:|
| AAC, two cuts | 3470 ms | 3477.33 ms | 2.67 / 6.00 ms | 0 |
| AAC, 24 cuts | 1752 ms | 1749.33 ms | 20.33 / 20.00 ms | 0 |
| ALAC, two cuts | 3470 ms | 3413.33 ms | 66.67 / 68.67 ms | 0 |
| ALAC, 24 cuts | 1752 ms | 1792.00 ms | 70.33 / 82.67 ms | 3 |

The AAC total being close does **not** mean the individual cuts are accurate. The ALAC example
even loses three kept spans. By contrast, cutting decoded PCM and encoding ALAC reproduced all
samples and the exact requested lengths. AAC encode put the exact requested duration in the
container (verified with ffprobe for 3470 and 1752 ms), but JavaCV read back 7.33 and 18.67 ms
of extra final-frame samples respectively. Respect presentation duration / padding; do not use
the raw number of AAC samples alone as the UI's output duration. ALAC required explicitly
choosing `S16P` in this 16-bit probe; JavaCV's default sample-format choice failed to open it.

**Wrong-track trap:** a video with stereo AAC 48 kHz at stream 1 and mono AAC 44.1 kHz at stream 2.
Passing the whole input format context to the recorder uses the **last audio stream's codec
parameters**, even when only stream 1 packets are submitted. The resulting stream-1 copy announced
mono 44.1 kHz and decoded to the wrong sample count. The independent `ffmpeg -map 0:1 -c:a copy`
reference correctly announced stereo 48 kHz. Filtering packet indices alone does not fix the header.

**Recommendation:** proceed with ME-245. Default to the edited PCM path for arbitrary cuts,
speed, gain, fades, mute or external tracks. Allow fast copy only when the selected stream's
own parameters reach the output, the codec policy permits it, and there are no edits requiring
PCM. Whole-track AAC/ALAC is the proven simplest case. Packet-aligned cut copy would need its
own boundary, priming and playback checks before being enabled. Do not take AC-3 acceptance as
permission to advertise playback compatibility. Multi-track input needs a selected-stream mux
path or a safe encode fallback.

Limits: short generated signals, one machine, no device playback, no final video mux with
the new mixer, no third-party M4A player matrix, no production 24-bit/surround export policy.
This is a feasibility and failure-boundary measurement, not a shipping claim.
