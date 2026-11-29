# R110-003 — Viewer, Settings and video menu redesign

| | |
|---|---|
| **Order** | Implement as independently verifiable passes over viewer chrome, Settings and the video drop-ups |
| **Depends on** | [RD-701](../../../implemented/viewer-editor-redesign/tickets/RD-701-opening-size-viewer-settings.md) for opening size, [RD-501](../../../implemented/viewer-editor-redesign/tickets/RD-501-one-transport-gif.md) for the transport and [RD-601](../../../implemented/viewer-editor-redesign/tickets/RD-601-fullscreen-pill-compact-pip.md) for fullscreen and PiP |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |

**Goal.** Bring the agreed viewer, application Settings and video drop-up changes from the interactive prototype to the desktop app.

**Why now.** The windowed viewer gives the filename no persistent place, its zoom's magnetic point is hard to land on, and the application's Settings and video gear both put common and occasional actions in long lists. The revised prototype provides the interaction and layout reference.

**Prototype.** Open [photo](../../../../mockups/design/woka.html#viewer/photo) for the filename, filmstrip and zoom, [Settings](../../../../mockups/design/woka.html#library/settings) for the application panels, and [video](../../../../mockups/design/woka.html#viewer/video) for the three hover drop-ups. [Fullscreen](../../../../mockups/design/woka.html#viewer/fullscreen) shows the condition for Ambient fill. Prototype tracks, chapters and placeholder callbacks illustrate the UI. Use the application's stream, settings and timeline data.

## Steps

### Windowed viewer and zoom

1. In `MediaViewerTopBarSetup` (`MediaViewerEffects.kt`), put the active file's name immediately after the Back button in the existing leading slot of `GlobalTopBar`. Update it when `currentId` changes and restore the previous leading accessory on dispose so Library and Editor keep their own header. Keep the zoom pill centred. Ellipsize the basename within the available space, retain the extension, and expose the full filename on hover and to accessibility. The name belongs to the windowed viewer and stays visible with the filmstrip hidden. Keep the fullscreen/PiP chrome and library grid as they are drawn today.

2. In `MediaViewerNormalControls` and `ToggleCarouselButton`, use the current index and total from the same list that drives `MediaViewerCarousel`. Put the locale-formatted position in the toggle's tooltip and accessibility description, alongside the existing action. Omit the position while no current item can be resolved. Use no standalone filename or position row beneath the filmstrip. Preserve Auto Hide, Always On and Hidden, including the current toggle cycle.

3. In `SizeControl`, `ZoomMenuPopover` and `ZoomMenuSlider`, retain the compact pill and match the prototype's menu: Fit, Fill and Actual rows with resolved native-pixel percentages, a logarithmic track with preset marks, a percentage field and Reset. Resolve the marked opening size through `startSizeMode(settings, item)` and `SizeMode.percentIn`, including the small-picture enlargement preference. On a pointer drag or track click, magnetise to that **opening preset** within about 6 dp on either side of its mark. Actual remains selectable and represents 100%. Keep direct percentage entry and keyboard stepping usable around the magnetic point. Reset and the track's right-click reset return the viewer to the opening preset and clear pan. Preserve the editor canvas's Fit reset and zoom bounds where it shares `SizeControl`. Use the viewer's opening preset in the zoom surface available in fullscreen as well.

### Application Settings

4. In `SettingsOverlay` and `SettingsOverlayContent`, use the prototype's larger responsive card (up to 760×568 dp with window margins), fixed header and left category list, with an independently scrolling right panel. Start at Viewer on first open and keep the last category on reopen. Use consistent rows with labels left, controls right and secondary descriptions only where they help. Keep Appearance, Library, OS Integration and About available. Give Appearance one labelled colour-scheme row. In Library, group the two switches under File grid. In OS Integration, group the Windows association and Explorer context-menu controls together and keep the system media keys control under Playback. Retain the existing settings values, repository setters and OS actions.

5. In `ViewerSettingsPanel`, keep the following sections. Move playback rows to a `PlaybackSettingsPanel` using the same `WokaSettings` and `SettingsRepository`. Reuse `ViewerOpeningSection`, `FullscreenPipSettingsSection`, `ResumeSettingsSection` and the existing row components where practical.

   | Category | Section | Controls |
   |---|---|---|
   | Viewer | Opening size | Pictures Fit/Fill, Videos Fit/Fill, Enlarge small pictures |
   | Viewer | Navigation | Filmstrip Auto Hide / Always On / Hidden |
   | Viewer | Fullscreen & picture-in-picture | Ambient fill in fullscreen, Keep picture-in-picture on top |
   | Playback | Player controls | Time display Total/Remaining, System media controls |
   | Playback | Viewing progress | Resume playback Off/Long videos/Always, minimum duration in Long videos, Mark as watched and Dim watched thumbnails when tracking is on |
   | Playback | Audio & subtitles | Remember tracks per folder |
   | Playback | Saved playback data | Collapsed by default. Clear watch history and Clear saved track choices, with their existing confirmation and enabled conditions |

   Preserve the saved minimum duration when it is hidden. Use the existing five-minute step and 5–240 minute bounds. The two clear actions keep independent callbacks. Time display and Ambient fill continue to share their stored values with the video toolbar.

6. In `EditorToolSettings` (`EditorSettingsPanel.kt`), group `registry.all()` by tool purpose, using stable IDs and one switch per registered tool. Keep the note about switching a tool off also suspending its stored edits. Reuse the existing switch and registry logic. The prototype orders the known tools as follows.

   - **Framing & size** — Transform, Crop, Resize.
   - **Colour & markup** — Adjust, Styles, HDR, Markup.
   - **Timeline & cover** — Clips, Audio, Cover.

### Video toolbar drop-ups

7. Keep the existing transport order, seek bar, click-to-mute and click-to-toggle-subtitles behaviours. In `ToolbarPopover` and the video callers, use the prototype's 88% black scrim for Settings, Volume and Subtitles so the foreground remains readable on bright footage in both themes. Keep the same anchor placement above the bar and the 300 ms grace period for travelling from icon to panel. Keep the shared GIF transport's appearance by scoping the scrim change to these video/audio drop-ups. Check both windowed and fullscreen call sites and retain the compact PiP volume behaviour.

8. Keep `SubtitlePopoverList` as the quick hover list with Off, embedded tracks, external tracks with their format and remove action, Add subtitle file…, and Customize Subtitles. Keep Customize disabled for bitmap subtitles. In `SubtitleVerticalOverlay`, `SubtitleCustomizePanel` and `PopoverHoverState`, open a wider appearance panel (about 300 dp) by explicit action and keep it open when the pointer leaves or crosses another video control. Keep Size, Font, Color, Background, Outline and Reset to defaults wired to the current appearance settings. Back returns to the hover list. Escape and outside click dismiss the pinned panel. Clear the pinned state on file or window changes and keep fullscreen controls visible while the panel is in use.

9. In `VolumeVerticalOverlay` and `SoundBoostRow`, keep the vertical slider and percentage readout. Render the word Boost next to the switch in the compact column and keep the audio list to its left only for multiple tracks. Label the existing 100% detent when Boost is enabled. Maintain the slider's current 0–100% and Boost 0–300% ranges, restore/reclamp behaviour, wheel and right-click controls, and the percentage/track colour ramp. Verify it fits with one audio stream and in the scaled PiP volume popover.

10. In `PlayerSettingsOverlay` and `PlayerSettingsMenuList`, give the menu a compact first page with Speed first, then Repeat, Shuffle and Time left. Add drill-in rows for Chapters, Sync and Tracks. Return to the first page on reopening and offer Back in each detail page. Use the existing playback, chapter, delay and track callbacks.

    - **Chapters** shows the available chapters, the active chapter and right-aligned start timecodes. Clicking a chapter seeks with the existing time mapping. Add an Edit chapters pencil beside the heading. The prototype's click shows a 1.1.0 notice. In the app, keep the pencil disabled until the separate chapter-editing flow can accept the current file, then wire it to that flow. Existing chapter visibility on cut files stays in force until that work supplies result-time chapter rows.
    - **Sync** shows only the applicable subtitle and audio steppers and Reset sync. Use the existing 50 ms step, range and per-file persistence.
    - **Tracks** shows the video stream picker when multiple video streams exist and Reset tracks for this file with its existing guard. Audio and subtitle selection stay in their toolbar drop-ups.
    - Keep Ambient fill on the first page in fullscreen. Offer Deinterlace for interlaced files. The audio-only gear retains Speed, Repeat, Shuffle and Time left. Compact PiP retains its volume-only secondary controls.

## Files

- Viewer top bar and filmstrip, under `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/`: `MediaViewerEffects.kt`, `MediaViewerGlobalControls.kt`, `GlobalControlButtons.kt`, `MediaViewerScreen.kt`, `MediaViewerFullscreenControls.kt`, `SizeMode.kt`, `ZoomScale.kt`, `zoom/SizeControl.kt`, `zoom/ZoomMenuPopover.kt`, `zoom/ZoomMenuSlider.kt` and `zoom/ZoomMenuInput.kt`. Check the leading slot in `shared/src/commonMain/kotlin/com/woka/app/shell/GlobalTopBar.kt`.
- Application settings, under `shared/src/commonMain/kotlin/com/woka/feature/settings/`: `SettingsOverlay.kt`, `SettingsOverlayContent.kt`, `SettingsPanels.kt`, `ViewerSettingsPanel.kt`, `ResumeSettingsSection.kt`, `FullscreenPipSettingsSection.kt`, `OsIntegrationSettingsPanel.kt` and new `PlaybackSettingsPanel.kt`. Tool groups live in `shared/src/jvmMain/kotlin/com/woka/feature/settings/EditorSettingsPanel.kt`.
- Toolbar host, under `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/`: `ToolbarPopover.kt`, `PopoverHoverState.kt`, `MediaViewerPlayerOverlays.kt`, `MediaViewerFullscreenOverlays.kt` and `MediaViewerFullscreenBody.kt`. Reuse the viewer palette in `shared/src/commonMain/kotlin/com/woka/core/ui/theme/ViewerChrome.kt`.
- Toolbar contents, under `shared/src/jvmMain/kotlin/com/woka/feature/viewer/video/`: `PlayerSettingsOverlay.kt`, `PlayerSettingsMenu.kt`, `PlayerSettingsPlayback.kt`, `PlayerSettingsSync.kt`, `PlayerChapterSection.kt`, `MediaViewerVolumeOverlay.kt`, `SoundBoostRow.kt`, `SubtitleVerticalOverlay.kt`, `SubtitlePopover.kt` and `SubtitleCustomizePanel.kt`.

## Done when

- `jvmTest/ui/ViewerNavigationUiTest` and `EditorTopBarUiTest` cover filename changes and restoration of the leading slot. Verify a long filename and a large folder's position at 1024×700, including a hidden filmstrip.
- `jvmTest/unit/ZoomScaleTest` and `jvmTest/ui/ViewerZoomUiTest` cover approach to and departure from the opening detent on both sides, separate Fit/Fill defaults, a small image with enlargement off, Actual at 100%, exact input and reset. `EditorZoomFidelityUiTest` covers the shared editor surface.
- `jvmTest/ui/SettingsOverlayUiTest`, `ViewerSettingsPanelUiTest` and `EditorSettingsPanelUiTest` cover navigation, conditional playback rows, independent clear confirmations, and one switch per registry tool. Check the full Viewer page at 1024×700 in both themes.
- Add focused toolbar UI coverage for hover handoff and subtitle pin/dismiss, conditional gear pages and returning Back. Extend `jvmTest/ui/VolumeBoostUiTest` and `CompactTransportUiTest` for the label, 100% marker and PiP. Keep `jvmTest/unit/ChapterSegmentsTest` and `jvmTest/integration/BitmapSubtitleTest` passing.
- Manually compare both themes against the prototype on a bright video in a window and fullscreen. Cover multiple tracks, one track, missing subtitles, bitmap subtitles, the chapter pencil's availability and the shorter audio-only gear.
- `./gradlew.bat :shared:build` passes.
