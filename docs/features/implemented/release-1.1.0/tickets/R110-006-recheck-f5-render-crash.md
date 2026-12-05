# R110-006 — Recheck the intermittent render crash (F5)

| | |
|---|---|
| **State** | Done 2026-12-05: F5 found and fixed in 1.1.0 (the author's decision) |
| **Order** | Before ME-245, which adds an export route |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Find out whether [F5](../../../pending/video-editor/review-1.0.7.md#f5--the-test-jvm-dies-in-native-ffmpeg-inside-a-renders-decode--fixed-2026-12-05) still happens on the current build: the test JVM dies in native FFmpeg inside a render.

## Steps
1. Run `./gradlew.bat :shared:jvmTest` on Windows several times in a row (say five). Run `RenderSoundSyncTest` and `VideoRenderTest` on their own too.
2. On a crash, keep the `hs_err` dump, the test order and the last test running, and compare with the isolated run.
3. With no crash, record how many runs and under what conditions.

## Done when
- The runs are recorded in F5 (`review-1.0.7.md`), and decide how F5 is handled before ME-245.

## Result (2026-12-05)
- **It still happens: 3 crashes in 11 runs.** One in five full suites, and two in six runs of
  `RenderSoundSyncTest` or `VideoRenderTest` alone. The table, the addresses and what they
  point at are in [F5](../../../pending/video-editor/review-1.0.7.md#f5--the-test-jvm-dies-in-native-ffmpeg-inside-a-renders-decode--fixed-2026-12-05).
- **It needs no earlier test.** A class alone dies within seconds, so it can now be looped in
  isolation and instrumented.
- **Both crash addresses are in FFmpeg's reference counting** (`av_refstruct_replace`,
  `av_refstruct_unref`), one while decoding and one while freeing the decoder.

## Fixed (2026-12-05)
The author chose to fix F5 in 1.1.0, before the strict native audit. The cause:
- JavaCV's recorder kept a pointer to the grabber's sound buffer.
- It wrote `RenderAudio.padTo`'s silence into that buffer after the grabber had freed it.

`RenderAudio` now hands the recorder copies of its own. The mechanism, the table that found it
and the guarding test are in F5.

Rerun with the fix, same runs as above:

| Run | Times | Native crash |
|---|---|---|
| Full `:shared:jvmTest --rerun` | 5 | none; 2010 tests, 0 failures each |
| `RenderSoundSyncTest` alone | 3 | none |
| `VideoRenderTest` alone | 3 | none |
