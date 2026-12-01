# R110-005 — Play a long GIF from one forward decode

| | |
|---|---|
| **State** | Implemented and checked in the app by the author, 2026-12-01 |
| **Order** | With the ME-296 rework |
| **Depends on** | [R110-001](R110-001-save-gif-speed.md) (the viewer's GIF transport and speed) |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** A GIF of any length plays in the viewer at its own pace, sharp, with memory for about one frame.

**Why.** The author's 441 MB GIF from ME-296 froze and showed artifacts in the viewer while Firefox played it smoothly (2026-12-01). Frame decode itself was correct: skia's and ffmpeg's composited frames matched to the pixel on four encodings (`GifViewerFramesProbe`). The cause was the access pattern:

- `FramePlaybackEffect` advances `frameIndex`, and `StillLoadEffect` answers each step with the 400 px preview first, then the full decode.
- Each `SkiaFrameDecoder.frame()` reads the whole file onto the heap (`readBytes`) and rebuilds the frame's chain from the start, so frame *n* costs *n* decodes. Its own doc counted on the second pass hitting `ImageBitmapCache`; a long GIF does not fit the budget, so every pass was the first.
- The clock moved on before a full decode landed, the effect restarted, and the screen stayed on blurred previews — the "artifacts" — or on nothing new — the "freeze".

## What changed

- `feature/viewer/image/GifFrameStream.kt`: a GIF's frames in order from ffmpeg's demuxer, read from disk, one frame held. Backwards reopens the file. Frames passed over are decoded, never converted.
- `feature/viewer/shell/frames/StreamedFramesEffect.kt`: while an animated GIF is on screen, playing or paused, follows `frameIndex` (conflated) and draws each frame through `displayable` and `AppliedStillEdits`, as `ImageLoader.load` does. A slow machine skips pictures, not time.
- `MediaViewerState.framesStreaming` makes `StillLoadEffect` stand aside once the file's size and colour are read; `Original` keeps the old path.
- WebP keeps the old path: ffmpeg does not decode animated WebP.
- The ME-296 dialog's GIF preview plays through the same `GifFrameStream`.

## Second pass (2026-12-01, after the author's check)

The 44 MB GIF (480 × 270, 20 fps) played smoothly; the 408 MB and 441 MB ones (1280 × 720, 25 fps) at 5–10 fps, and a seek paused the animation.

- Measured per streamed frame on the 408 MB file: decode 8.5 ms, `readStillColor` 70.9 ms, `displayable` 70.5 ms (it calls the former), `documentIn` 0.3 ms. The colour probe read the stream for every frame; it scaled with the file, hence 10 ms on the 44 MB one. Now read once per stream (`displayColourOf`, again only when the HDR mode changes): **8.3 ms a frame**. `RecipeStillEdits` keeps the last native size per file, length and time, since skia measures a GIF by reading all of it.
- The stream runs paused as well, so the seek bar and frame keys over a long GIF go through it instead of a whole-file read per position. Frames passed over are decoded without the RGBA conversion. A seek backwards still decodes from the first frame: 0.4 s to frame 580 of the 44 MB file, 3.0 s on the 408 MB one — GIF has no key frames.
- The seek bar (`FrameTransportBar`) moves the frame and keeps play or pause (`FrameTransport.scrubTo`), as a film's does. Picking a thumbnail and stepping still stop on the frame.

## Third pass (2026-12-01, playback logged in the app)

A temporary log of the clock, the stream and the drawn pictures on the 441 MB GIF found the rest:

- **Whole-file reads through skia, for metadata.** The carousel asks every visible tile's frame set for its `GIF` chip, and skia answered size, frame set and frame 0 by reading the file onto the heap. Three GIFs side by side (421, 388, 42 MiB) were read at once: GC pauses of up to 221 ms were the 25 ↔ 15 fps stutter, and on the original GIF the 1.5 GB heap ran out (`OutOfMemoryError` in `SkiaFrameDecoder.frameSet`). `GifStillDecoder` now answers for `.gif`: the canvas from the header's ten bytes, the frame set from a walk over the blocks with a 64 KiB buffer (`GifStructure.kt`), frames through `GifFrameStream`; the chip reads only up to the second image. `readStillColor` answers SDR for a GIF without probing. `GifStillDecoderTest` checks size, frames, delays, loop count and pixels against skia.
- **The clock drifted.** It waited a full delay after each step: 43.3 ms a frame instead of 40. `playFrames` now counts from when the frame was shown.
- **The time ran ahead of a seek.** A seek back decodes from the first frame (1.2 s from 569 to 271 on the 441 MB file); the clock now waits for the stream to show its frame (`ready`), gives a frame that arrived after its whole slot a full slot, and restarts from the seek target when the index moved during a wait. `FrameClockReadyTest`.

Logged after the fixes, 35 s with seeks and a pause: no whole-file reads, median 41.4 ms between clock ticks and 41.7 ms between drawn pictures (p95 49 ms — 25 fps on a 60 Hz display), seeks forward of ~100 frames 0.4–0.5 s, the seek back 1.2 s with time and picture standing together. The author saw no problems.

## Done when

- `GifFrameStreamTest` matches skia's still decode frame for frame, forward, backward and repeated.
- In the app, the author's long GIF and a new ME-296 export play smoothly in the viewer, sharp from the first pass, pause on the frame shown and step normally afterwards. A seek on the bar keeps a playing GIF playing.
