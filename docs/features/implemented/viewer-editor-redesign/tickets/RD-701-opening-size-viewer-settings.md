# RD-701 — Opening size per kind, and one Viewer in Settings

| | |
|---|---|
| **Order** | twelfth, after RD-601; RD-801 and RD-802 close the release |
| **Depends on** | nothing |
| **Feature** | [Viewer and Editor Redesign](../viewer-editor-redesign.md) |

**Goal.** Open every picture and every video in its own default size — Fit unless Settings says
Fill — never in the size the last file was left at, keep small pictures at actual size unless
asked, and put everything about viewing into one Settings category, `Viewer`.

**Why now.** It is the size item of 1.0.9 in `next_steps.md`, and the author called the present
behaviour unacceptable (2026-11-29). Today there is one default for everything (`scalePreset`, or
`defaultZoomPercent` with `defaultUseZoom`), and `Remember zoom & size` writes every change back
into it: a photo zoomed to 300 % opens the next, unrelated photo at 300 %, and a Fill picked for a
film opens photographs in Fill. The author's `settings.json` read `rememberSizeState: true`,
`scalePreset: "Fill"` (2026-11-29). `Fit` also enlarges a 64 px icon to the whole window, which
Photos does not. In Settings, `Media Viewer` and `Video Player` read as two places for what the
user knows as one window, and `PiP` holds a single switch.

## Decided with the author (2026-11-29)

- **Nothing about size is remembered between files.** A zoom or size changed on a file lasts while
  that file is on screen. The next one — by arrow, from the grid, or opened directly
  (`Woka.exe <path>`) — starts at its kind's default. `Remember zoom & size` and the default zoom
  percentage go, setting and code. The one carry that stays is the same file into fullscreen/PiP
  and back (`PipManager.isTransitioningToMain`), which is one file, not memory.
- **Two kinds, two defaults:** Pictures (photos, GIF and every other animated or multi-frame image,
  i.e. `MediaItem.Image`) and Videos. Each is `Fit | Fill`, default **Fit**. No `Actual size`
  default for either: on a large file it opens at an absurd zoom. The zoom menu of an open file
  keeps Actual.
- **No short-video/film boundary.** The backlog block's boundary was a duration guess, and with
  nothing remembered it decides nothing.
- **`Enlarge small pictures`, off by default.** Off, a picture smaller than the window shows at
  actual size, as Photos does; on, it is stretched to the default size.
- **One `Viewer` category** replaces `Media Viewer`, `Video Player` and `PiP`, laid out readably,
  in the order a file meets it (step 1).

## Proposed in this ticket, confirmed by the author (2026-11-29)

- **The switch decides what Fit and Fill mean for a picture, everywhere in the viewer** — at
  opening, in the zoom menu, on the double tap back to Fit and on `Reset`. Off, neither stretches
  a picture past actual size (the resolved percentage is capped at 100). Otherwise opening a small
  icon at 1:1 and then picking `Fit` from the menu would suddenly blow it up, and `Reset` would
  not return to how the file opened. A video always stretches.
- **A track (`MediaItem.Audio`) follows Videos**: it is played in the player, not looked at.

## Steps

1. **Prototype first — done 2026-11-29.** `woka/settings.js`: `Media Viewer`, `Video Player` and
   `PiP` become one `Viewer` with sections `Opening` (hint; `Pictures` and `Videos` as labelled
   `Fit | Fill` rows — a new `pick` row type; `Enlarge small pictures`), `Carousel`,
   `Resume playback`, `Time`, `Tracks`, `System`, `Fullscreen & PiP` (Ambient fill, Always on
   Top). `library.css`: `.set-pick` — label left, a 160 px segmented control right. Checked with
   `shot.mjs` at 1024 × 700, both themes: `#library/settings`, then the `Viewer` panel, scrolled
   to the end, and a click on `Fill`.
2. **The settings model.**
   - `WokaSettings`: remove `scalePreset`, `rememberSizeState`, `defaultUseZoom`,
     `defaultZoomPercent`, `sizeSchemaVersion` and `SIZE_SCHEMA_VERSION`. Add
     `pictureSize: ScalePreset = ScalePreset.Fit`, `videoSize: ScalePreset = ScalePreset.Fit`,
     `enlargeSmallPictures: Boolean = false`, each with a comment citing RD-701. Old keys in a
     `settings.json` are ignored (`ignoreUnknownKeys`); no migration — Woka has no users.
   - `SettingsRepository` / `LibrarySettingsImpl`: remove `setScalePreset`,
     `setRememberSizeState`, `setDefaultUseZoom`, `setDefaultZoomPercent`; add
     `setPictureSize(preset)`, `setVideoSize(preset)` (both coerce `Original` to `Fit` — the UI
     never offers it) and `setEnlargeSmallPictures(enabled)`.
   - `SettingsMutator`: start from `WokaSettings()`. `SettingsStore`: delete `migrateSizeSchema`
     and decode directly; it only ever acted on records older than version 1.
3. **The size state.** `SizeMode.kt`:
   - `SizeMode.Preset(preset, enlarge: Boolean = true)`.
   - `startSizeMode(settings, item: MediaItem?)`: `MediaItem.Image` →
     `Preset(settings.pictureSize, enlarge = settings.enlargeSmallPictures)`; anything else →
     `Preset(settings.videoSize)`.
   - `SizeMode.forItem(item, settings)`: a `Preset` on a `MediaItem.Image` takes
     `enlarge = settings.enlargeSmallPictures`; anything else is returned as is.
   - Delete `persistSizeState`.
   - `ZoomScale.percentIn`: a `Preset` with `enlarge = false` resolves to
     `min(presetPercent(…), ACTUAL_PERCENT)`. `ScaleMath.computeGraphicsScale`: its preset scale is
     capped at `1f / fitScale` when `enlarge` is false.
   Every comparison elsewhere reads `.preset` (`ZoomMenuPopover`, `SizeControl`), so the flag
   needs no other reader.
4. **The readers.**
   - `MediaViewerScreenEffects`: both `startSizeMode(settings)` calls take `activeItem`.
   - `sizeModeSetter(state, item, settings)` (`MediaViewerHandlers`) sets
     `state.sizeMode = mode.forItem(item, settings)` and writes nothing; `MediaViewerScreen` passes
     `activeItem`. Every viewer control reaches the state through it — zoom menu, pill, keys,
     double tap.
   - `MediaViewerFullscreenWindow`: `onFsSizeModeChange` only sets `PipManager.sizeMode`.
   - `PipManager.openPip`: the default is `startSizeMode(settings, item)`.
5. **Settings: one `Viewer`.**
   - `ViewerSettingsPanel(settings, repo)` (new): the sections of step 1 in order. It takes its
     value and repository like `PipSettingsPanel` did, so it can be composed over a throwaway
     repository in a UI test; `VideoPlayerSettingsPanel` reached for `AppDependencies` and had
     none. The `Resume playback`, `Time`, `Tracks` and `System` blocks move from
     `VideoPlayerSettingsPanel` as they are; `Carousel` from `MediaViewerSettingsPanel`.
   - `ViewerOpeningSection(settings, repo)` (new): `PanelHint`, two rows of a private
     `SettingsPickRow(label, options, selected, onSelect, modifier)` — the label at 13 sp on the
     left, `SegmentedControl` in a 160 dp box on the right, tagged `settings-pictures-size` and
     `settings-videos-size` — and `SettingsToggleRow` for the switch.
   - `FullscreenPipSettingsSection` (renamed from `AmbientSettingsSection`): `Fullscreen & PiP`
     with Ambient fill and Always on Top.
   - Delete `MediaViewerSettingsPanel`, `VideoPlayerSettingsPanel`, `PipSettingsPanel`.
     `SettingsOverlayContent`: categories `Appearance`, `Library`, `Viewer` (`Icons.Static.Eye`),
     `Editor`, `OS Integration`, `About`. Correct the KDoc that names the deleted panels
     (`EditorSettingsPanel` ×2, `SettingsComponents`, `SettingsMinutesStepper`,
     `ResumeSettingsSection`, `EditorSettingsPanelUiTest`).
6. **Tests.**
   - `unit/SizeModeTest`, rewritten: a picture opens at `pictureSize` with the switch's `enlarge`,
     a video and a track at `videoSize`; a capped Fit on a picture smaller than the panel resolves
     to 100 % and to a graphics scale of `1 / fitScale`; on a larger one to the fit; with
     `enlarge` to the fit either way; `forItem` caps a picture's preset and leaves a video's and a
     `Zoom` alone.
   - `unit/WokaSettingsTest`: the round trip and the shipped defaults use the new fields; a file
     carrying the old keys loads.
   - `integration/SettingsPersistenceTest` and `SettingsRecordsTest`: the size-schema and
     zoom-clamp cases go; the three new fields survive a restart; `Original` is coerced to `Fit`.
     `integration/SizeStatePersistenceTest` is deleted with `persistSizeState`.
   - `ui/SettingsOverlayUiTest`: the category list is the new one; `Viewer` shows `OPENING` and,
     scrolled, `Always on Top`; `Fill` in `settings-videos-size` reaches `videoSize`, the switch
     reaches `enlargeSmallPictures`.

## Files

`docs/mockups/design/woka/{settings.js, library.css}` (edit, step 1);
`core/data/{WokaSettings, SettingsRepository}.kt` (commonMain, edit),
`core/data/{LibrarySettingsImpl, SettingsMutator, SettingsStore}.kt` (jvmMain, edit);
`feature/viewer/shell/{SizeMode, ZoomScale, ScaleMath, MediaViewerScreenEffects,
MediaViewerHandlers, MediaViewerScreen, MediaViewerFullscreenWindow}.kt`, `feature/viewer/pip/PipManager.kt` (edit);
`feature/settings/{ViewerSettingsPanel, ViewerOpeningSection}.kt` (new),
`feature/settings/FullscreenPipSettingsSection.kt` (renamed from `AmbientSettingsSection`),
`feature/settings/{MediaViewerSettingsPanel, VideoPlayerSettingsPanel, PipSettingsPanel}.kt` (deleted),
`feature/settings/SettingsOverlayContent.kt` and the KDoc sites of step 5 (edit); the tests of step 6.
Over §4a's eight, on purpose: the setting and every reader of it are one behaviour (§4), and the
author builds each block whole (§4a waived, 2026-11-25). Every `.kt` is measured with `wc -l`
before it is touched.

## Done when

- The prototype's `Viewer` panel matches the app's in both themes (step 1's scenes).
- Opening a photo after zooming another to 300 % shows it at Fit; a video after a photo set to
  Fill opens at the Videos default; a 64 px PNG opens at 100 % with the switch off and fills the
  window with it on.
- `Media Viewer`, `Video Player` and `PiP` are gone from Settings; everything they held is under
  `Viewer`.
- `rememberSizeState`, `defaultUseZoom`, `defaultZoomPercent`, `scalePreset`, `sizeSchemaVersion`
  and `persistSizeState` have no hit in `shared/src` (grep).
- The tests of step 6 pass. The anti-FQN grep is clean on every edited `.kt`; no `.kt` is over
  150 lines.
- `./gradlew.bat :shared:build` is green.

## As built (2026-11-29)

Steps 2–6 in code. Where the build left the steps, and why:
- **`enlarge` is on the whole `SizeMode`** — `Zoom(percent, enlarge)` as well as
  `Preset(preset, enlarge)` — and `presetPercent`, `snapToPreset` and `sizeModeFor` take it
  (default `true`). Step 3 put the flag on `Preset` alone and left the snap points uncapped, so on
  a 64 px icon with the switch off the wheel, `Ctrl +`, the slider and the pill's stepper snapped
  onto the uncapped Fit (~1560 %), the cap threw the picture back to 100 %, and it could be zoomed
  no further; the menu read `Fit · 1563%` while a click on it gave 100 %. Fixed by the author's
  decision (2026-11-29): four files over the step — `SizeControl` and `MediaViewerZoomActions`
  pass the current mode's flag into `sizeModeFor`, `ZoomMenuPopover` and `ZoomMenuSlider` label
  and place the presets at their capped percentages. On a small picture with the switch off, Fit,
  Fill and Actual all read 100 %, and a percentage there snaps to Actual.
- **`forItem` sets the flag on both variants** and on everything: a picture takes the switch,
  anything else `true`. `startSizeMode(settings, item)` is `Preset(<kind's default>).forItem(…)`.
- **`SettingsPickRow`'s modifier goes on the row**, not the 160 dp box: `code-style/composable.md`
  puts `modifier` on the outermost node. The test tag on the row still holds only that row's
  segments.
- **`ViewerSettingsPanelUiTest` is a new file** rather than more cases in `SettingsOverlayUiTest`,
  which was already at 163 lines (author, 2026-11-29). The overlay test only had its category
  names changed and did not grow. The panel's own cases compose `ViewerOpeningSection` alone
  for the clicks; the switch is found as the one clickable without text.
- **`SettingsStore`'s comment** gave "zoom steps while "remember" is on" as its example of a
  burst of writes; it now says the volume slider.
- The Done-when grep has one intended hit: `WokaSettingsTest`'s fixture of a file carrying the
  removed keys.
