# R111-129 — Select and copy a PDF's text

| | |
|---|---|
| **Order** | After R111-103. Before R111-130 (links) and R111-131 (Contents) |
| **Depends on** | R111-103 (the page's text: `TEXT`, `SearchablePage`), R111-120 (the scroll of pages) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** A drag over a page's text selects it, drawn as `#viewer/pdf-select` draws it. Ctrl+C
copies it. A right click on it opens a menu with Copy and Find "…".

**Why now.** Find (R111-103) reads every page's glyphs and boxes; nothing else uses them yet. A
reader that cannot copy a sentence out of a PDF sends the author to another program for the most
common thing after reading.

## Shape

- **What a drag does.**
  - A press on a page's text (inside a glyph's box, 2 pt of slack) starts a selection. The drag
    moves its end.
  - A press anywhere else pans, as it does today (R111-120).
  - The pointer is an I-beam over text.
- **What is selected.**
  - A run of glyphs in drawing order, from the glyph pressed to the glyph nearest the pointer, both
    included. "Nearest" weighs vertical distance four times horizontal, so the pointer stays on its
    line.
  - The selection stays on the page where it started. Past the page's edge, the end is the nearest
    glyph on that page. Selection across pages is not in this ticket.
- **Double-click** selects the word under the pointer: letters and digits on either side, as
  `SearchablePage` strings them.
- **The highlight.**
  - One rectangle per line, the union of its glyphs' boxes, padded 1 pt, radius 2 pt, as find's
    hits are.
  - `pageSelection` is `rgba(76, 111, 224, .3)` (`--page-selection`), the same in both themes.
  - Drawn under find's hits.
- **The copied text.**
  - The glyphs' own text, not lower-cased or normalised. A space goes where find puts one: a gap
    wider than a quarter of the glyph's height, or a blank glyph. A line break becomes `\n`.
  - The ligatures U+FB00–FB06 are copied as their letters (NFKC on those only).
  - Right-to-left text is copied in the order the file draws it.
- **Keys.**
  - Ctrl+C (⌘C) with a selection copies its text. Without one, Ctrl+C copies the file as it does
    today.
  - Ctrl+F with a selection opens find with the selection as its query, whitespace collapsed, at
    most 128 characters.
  - Esc with a selection clears it. Esc again closes the viewer, as today.
- **The menu** (`.context-menu`, `ContextMenuPopup` and `DropdownItem`, as the timeline's).
  - A right click on a page while a selection exists opens it at the pointer: Copy (`Ctrl+C`) and
    Find "…" (`Ctrl+F`).
  - The label quotes the selection, cut to 24 characters with "…". It is the mockup's
    Find “Revenue”.
  - With no selection, a right click on a page opens nothing, as today.
- **What clears it:** a new press on a page, Esc, opening find, another file.
- **What keeps it:** zoom and Pages across. The selection is held in the page's glyph indices, not
  in pixels.
- **No toast on copy.** The mockup shows "Copied". Woka's viewer copies a picture without a toast,
  and this follows Woka.
- **The text** for a page is asked for when its sheet is first shown, at `Background` priority, and
  kept per file. Find reads the same cache: one `TEXT` per page, whichever asks first.

## Steps

1. **`core/ui/theme/ViewerChrome.kt`:** `val pageSelection: Color = Color(0x4D4C6FE0)` beside
   `matchFill`.
2. **`feature/viewer/document/PageText.kt`:** `glyphs`, `sameLine`, `SPACE_GAP` and `rectsOf`
   become `internal`.
   **`PageSelection.kt`** (new), extensions on `SearchablePage`:
   - `fun glyphAt(x: Float, y: Float): Int?`: the glyph whose box, padded 2 pt, holds the point;
   - `fun nearestGlyph(x: Float, y: Float): Int`;
   - `fun wordAt(glyph: Int): IntRange`;
   - `fun selectionRects(range: IntRange): List<PageRect>`;
   - `fun textOf(range: IntRange): String`, as Shape says.
3. **`PageTexts.kt`** (new): `class PageTexts(read: suspend (Int) -> SearchablePage?)`.
   - It keeps 200 pages, least recently used first out. This is `DocumentFind`'s `kept`, moved.
   - `suspend fun get(page): SearchablePage?` and `fun cached(page): SearchablePage?`.

   **`DocumentFind.kt`:** `search(pages, from, texts: PageTexts)`; `kept` goes.
4. **`DocumentSelection.kt`** (new):
   - `class DocumentSelection` holds `page`, `anchor` and `focus` (glyph indices), with `range`,
     `text(texts)`, `start(page, glyph)`, `moveTo(glyph)`, `word(page, range)` and `clear()`;
   - `Modifier.selectText(page, sizeScale, texts, selection, onMenu)`: press, drag, double-click,
     right click, and the I-beam over text. A press off text is left unconsumed, so the scroll's pan
     still takes it;
   - `@Composable BoxScope.SelectionLayer(selection, page, texts, scale)`, tag `pdf-selection-N`.
5. **`SelectionMenu.kt`** (new): `SelectionMenu(at, label, onCopy, onFind, onDismiss)` with
   `PDF_SELECTION_MENU_TAG`, through `ContextMenuPopup` and `DropdownItem` with the keys as trailing
   text.
6. **`DocumentRow.kt`:** the sheet takes `Modifier.selectText` and draws `SelectionLayer` under
   `FindHits`. It asks for its page's text with `LaunchedEffect(file, page)`.
   **`DocumentScroll.kt`:** passes the selection, the texts and the menu callback down.
7. **`DocumentPassword.kt`** (new): `DocumentPassword` moves out of `DocumentStage.kt`, which is at
   147 lines.
   **`DocumentStage.kt`:**
   - owns `PageTexts` and `DocumentSelection` per file;
   - writes the selection's text to `state.selectedText`;
   - clears the selection on `state.selectionCleared` and when find opens;
   - draws `SelectionMenu`.
8. **`feature/viewer/shell/MediaViewerState.kt`:** `var selectedText: String?`,
   `var findSeed: String?` and `val selectionCleared = ViewerEvent()`.
   **`FindShortcut.kt` → `DocumentKeys.kt`:** `documentKey(state, event)` handles find's keys,
   Ctrl+C with a selection (`copyTextToClipboard`), Esc with a selection, and Ctrl+F seeding
   `findSeed`. `fun MediaViewerState.openFind()` is shared with the menu and the pill.
   **`FindField.kt`** (new): `FindField` moves out of `FindBar.kt`, at 149 lines.
   **`FindBar.kt`:** on `findEvent`, takes `findSeed` into the query and selects the field's text.

The ticket is larger than §4a's eight files. Selecting with nothing to copy, or a copy with nothing
to select, shows the author nothing (§4). Four of the files are moves that keep files under 150
lines.

## Files

- `shared/src/commonMain/kotlin/com/woka/core/ui/theme/ViewerChrome.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/`:
  - new: `PageSelection.kt`, `PageTexts.kt`, `DocumentSelection.kt`, `SelectionMenu.kt`,
    `DocumentPassword.kt`, `FindField.kt`;
  - edit: `PageText.kt`, `DocumentFind.kt`, `DocumentRow.kt`, `DocumentScroll.kt`,
    `DocumentStage.kt`, `FindBar.kt`, `FindButton.kt`
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/`:
  - `MediaViewerState.kt`, `MediaViewerShortcutEffect.kt`, `MediaViewerPlayerModifier.kt` (edit);
  - `FindShortcut.kt` renamed to `DocumentKeys.kt`
- Tests: `jvmTest/unit/PageSelectionTest.kt`, `jvmTest/ui/PdfSelectUiTest.kt` (new)

## Tests

- `unit/PageSelectionTest`:
  - `glyphAt` hits a glyph and misses the margin;
  - `nearestGlyph` stays on the pointer's line;
  - `wordAt` stops at spaces and punctuation;
  - `textOf` keeps the case, puts a space at a gap and `\n` between lines, and copies "ﬁ" as "fi";
  - `selectionRects` gives a rectangle per line.
- `ui/PdfSelectUiTest` (the real worker, `PdfFixtures.words`):
  - a drag over "Revenue grew" on page 1 selects that text and draws `pdf-selection-1`;
  - a double-click selects "quarter";
  - a drag starting in the margin selects nothing;
  - a right click opens the menu with Copy and Find “Revenue grew”. Find opens the bar with that
    query, counting "1 of 1", and clears the selection;
  - Esc clears the selection, and the viewer stays open;
  - Ctrl+C puts the text on the clipboard. This is checked where a display exists, skipped when
    headless.

## Done when

- The tests above and `./gradlew :shared:build` green (failures elsewhere checked against a clean
  copy and reported), the anti-FQN check clean, every file under 150 lines.
- The highlight and the menu checked by eye against `#viewer/pdf-select`.
- The author, on Windows:
  - a paragraph of the ISO spec copied into a text editor;
  - a double-click on a word;
  - a drag in the margin that still pans.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **Tests.**
  - `PageSelectionTest` 6/6 is green.
  - `PdfSelectUiTest` is 5/5 green, on the real worker. The Ctrl+C test is skipped here, because
    the machine is headless and has no clipboard; it runs where a display exists.
  - `PdfFindUiTest` 5/5 and `SearchablePageTest` 7/7 still pass with find reading through
    `PageTexts`.
- **Mutations.** Eleven were made, and each failed at least one test:
  - the drag's end never moving;
  - a press in the margin keeping the selection;
  - a double-click selecting one glyph;
  - a right click ignored;
  - Esc keeping the selection;
  - the menu's Find dropping the selection's text;
  - the selection never drawn;
  - a space glyph not copied as a space;
  - a ligature copied as itself;
  - opening find keeping the selection;
  - no slack around a glyph.

  The space-glyph mutation first passed: in the tests every space was also wider than the gap rule.
  A case with a narrow space glyph was added, and the mutation now fails.
- **Build.** `:shared:build`: 2160 tests, 38 failed, 20 skipped.
  - The failures are the environmental baseline, plus `FolderKeysTest` and `FolderViewModelTest`.
  - Both pass alone: 7/7 and 6/6.
- **Anti-FQN check:** clean. Every changed file is at most 150 lines.
- **By eye, against `#viewer/pdf-select`** ([screenshot](../assets/r111-129-select.png)):
  - the selection is blue over the line;
  - the menu opens at the pointer, with Copy and Find “…” and their keys.
- **Found by running it:**
  - Compose's `awaitFirstDown` waits for the primary button, so a right click never reached the
    gesture. The gesture now waits for any `Press`.
  - A press between two glyphs took the first glyph whose slack held it. It now takes the nearest
    glyph.
- **Deviations:**
  - Find “…” quotes 20 characters, not 24. With 24, the menu cut off its `Ctrl+F` at 280 dp.
  - The menu is 280 dp wide; `ContextMenuPopup`'s default is 180 dp. The mockup's `.context-menu`
    is at least 216 px and grows with its text.
  - The gesture is in `SelectText.kt` and the effects are in `SelectionEffects.kt`, beside
    `DocumentSelection.kt`, to keep each file under 150 lines.
  - The pill's Find calls `openFind` from `PagesAcrossButton.kt`, where `pagesAcrossFor` builds
    the pill's control. `FindButton.kt` is unchanged.
  - `SearchablePage`'s `chars` and `owners` became `internal` too, for `wordAt`.
  - The UI test's reading helpers are in `jvmTest/support/PdfSelecting.kt`.
- **Left to the author, on Windows:**
  - copy a paragraph of the ISO spec into a text editor;
  - double-click a word;
  - drag in the margin, which should still pan;
  - Ctrl+C, which the headless run here did not check.

## Checked on Windows (2026-12-11)

- Checked by the author: a paragraph of the ISO spec into a text editor with Ctrl+C.
