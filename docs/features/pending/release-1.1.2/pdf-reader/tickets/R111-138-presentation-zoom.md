# R111-138 — Zoom in a presentation

| | |
|---|---|
| **State** | Built 2026-12-12; the author's check on Windows open |
| **Order** | Fifth and last reader ticket of 1.1.2, after R111-137 |
| **Depends on** | R111-133 (presentation) |
| **Scene** | `#viewer/pdf-present-zoom` |
| **Feature** | [Woka 1.1.2 — the reader's additions](../pdf-reader.md) |

**Goal.** A small figure or a footnote on a slide can be read without leaving the presentation.

## As the scene draws it

- The viewer's zoom pill in the presentation's bar, between the page and Exit: −, "Fit · N%" or
  "N%" with its menu (Fit, Fill, Actual, the slider, the percentage field, Reset), +. Fit is the
  whole page on the screen, Fill the screen's width, Actual the printed size.
- Ctrl + wheel and Ctrl + = / − / 0 (0 = Fit), ⌘ too.
- A page larger than the screen moves by dragging or the wheel; a press that dragged turns nothing,
  a click turns as before.
- A new page keeps the zoom and starts at its top. A size picked from the menu puts the page back
  at its top. Leaving the presentation forgets the zoom: the next one starts at Fit.
- The controls stay up while the menu is open; the keys go to the menu's field meanwhile.

## Built (2026-12-12)

- `PresentationZoom.kt` (new): the zoom's state (a `SizeMode` reckoned against the screen and the
  page at Actual), its keys, Ctrl + wheel read at the initial pass, and the press that drags or turns.
- `PresentationZoomPill.kt` (new): the viewer's `SizeControl` in the dark look. `SizeControl` tells
  its owner when its menu opens (`onMenuOpen`).
- `PresentationPage.kt` (new): the page drawn one to one at rest and at a quarter-octave while the
  zoom moves, tiled past 4096 px as the viewer's deep zoom is (R111-123), night reading kept.
- `PresentationContent.kt`: the page in two scrolls, centred while smaller than the screen; the
  next page drawn ahead at its own zoom. `PresentationWindow.kt` takes the zoom's keys and hands the
  page `PageMarks` instead of night and pictures apart.
- Tests: `PdfPresentationZoomUiTest` (new): starts at Fit, + and Ctrl + wheel zoom in, a drag at
  400 % turns nothing and a click then does, the zoom kept on the next page, the bar kept while the
  menu is open.
- By hand, for the author: F5, Ctrl + wheel onto a figure, drag about, click on; the pill's menu
  (Fill, Actual, the slider, typing 250); Ctrl + 0; night reading at 400 %; leave and present again.
