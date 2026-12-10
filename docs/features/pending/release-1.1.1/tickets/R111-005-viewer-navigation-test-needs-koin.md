# R111-005 — `ViewerNavigationUiTest` fails: Koin is not started

| | |
|---|---|
| **State** | Specified (found 2026-12-10 during R111-004) |
| **Order** | First: `:shared:build` is red until it is fixed |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.1](../release-1.1.1.md) |

**Goal.** `./gradlew.bat :shared:build` is green again.

**Why now.** Every one of the class's 6 tests fails, both in the full run (2013 tests, 6 failed) and
on their own. Before R111-004 the same 6 failed on the unchanged code: run 2026-12-10 against
`MediaViewerKeyHandler.kt` from `HEAD`. So it is not a regression of R111-004. The build stays red
whatever a ticket changes, and a new failure can hide among these 6.

## What is known

```
java.lang.IllegalStateException: KoinApplication has not been started
  at org.koin.core.context.GlobalContext.get
  at com.woka.feature.viewer.image.HdrModeAccess.getSettings(HdrModeAccess.kt:29)
  at com.woka.feature.viewer.image.HdrModeAccess.current(HdrModeAccess.kt:33)
  at com.woka.feature.viewer.shell.MediaViewerFrame(MediaViewerFrame.kt:66)
  at com.woka.feature.viewer.shell.MediaViewerContent(MediaViewerContent.kt:106/131)
```

`ViewerUnderTest` (`support/ViewerHarness.kt`) composes `MediaViewerPlayer`, which reaches
`HdrModeAccess`, a `KoinComponent`. The harness never starts Koin. `EditorUnderShell` does, through
`startKoinOnce()` (`support/KoinOnce.kt`). `HdrModeAccess` and `MediaViewerFrame` last changed in
`faef19d` (carousel badges and one Original).

**Not yet known:** why the other tests on `ViewerUnderTest` (`ViewerChromeUiTest`,
`ViewerZoomUiTest`…) pass. Either their path does not reach `MediaViewerFrame`, or something else
starts Koin in their JVM first. Find this out before the fix: starting Koin in the harness without
knowing it could hide an order dependency.

## Steps

1. Find out why the other `ViewerUnderTest` tests pass and this class does not.
2. Fix it in the harness (`startKoinOnce()` in `onViewer`, or the same as the passing classes do), not
   in production code — unless step 1 shows that `MediaViewerFrame` should not reach Koin at all.

## Done when

- `ViewerNavigationUiTest` passes on its own and in the full run.
- `./gradlew.bat :shared:build` green.
