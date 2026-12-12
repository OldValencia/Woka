# R111-137 — Triple-click, Shift+click and Ctrl+A

| | |
|---|---|
| **State** | Built 2026-12-12; the author's check on Windows open |
| **Order** | Fourth reader ticket of 1.1.2, after R111-136 |
| **Depends on** | R111-136 (selection across pages) |
| **Scene** | `#viewer/pdf-select-pages` (described in its notes) |
| **Feature** | [Woka 1.1.2 — the reader's additions](../pdf-reader.md) |

**Goal.** The selection ways a reader expects of a PDF reader besides a drag.

## Decided (the author, 2026-12-12)

- **Shift+click, not Ctrl+click.** Shift is what Acrobat, browsers and Word use; Ctrl+click means
  other things elsewhere, and Ctrl is the wheel's zoom here. Shift+click selects from the
  selection's start, or from the last click on text with nothing selected, to the glyph nearest the
  click, on any page; again moves the end. On a link it selects, and does not follow.
- **A triple-click selects the line**, not a paragraph: a PDF holds no paragraphs, and guessing them
  from gaps and indents fails in columns, notes and tables (memory: no uncertain heuristics).
- **Ctrl+A selects every page** of the document. Not while a field has the keys (find's keeps its
  own Ctrl+A), not on a locked PDF.

## Built (2026-12-12)

- `SelectText.kt`: a click count (single, double, triple, then single again); Shift+click before
  the link's click; `DocumentSelection.caret`, the last click on text, cleared by a press off it.
- `PageSelection.kt`: `lineAt` — the glyphs on the clicked glyph's line, the spaces at its ends left out.
- `DocumentSelection.kt`: `extend(from, to)`; the last page's end may be past its glyphs (select
  all, before that page is read) and is taken as its last.
- Copy no longer needs every page of the selection kept: `selectionCopy` reads each page through
  `PageTexts.peek`, kept or not, and joins them (`fullText`). Ctrl+C and the menu's Copy both raise
  it. This lifts R111-136's 200-page limit. `selectedText` is the whole text while every page is
  read, and the selection's start (`preview`) until then: Find's seed and the menu's name for it.
  `SelectionEffects` no longer reads the selection's pages ahead.
- Tests: `PageSelectionTest` (`lineAt`), `PdfSelectKeysUiTest` (new): a triple-click, a Shift+click
  onto page 3, Ctrl+A and its Copy.
- By hand, for the author: a triple-click; a click then a Shift+click two pages on, and again;
  Shift+click on a link; Ctrl+A on the 756-page ISO file, then Ctrl+C, and paste the text somewhere.
