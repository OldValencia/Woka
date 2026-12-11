# R111-103 — Find text in a PDF

| | |
|---|---|
| **Order** | After R111-128. Before R111-129 (select and copy), R111-130 (links) and R111-131 (Contents) |
| **Depends on** | R111-101 and R111-122 (the worker and its client), R111-120 (the scroll of pages) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Ctrl+F, or the pill's Find button, opens a find bar over a PDF. Every match is marked on
its page, the bar counts them ("3 of 12"), and Enter and Shift+Enter step through them, scrolling
each into view, as `#viewer/pdf-search` draws it.

**Why now.** It is the first use of the page's text, and selection (R111-129) and folder search
(R111-117) build on the same text. Without it a 750-page manual can only be read page by page.

## Re-cut

The backlog block "Find, select, copy, links, outline" was four behaviours. Each is one ticket now:

- **this one**, find;
- R111-129 select and copy;
- R111-130 links;
- R111-131 Contents, the outline panel.

All four need the page's text or the document's objects from the worker. Find comes first: it builds
the text the others reuse.

## Shape

- **The text** comes from the worker, one page per request. A `Device` keeps each glyph's Unicode
  and its box, as R111-003's probe did.
  - The box is the glyph's em square in glyph space: x from 0 to its advance, y from −200 to 800
    (units per em 1000). It is mapped to the page's points, y down, rotation applied, as the page is
    laid out. The worker sends its axis-aligned bounds.
  - Invisible text (render mode 3, the text layer of an OCR'd scan) reaches the device and is found.
  - A glyph without Unicode is left out.
  - The probe, 2026-12-11, page 21 of the ISO spec: 2419 glyphs in 3.5 ms; every box covers its
    glyph, italics included.
- **Protocol 4.** `TEXT` (op 4): `u32 doc` · `u32 page`. Its reply: `u32 n` glyphs, each `u32 n` +
  UTF-8 text, then `f32 left top right bottom` in points.
- **A page's searchable string** is its glyphs in drawing order.
  - A space goes between two glyphs on one line with a gap wider than a quarter of the glyph's
    height (R111-003's "7.2.3Comments").
  - A line break between lines is a space.
  - Each glyph's text is NFKC-normalised and lower-cased (`Locale.ROOT`). Runs of white space become
    one space.
  - Every character keeps the index of the glyph it came from. The query is normalised the same way.
- **The search** starts 150 ms after the last key and reads every page from the first, at
  `Background` priority. Hits appear as their pages are read; nothing waits for the whole document.
  - The bar counts what is found so far. Before the first hit it says "Searching…". Once every page
    is read with none, it says "Not found".
  - The current match is the first one at or after the page in view when the search started. Enter
    and Shift+Enter, or the two arrows, step forward and back and wrap around.
  - A new query starts again.
- **A hit** is drawn as one rectangle per line of the match: the union of its glyphs' boxes, padded
  by 1 pt.
  - `matchFill` (`rgba(255, 214, 10, .35)`), and `matchCurrent` (`rgba(255, 149, 0, .62)`) for the
    current one, radius 2 pt.
  - Drawn over the page's bitmap, under nothing else.
- **Stepping** scrolls the current hit's row into view with the hit a third of the way down the
  stage, and sideways when the page is wider than the stage.
- **A page with no text** says so while the bar is open. A glass label "No text on this page", like
  `PagePositionLabel`, sits on its top-left corner. That covers a scan. If no page has text, the bar
  says "No text to search" instead of "Not found".
- **The bar** (`.pdf-find-bar`): glass, radius 12, top-right 16 dp in, in the page-position label's
  place, which hides while the bar is open.
  - It holds: the field (magnifier, "Find in this PDF", 170 dp, on `surfaceHover`); the count (12 sp,
    tabular, at least 64 dp wide); up and down (28 dp, disabled below two hits); `Done`.
- **Keys:**
  - Ctrl+F opens the bar and focuses the field; with the bar open, it selects the field's text.
  - In the field, Enter goes to the next hit, Shift+Enter to the previous one. Esc closes the bar.
  - The field sets `typing`, so the viewer's keys stand aside while it has focus.
  - With the bar open and the field not focused, Esc closes the bar, not the viewer.
- **Closing** clears the hits. The query is not kept. A new file closes the bar.
- **The pill** gets a Find button (magnifier) after Pages across, pressed while the bar is open.

## Steps

1. **`natives/pdf/src/text.rs`** (new):
   - `pub fn page_text(pdf: &Pdf, page: u32) -> Result<Vec<u8>, u8>` interprets the page with a
     `Device` that keeps glyphs (as Shape says) and encodes the reply;
   - `BAD_REQUEST` for a page out of range; the interpretation runs inside `guarded`.
2. **`natives/pdf/src/wire.rs`:** `PROTOCOL = 4`; `OPS` gains 4; `Request::Text { doc, page }`
   parsed from op 4. **`main.rs`:** a pool thread answers it from `store.get(doc)`.
   **`README.md`:** protocol 4, `TEXT`.
3. **`core/pdf/PdfValues.kt`:**
   - `data class PdfGlyph(val text: String, val left: Float, val top: Float, val right: Float,
     val bottom: Float)`;
   - `class PdfPageText(val glyphs: List<PdfGlyph>)`;
   - `sealed interface PdfText { Read(text); Failed(reason) }`.

   **`PdfEngine.kt`:** `PdfDocument.text(page, priority): PdfText`.
4. **`core/pdf/worker/PdfJobs.kt`:**
   - `PdfJob.Render` becomes one of two `PdfJob.OnPage` jobs; `PdfJob.Text(page, answer)` is the
     other;
   - each says its frame, whether it carries pixels and how its reply completes it;
   - `PdfRecord.waiting` holds `OnPage`; `PdfSent.Drawing` carries an `OnPage`.
5. **`PdfWire.kt`:** `PROTOCOL = 4`, `TEXT = 4`, `text(tag, doc, page)`.
   **`PdfReplies.kt`:** `text(body): PdfPageText?`, refusing a count or a length that overruns.
   **`PdfSchedulerSend.kt`**, **`PdfSchedulerReplies.kt`**, **`PdfScheduler.kt`:** send and answer
   `OnPage` jobs alike. **`WorkerPdfDocument.kt`:** `text()` checks the page and queues a
   `PdfJob.Text`.
6. **`feature/viewer/document/PageText.kt`** (new):
   - `class SearchablePage(glyphs)`: the normalised string, a glyph index per character, and
     `fun find(query): List<List<PdfGlyphBox>>`, one rectangle per line of each match;
   - `fun normalisedQuery(text)`.
7. **`feature/viewer/document/DocumentFind.kt`** (new): `class DocumentFind`.
   - State: `query`, `hits: List<FindHit(page, rects)>`, `at`, `searching`, `pagesWithoutText`,
     `noText`;
   - `next()`, `previous()`, `close()`;
   - `suspend fun search(file, pages, from, bitmaps)`, which reads each page through
     `PageBitmaps.text(file, page)`.

   **`PageBitmaps.kt`:** `suspend fun text(file, page): PdfPageText?` at `Background` priority.
8. **`feature/viewer/document/FindBar.kt`** (new): `FindBar(find, state)` as Shape says, with tags
   `PDF_FIND_BAR_TAG`, `PDF_FIND_FIELD_TAG`, `PDF_FIND_COUNT_TAG`, `PDF_FIND_NEXT_TAG`,
   `PDF_FIND_PREVIOUS_TAG`, `PDF_FIND_DONE_TAG`.
9. **`feature/viewer/document/FindHits.kt`** (new):
   - `Modifier.findHits(page, find, scale)` draws a page's hits;
   - `NoTextLabel` with `PDF_NO_TEXT_TAG`;
   - `FindRevealEffect`, which scrolls the current hit into view.

   **`DocumentRow.kt`:** the sheet takes the hits modifier and the label.
   **`DocumentScroll.kt`:** passes `find` down; the position label hides while the bar is open.
   **`DocumentStage.kt`:** owns `DocumentFind` per file and draws `FindBar` top-right.
10. **`feature/viewer/shell/MediaViewerState.kt`:** `var finding by mutableStateOf(false)` and
    `val findEvent = ViewerEvent()`. **`MediaViewerShortcutEffect.kt`:** Ctrl+F on a PDF raises
    `findEvent`; Esc with `finding` and no focused field ends it.
    **`PagesAcrossButton.kt`:** the pill's Find button beside it.
    **`core/ui/theme/Theme.kt`:** `matchFill` and `matchCurrent`, the same in both themes, since the
    page is paper in both.

The ticket is larger than §4a's eight files, and that is deliberate (§4). The text, the search and
the bar are one behaviour. Text with nothing to find it, or a bar with no text behind it, shows the
author nothing.

## Files

- `natives/pdf/src/text.rs` (new), `wire.rs`, `main.rs`, `README.md`, `tests/worker.rs` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt, the cross build)
- `shared/src/jvmMain/kotlin/com/woka/core/pdf/PdfValues.kt`, `PdfEngine.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/core/pdf/worker/PdfJobs.kt`, `PdfWire.kt`, `PdfReplies.kt`,
  `PdfScheduler.kt`, `PdfSchedulerSend.kt`, `PdfSchedulerReplies.kt`, `PdfSchedulerLoss.kt`,
  `WorkerPdfDocument.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/PageText.kt`, `DocumentFind.kt`,
  `FindBar.kt`, `FindHits.kt` (new); `PageBitmaps.kt`, `DocumentRow.kt`, `DocumentScroll.kt`,
  `DocumentStage.kt`, `PagesAcrossButton.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/MediaViewerState.kt`,
  `MediaViewerShortcutEffect.kt` (edit)
- `shared/src/commonMain/kotlin/com/woka/core/ui/theme/Theme.kt` (edit)
- Tests: `jvmTest/support/FakePdfWorker.kt`, `PdfFixtures.kt` (edit);
  `jvmTest/unit/PdfTextReplyTest.kt`, `jvmTest/unit/SearchablePageTest.kt`,
  `jvmTest/ui/PdfFindUiTest.kt` (new)

## Tests

- `cargo test`:
  - `TEXT` of `pages_pdf`'s page answers its glyphs, with a box inside the page;
  - a page out of range is `BAD_REQUEST`; `HELLO` lists op 4 and protocol 4.
- `unit/PdfTextReplyTest`: a reply decodes; a count or a length that overruns is null.
- `unit/SearchablePageTest`:
  - "Revenue" finds "revenue" and "REVENUE";
  - "ﬁ" matches "fi" (NFKC);
  - a gap becomes a space;
  - a match across a line break is two rectangles;
  - a glyph without text is skipped.
- `FakePdfWorker` answers `TEXT` for a file whose text holds `text=word word …`. Each word is a glyph
  run on its own line, so tests decide what is on each page.
- `ui/PdfFindUiTest` (the real worker; `PdfFixtures.words` writes a three-page PDF through PDFBox
  with known words):
  - Ctrl+F opens the bar with the field focused;
  - typing a word on pages 1 and 3 counts "1 of 2" and draws hits on both pages;
  - Enter moves to "2 of 2" and page 3 comes into view;
  - Esc closes the bar and the hits;
  - a word nowhere says "Not found";
  - an image-only page shows "No text on this page".

## Done when

- The tests above, `cargo test` and `./gradlew :shared:build` green (failures elsewhere checked
  against a clean copy and reported), the anti-FQN check clean, every file under 150 lines.
- The bar and the hits checked by eye against `#viewer/pdf-search`.
- Searching the ISO spec (756 pages) for "xref": the time to the first hit and to the end, recorded.
- The author, on Windows, with the rebuilt `woka_pdf.exe`:
  - the ISO spec;
  - an OCR'd scan of their own, if they have one;
  - a scan without a text layer.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **The worker.** `cargo test` is green: 9 unit tests and 8 pipe tests. `cargo fmt --check` and
  `cargo clippy --all-targets` are clean.
  - The pipe test reads the text of a page of its own: Helvetica "Hi there", one page. It does not
    use `pages_pdf`, whose pages have no text.
  - `woka_pdf.exe` was rebuilt with the cross build (`x86_64-pc-windows-gnu`). It imports only
    Windows system DLLs and uses the GUI subsystem. The Linux binary was rebuilt with `build.sh`.
- **The client.** `PdfTextReplyTest` 3/3 is green. `PdfWireTest`, `PdfOpenReplyTest`,
  `PdfDocumentCacheTest`, `PdfEngineTest` and `PdfSchedulerTest` are green too.
- **The viewer.** `SearchablePageTest` 7/7 and `PdfFindUiTest` 5/5 are green; the UI test runs on
  the real worker.
- **Mutations.** Eight were made, and each failed at least one test:
  - the hits never drawn;
  - Ctrl+F ignored;
  - a step that does not scroll;
  - no space for a gap;
  - Esc in the field ignored;
  - the no-text label never shown;
  - a match across lines as one rectangle;
  - the case kept.
- **The ISO spec** (756 pages), through the real worker, from page 1:

  | Query | First hit | All pages | Hits | `pdftotext` |
  |---|---|---|---|---|
  | `xref` | 249 ms | 1.27 s | 64 | 64 |
  | `cross-reference` | 35 ms (warm) | 0.97 s | 220 | 220 |

  A screenshot taken mid-search showed "119 of 135". The bar counts what it has found so far, as
  Shape says; the end count is 220.
- **Build.** `:shared:build`: 2148 tests, 39 failed, 19 skipped.
  - The failures are the environmental baseline, plus `VideoCanvasHoldUiTest` and
    `FolderSelectionTest`.
  - `FolderSelectionTest` passes alone: 8/8.
- **Anti-FQN check:** clean. Every changed file is at most 150 lines.
- **By eye, against `#viewer/pdf-search`** ([screenshot](../assets/r111-103-find.png), the ISO spec
  from page 61):
  - the bar is glass, top-right, with the field, the count, up, down and `Done`;
  - the matches are yellow and the current one is orange.
- **Deviations:**
  - `FakePdfWorker` does not answer `TEXT`. It stood at the 150-line bound. `PdfFindUiTest` uses
    the real worker instead.
  - `matchFill` and `matchCurrent` are in `ViewerChrome.kt` (`Theme.viewer`), beside `page` and
    `pageShadow`, not in `Theme.kt`.
  - `PdfSent` moved out of `PdfJobs.kt` into `PdfSent.kt`, because `PdfJobs.kt` reached 151 lines.
    `PdfSchedulerLoss.kt` needed no change.
  - `PageBitmaps.searchable(file, page)` returns the `SearchablePage`, built off the main thread.
    `DocumentFind.search(pages, from, read)` takes the read as a function; it takes no file and no
    `PageBitmaps`. The search's effect is `FindSearchEffect`, in `DocumentFind.kt`.
  - `FindHits` is a composable inside the sheet, not a modifier. It draws the hits and the
    no-text label.
  - The Find button is in `FindButton.kt`, with `DocumentPillButtons`, because
    `PagesAcrossButton.kt` was near the bound. A click opens the bar, or focuses its field again,
    as the mockup's does.
  - Find's keys are in `shell/FindShortcut.kt` (`findKey`). The window-wide hook and the focused
    player both call it. `MediaViewerState.findable` says that the file shown is pages find can
    read.
  - `DocumentNotice`'s `OK` became `QuietButton`, which the bar's `Done` shares.
  - New: while the bar is open, the owner's notice (R111-128) moves 54 dp down. On a 1024 dp stage
    the two overlapped; the screenshot showed it.
  - A hit near the top of its page cannot sit a third of the way down the stage, because the
    row's offset does not go below zero. The page's top is shown instead.
- **Left to the author, on Windows:**
  - pull the rebuilt `woka_pdf.exe`, or run `build.ps1`. A protocol-3 worker reads no PDF at all;
  - search the ISO spec;
  - an OCR'd scan of their own, if they have one;
  - a scan without a text layer.

## Checked on Windows (2026-12-11)

- Checked by the author: find in the ISO spec, a scan with OCR and a scan without text.
- **Fixed** (`7816f92`): Ctrl+F did nothing in the app. The window's key hook (`WindowKeys`) handed
  it to `MainShell`'s library search before the viewer saw it, and the search field, not on screen,
  logged a `FocusRequester` warning. The shell now asks the screen's handler first. The UI test
  passed all along: it has no window hook.
