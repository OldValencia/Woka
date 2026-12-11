# R111-005 — `ViewerNavigationUiTest` fails: Koin is not started

| | |
|---|---|
| **State** | Fixed 2026-12-10, verified on Linux; the Windows `:shared:build` is still to be run by the author (found 2026-12-10 during R111-004) |
| **Order** | First: `:shared:build` is red until it is fixed |
| **Depends on** | Nothing |
| **Feature** | [Woka 1.1.1 — foundation](../foundation.md) |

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

## Result (2026-12-10, Linux cloud session)

**Step 1: why the other classes passed.** They did not pass on their own either. Every class on
`onViewer` reaches `MediaViewerFrame` → `HdrModeAccess`, so every one needs Koin. Run alone, before
the fix:

| class | failed alone | starts Koin itself |
|---|---|---|
| `ViewerNavigationUiTest` | 6 of 6 | no |
| `ViewerChromeUiTest` | 6 of 6 | no |
| `ViewerZoomUiTest` | 5 of 5 | no |
| `FrameStripUiTest` | 7 of 9 | no |
| `ViewerInvalidationUiTest` | 1 of 3 | no |
| `ViewerOriginalUiTest`, `FrameTransportUiTest` | 0 | yes, `@BeforeTest startKoinOnce()` |

In the full run the four classes without their own start passed only when a class that starts Koin
had run earlier in the same JVM; which of them did depended on the order the classes ran in.
`FrameTransportUiTest` already says so in a comment ("without this the test passed by run order").

**Step 2: the fix.** `onViewer` (`support/ViewerHarness.kt`) calls `startKoinOnce()` before the
composition. No production code changed: the viewer reads its settings through Koin in the app too.
The classes' own `@BeforeTest startKoinOnce()` stay; they are now redundant and harmless.

**Checked.** All five classes above pass alone and in the full run; so do `ViewerOriginalUiTest`,
`FrameTransportUiTest` and `ViewerVolumeKeysUiTest`. No `com.woka.ui` test fails in the full run.

**Not checked: the Windows build.** On Linux `:shared:build` runs 2013 tests with 36 failures, all
outside `com.woka.ui` and all down to the platform, not to this change:
- natives bundled for Windows only: `libbrotlicommon.so`, `libwoka_jxr.so`, the Dolby Vision bridge
  (`JxlStillDecoderTest`, `OwnStillDecodersTest`, `DoviConfigurationTest`, `RenderTracksTest`);
- Windows file semantics: `NOSHARE_DELETE`, the hidden attribute (`FolderTempSweepTest`,
  `SidebarTreeTest`, `LibrarySearchTest`, `FolderCopyCancelTest`);
- FFmpeg playback and posters timing out (`Video*Test`, `Thumbnail*Test`, `DeinterlaceTest`);
- text metrics one pixel apart (`MarkupTextFrameTest`).

The author runs `./gradlew.bat :shared:build` on Windows to close the ticket.
