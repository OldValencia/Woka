# R110-006 — Recheck the intermittent render crash (F5)

| | |
|---|---|
| **State** | Specified, measurement only |
| **Order** | Before ME-245, which adds an export route |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Find out whether [F5](../../video-editor/review-1.0.7.md#f5--the-test-jvm-dies-in-native-ffmpeg-inside-a-renders-decode--open-intermittent) still happens on the current build: the test JVM dies in native FFmpeg inside a render.

## Steps
1. Run `./gradlew.bat :shared:jvmTest` on Windows several times in a row (say five). Run `RenderSoundSyncTest` and `VideoRenderTest` on their own too.
2. On a crash, keep the `hs_err` dump, the test order and the last test running, and compare with the isolated run.
3. With no crash, record how many runs and under what conditions.

## Done when
- The runs are recorded in F5 (`review-1.0.7.md`), and decide how F5 is handled before ME-245.
