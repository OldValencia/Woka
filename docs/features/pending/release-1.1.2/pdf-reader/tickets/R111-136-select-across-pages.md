# R111-136 — Select text across pages

| | |
|---|---|
| **State** | Built 2026-12-12; the author's check on Windows open |
| **Order** | Third reader ticket of 1.1.2, after R111-135 |
| **Depends on** | R111-129 (select and copy), shipped in 1.1.1 |
| **Scene** | `#viewer/pdf-select-pages` |
| **Feature** | [Woka 1.1.2 — the reader's additions](../pdf-reader.md) |

**Goal.** A drag that starts on a page's text carries the selection over the page's edge onto the
next pages, as a reader expects; R111-129 kept it on the page it started on.

## Shape (the scene, approved 2026-12-12)

- The selection runs from the glyph pressed to the glyph nearest the pointer, on whichever page the
  pointer is over, or the nearest page when it is between pages or beside them. Every page between
  the two ends is selected whole. Pages across: reading order is page order, left page then right.
- Held near the stage's top or bottom (32 dp), the drag scrolls the pages under it, faster the
  further into the edge, at most 24 dp a tick of 16 ms; it keeps scrolling while the pointer stands
  still there. The ticks run only while the pages move: at the document's end it waits for the
  pointer.
- Copy and Ctrl+C join the pages' text with a line break; a page without text adds nothing. The
  menu is R111-129's, on a right click on any page of the selection; Copy page copies the page
  clicked.
- A double-click still selects a word; a press off the text still clears the selection.

## Built (2026-12-12)

- `DocumentSelection.kt`: the selection is two `PageGlyph` ends (page, glyph); `pages`,
  `rangeOn(page, count)`, and `text` joining pages. `PageMarks` and `PageMenuAt` moved out to
  `PageMarks.kt`, which keeps `DocumentSelection.kt` under 150 lines; the menu's place is a
  `PageMenuAt` (`menu`), as the page menu's was.
- `SelectAcross.kt` (new): `SheetPlaces`, where each sheet on the stage is; `selectAcross` on the
  list, which follows the drag at the initial pass, so it lasts while the page it started on scrolls
  out of composition, and keeps the pan from taking it; `edgePull`.
- `SelectText.kt`: a press on text marks `pressed` and registers the sheet's place; the drag loop
  moved to `selectAcross`.
- `SelectionEffects.kt`: reads the text of every page of the selection, for Copy of pages scrolled
  past. The text cache keeps 200 pages; a selection over more copies nothing.
- Tests: `SelectionRangeTest` (new), `PdfSelectPagesUiTest` (new): three across, page 1 onto page 3;
  one across, held at the bottom, the drag scrolls to page 3.
- By hand, for the author: a drag over a page's edge, one across and two across; held at the bottom
  and the top; Ctrl+C and the menu's Copy; a double-click; a press off the text.
