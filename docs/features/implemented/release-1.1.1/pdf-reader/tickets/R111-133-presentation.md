# R111-133 — Presentation

| | |
|---|---|
| **Order** | After R111-132; the last of the viewer's extras |
| **Depends on** | R111-132 (`drawPage`, night reading, `DocumentPillControl`), R111-130 (`DocumentLinks.jumpTo`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Show a PDF one page at a time on the whole screen, as `#viewer/pdf-present` draws it:
the pill's Present button or F5 starts it, and Esc or its Exit button leaves on the page shown.

**Why now.** Showing a PDF to a room is what a viewer is asked for after reading it, and the 1.1.5
slideshow reuses this mode (`release-1.1.1.md`).

## Shape

The author's answers, 2026-12-11 (`release-1.1.1.md`, Decisions):

- **Start:** the pill's Present button (`#pdf-present-button`, Phosphor's `presentation`, tooltip
  "Present (F5)"), after Night reading, hidden for a locked PDF; or F5 on a PDF's pages. It starts
  on the page in the position label.
- **The screen:** a window of its own over the whole screen, black, the page fitted whole and
  centred, nothing else on it. Night reading applies as in the viewer. The display stays on while
  it is up, as for a film (`KeepAwakeWhile(AwakeLevel.Display)`).
- **Turning:** →, ↓, Space, Page Down and a click on the screen go to the next page; ←, ↑,
  Shift+Space and Page Up to the previous; Home and End to the first and the last. Past either end
  nothing happens. The next page is drawn ahead, at background priority, so a turn does not wait.
- **The controls** (`.pdf-present-bar`, the author: "Esc alone looks like a bug"): at the bottom,
  centred, ‹, "4 / 24", ›, a divider, and "Exit" with a ×, tooltip "Exit presentation (Esc)". They
  and the pointer show on a mouse move and on a turn, and go after 2.5 s of stillness, as
  fullscreen's chrome does; they stay while the pointer is on them. ‹ is disabled on the first page,
  › on the last.
- **Leaving:** Esc or Exit closes the window, and the viewer shows the page that was on screen.

## Steps

1. **`feature/viewer/shell/MediaViewerState.kt`:** `var presenting by mutableStateOf(false)`,
   back to false when the file changes (`DocumentStage`'s `onDispose`).
   **`DocumentKeys.kt`:** `event.key == Key.F5 && state.findable -> state.presenting = true`.
2. **`feature/viewer/document/DocumentPillControl.kt`:** `onPresent`; **`FindButton.kt`** draws the
   Present button after Night reading. **`Icons.kt`** and `composeResources/drawable/presentation.svg`
   (new).
3. **`feature/viewer/document/PresentationKeys.kt`** (new): `fun presentationMove(event, page,
   count): Int?`, the page a key goes to, or null for a key it does not take; Esc is the caller's.
4. **`feature/viewer/document/PresentationContent.kt`** (new): `PresentationContent(file, sizes,
   page, night, onPage, onExit)`: the black stage, the page through `PageBitmaps.render` at the
   bucket that fits the screen, drawn by `drawPage` with the page's pictures while night reading is
   on, and the next page rendered at `PdfPriority.Background`. A primary click goes on. The
   pointer is `HIDDEN_CURSOR` (`shell/HiddenCursor.kt`, made `internal`) while the controls are away.
5. **`feature/viewer/document/PresentationBar.kt`** (new): the controls, with tags
   `pdf-present-bar`, `pdf-present-previous`, `pdf-present-next` and `pdf-present-exit`; visible by
   `ChromeVisibility` (`shell/FullscreenChromeVisibility.kt`), poked on a move and on a turn, held
   while hovered.
6. **`feature/viewer/document/PresentationWindow.kt`** (new): an undecorated `Window` with
   `WindowPlacement.Fullscreen`, brought to the front and focused as `MediaViewerFullscreenWindow`
   is. `onPreviewKeyEvent` runs `presentationMove`, and Esc calls `onExit`. It holds
   `PresentationContent` and `KeepAwakeWhile`.
7. **`feature/viewer/document/DocumentStage.kt`:** while `state.presenting`, draws
   `PresentationWindow` from `state.frameIndex`; on exit sets `presenting = false` and calls
   `marks.links.jumpTo(PdfLinkTarget.Place(page, top = null))`.

## Files

- `shared/src/commonMain/`: `core/ui/icons/Icons.kt` (edit); `composeResources/drawable/presentation.svg` (new)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/`:
  - `shell/`: `MediaViewerState.kt`, `DocumentKeys.kt`, `HiddenCursor.kt` (edit);
  - `document/`: `PresentationKeys.kt`, `PresentationContent.kt`, `PresentationBar.kt`,
    `PresentationWindow.kt` (new); `DocumentPillControl.kt`, `FindButton.kt`, `DocumentStage.kt` (edit)
- Tests: `jvmTest/unit/PresentationKeysTest.kt`, `jvmTest/ui/PdfPresentationUiTest.kt` (new)

## Tests

- **`unit/PresentationKeysTest`:** every key of Turning, on page 1, a middle page and the last, of
  24; Shift+Space goes back; a key it does not take is null.
- **`ui/PdfPresentationUiTest`** (the real worker, `PresentationContent` in a test host, not the window):
  - it opens on the page given; → and a click turn; End goes to the last page, where › is disabled;
  - Exit calls `onExit` with the page on screen;
  - the bar is shown after a move, and gone after 2.5 s of stillness (`mainClock`);
  - in the viewer, F5 and the Present button set `state.presenting`; a locked PDF has no button.

## Done when

- The tests above green, and `./gradlew.bat :shared:build` green. The anti-FQN check is clean, and
  every file is under 150 lines.
- The screen and its controls checked by eye against `#viewer/pdf-present`.
- The author, on Windows: a presentation of the ISO spec started with F5 and the button; turning by
  keys, click and the controls; Exit and Esc land on the page shown; the display does not sleep.
- The pdf-reader status row says **done**, with the date.

## Checked

- **Departures from the steps.**
  - `presentationMove(key, shift, page, count)` takes the key and Shift rather than the event, so
    its test needs no `KeyEvent`. The window ignores the key-up of a key it takes.
  - `HiddenCursor.kt` is unchanged: its `hideCursorWhen` is already `internal`, and the
    presentation uses it.
  - The idle clock is `rememberPresentationChrome` in `PresentationKeys.kt`, over `ChromeVisibility`:
    fullscreen's `rememberChromeVisibility` reads a film and popovers the presentation does not
    have. It sits beside the keys because `PresentationBar.kt` went past 150 lines with it.
  - `DocumentStage` calls `PresentationOf` (in `PresentationWindow.kt`), which reads night reading
    and lands the viewer on the page shown, so the stage grew by one line.
  - The pill's button is tagged `pdf-present-button` (`PDF_PRESENT_BUTTON_TAG`); `pdf-present` is
    the presentation's stage. Its test is in `PagesAcrossUiTest`.
  - F5 is not taken while a field has the keys.
- **Tests:** `PresentationKeysTest` 4, `PdfPresentationUiTest` 4 (through the real worker),
  `PagesAcrossUiTest` 6, green on Windows.

## Checked on Windows (2026-12-11)

- Checked by the author.
