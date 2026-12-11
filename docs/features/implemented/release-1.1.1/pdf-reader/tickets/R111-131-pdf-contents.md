# R111-131 — Contents: a PDF's outline

| | |
|---|---|
| **Order** | After R111-130. Last of the reader's "Find, select, copy, links, outline" |
| **Depends on** | R111-130 (destinations resolved in the worker: `links.rs`; the jump: `LinkJumpEffect`), R111-120 (the scroll of pages and the page strip) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** The pill's Contents button opens the outline panel, as `#viewer/pdf-contents` draws it.
A click on an entry scrolls to its place. The entry for the page in view is marked.

**Why now.** A long PDF's outline is how a reader moves through it: the ISO spec has 823 entries
over 756 pages. Links (R111-130) already resolve every kind of destination in the worker; the
outline's entries use the same destinations.

## What the files hold

R111-131's probe of the ISO spec, 2026-12-11 (`hayro-probe tree`):

- 823 entries, five levels deep: 31, 163, 293, 280 and 56 entries at levels 0 to 4;
- every entry has a `/Dest`, a named destination (a string), as its links do;
- every title is UTF-16BE with a byte order mark (`FE FF`).

A PDF's title is a "text string": UTF-16BE with `FE FF`, UTF-8 with `EF BB BF` (PDF 2.0), or
PDFDocEncoding, which is Latin-1 except 0x18–0x1F and 0x80–0x9F.

## Shape

- **The button** (`#pdf-contents`): in the pill between Pages across and Find, with the mockup's
  glyph, three lines with a dot before each. Its tooltip is "Contents". It is pressed while the
  panel is open, tinted as Find's button is, and a second click closes the panel. Like the other
  PDF buttons, it is hidden for a locked PDF.
- **The panel** (`.pdf-contents-panel`).
  - It sits 12 dp from the stage's left and 16 dp from its top, 264 dp wide, and at most the
    stage's height less 212 dp tall. It has a glass background, a 1 dp border, a 12 dp radius and
    6 dp padding.
  - Its heading says "Contents" (13 sp, semibold), with a × to close it. The heading stays; the
    rows scroll under it (the author, 2026-12-11).
  - The pages move right to make room: the stage's left inset is 296 dp while the panel is open,
    instead of 96 dp.
  - The page strip hides while the panel is open, and comes back when the panel closes.
  - The panel stays up while the viewer's chrome hides on idle. It is the author's choice, not
    chrome.
- **The rows** (`.pdf-toc-row`).
  - Each row has the title on the left and the page number on the right, at 12 sp, in tabular
    figures and the tertiary colour. Rows are 13 sp, with 6 × 10 dp padding and a 7 dp radius.
  - A row at level 0 is in the primary colour. Deeper rows are in the secondary colour, indented
    24 dp at level 1 and 12 dp more for each level after that, up to level 4. Deeper levels are
    indented as level 4.
  - A long title is cut to one line with "…". The full title is the row's tooltip.
  - Hover is `surfaceHover`.
  - An entry without a destination, or whose page is not found, shows its title with no page
    number. It cannot be clicked.
- **The current entry** is the last entry, in outline order, whose page is at most the page in
  view (`frameIndex`), as the mockup's `renderContents` picks it. It is drawn in `accentSoft`, with
  text in `accent`. When the panel opens, it scrolls so the current entry is in view.
- **A click** on a row scrolls to its destination, as a link does (R111-130). The page comes to the
  top, with the destination's height at the top if it gives one. The panel stays open.
- **No outline:** the pill offers no Contents button (the author, 2026-12-11). An outline that
  cannot be read counts as none. The panel's "This PDF has no contents." (`.pdf-panel-empty`)
  stays for a panel opened some other way.
- **Reading.** The outline is asked for once the pages open, at `Visible` priority, and kept while
  the file is shown (the author, 2026-12-11: before, the first time the panel opened).
- **The titles:**
  - decoded in the worker as a text string;
  - control characters become spaces;
  - runs of whitespace collapse to one space, and the ends are trimmed;
  - an empty title is "Untitled".
- **A broken outline.** A `/Next` or `/First` chain that comes back to an entry already seen stops
  there. The walk also stops after 10,000 entries and below level 32.
- **Not in this ticket:**
  - folding levels (`/Count`), and the entries' `/C` colour and `/F` style;
  - the keyboard in the panel;
  - an outline entry's actions other than `/GoTo`.

## Wire: protocol 6

- **New op:** `OUTLINE`, op 6, body `u32 doc`. It is answered by the pool.
- **Reply** `OK`: `u32 n` entries, in outline order (depth first). Each entry is:
  - `u8 level`;
  - `u32 n` + UTF-8 title, decoded as above but not yet cleaned;
  - `u32 page`, counted from 0, or `0xFFFFFFFF` for none;
  - `f32 top`, as `LINKS` gives it (NaN for none).
- **`HELLO`** says protocol 6 and ops `0 1 2 3 4 5 6`.
- **`dests.rs`** (new): `links.rs`'s `Book` and `looked_up` move here, so links and the outline
  resolve destinations with the same code. An entry's destination is its `/Dest`, or its `/A`
  when that is `/GoTo`.

## Steps

1. **`natives/pdf/src/dests.rs`** (new): `Book` and `looked_up`, moved from `links.rs`. `Book`
   gains `fn of(&self, item: &Dict) -> Option<(u32, Option<f32>)>`, a link's or an entry's place.
   - **`outline.rs`** (new): `outline(store, doc)` walks `/Outlines` from `/First`. It guards
     against cycles by object id and stops at the 10,000-entry and level-32 bounds. It holds
     `fn text_string(bytes) -> String`.
   - **`wire.rs`:** `PROTOCOL = 6`, `OPS` adds 6, `Request::Outline { doc }`.
   - **`main.rs`:** `mod dests`, `mod outline`; the pool answers `Request::Outline`.
   - **`README.md`:** protocol 6 and the `OUTLINE` row.
2. **`core/pdf/PdfOutline.kt`** (new):
   - `data class PdfOutlineEntry(val level: Int, val title: String, val place: PdfLinkTarget.Place?)`;
   - `sealed interface PdfOutline { Read(entries), Failed(reason) }`.

   **`PdfEngine.kt`:** `suspend fun outline(priority): PdfOutline` on `PdfDocument`.
3. **`core/pdf/worker/`:**
   - **`PdfWire.kt`:** `PROTOCOL = 6`, `OUTLINE = 6`, `fun outline(tag, doc)`.
   - **`PdfPageJobs.kt`:** `PdfOutlineJob`. It goes through `OnPage`, like the page jobs, because it
     is sent only once its document is open in the running worker.
   - **`PdfOutlineReplies.kt`** (new): `PdfReplies.outline(body): List<PdfOutlineEntry>?`. It is
     null for a body that does not end with its last entry. The title is cleaned here.
   - **`WorkerPdfDocument.kt`:** `outline()`.
4. **`core/ui/icons/Icons.kt`** and `composeResources/drawable/list_bullets.svg` (new): Phosphor's
   `list-bullets`, the mockup's contents glyph.
5. **`feature/viewer/shell/MediaViewerState.kt`:** `var contents by mutableStateOf(false)`.
   It goes back to false when the file changes, as `finding` does in `DocumentStage`.
   **`MediaViewerPlayer.kt`:** `showStrip` is false while `state.contents` is true.
6. **`feature/viewer/document/`:**
   - **`PagesAcrossButton.kt`:** `PagesAcrossControl` gains `contents` and `onContents`.
   - **`FindButton.kt`:** `DocumentPillButtons` draws `ContentsButton` between Pages across and
     Find.
   - **`ContentsButton.kt`** (new): the button, tag `pdf-contents`.
   - **`ContentsPanel.kt`** (new): `ContentsPanel(entries, current, onPick, onClose)`, with tags
     `pdf-contents-panel` and `pdf-toc-row-N` (counted from 1), and the empty text.
   - **`DocumentContents.kt`** (new):
     - `class DocumentContents(read)` reads the outline once;
     - `fun currentEntry(entries, page): Int?`;
     - `fun cleanTitle(raw): String`.
   - **`DocumentLinks.kt`:** `fun jumpTo(place)`, which `follow` uses too.
   - **`DocumentStage.kt`:** draws the panel over the stage while `state.contents` is true. The
     reading goes through `PageBitmaps.outline(file)`.
   - **`DocumentScroll.kt`:** the left inset is 296 dp while the panel is open.
7. **`woka_pdf.exe`:** rebuilt with the cross build, for protocol 6.

The ticket is larger than §4a's eight files. The worker's op without the panel shows the author
nothing, and the panel has nothing to list without the op (§4).

## Files

- `natives/pdf/src/dests.rs` and `outline.rs` (new); `links.rs`, `wire.rs`, `main.rs`, `README.md`,
  `tests/worker.rs` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt)
- `shared/src/commonMain/`: `kotlin/com/woka/core/ui/icons/Icons.kt` (edit);
  `composeResources/drawable/list_bullets.svg` (new)
- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/pdf/`: `PdfOutline.kt` (new); `PdfEngine.kt` (edit);
  - `core/pdf/worker/`: `PdfOutlineReplies.kt` (new); `PdfWire.kt`, `PdfPageJobs.kt` and
    `WorkerPdfDocument.kt` (edit);
  - `feature/viewer/shell/`: `MediaViewerState.kt`, `MediaViewerPlayer.kt` (edit);
  - `feature/viewer/document/`:
    - new: `ContentsButton.kt`, `ContentsPanel.kt`, `DocumentContents.kt`;
    - edit: `PagesAcrossButton.kt`, `FindButton.kt`, `DocumentLinks.kt`, `DocumentStage.kt`,
      `DocumentScroll.kt`, `PageBitmaps.kt`
- Tests:
  - new: `jvmTest/unit/PdfOutlineReplyTest.kt`, `jvmTest/unit/DocumentContentsTest.kt`,
    `jvmTest/ui/PdfContentsUiTest.kt`;
  - edit: `jvmTest/support/PdfLinkFixtures.kt`, which gains `outlined` and `bare`.

## Tests

- **`cargo test`:**
  - `wire.rs` round-trips op 6, and `HELLO` says protocol 6 and ops 0–6;
  - `outline.rs`'s `text_string` decodes UTF-16BE with a BOM (a surrogate pair included), UTF-8
    with a BOM, and PDFDocEncoding (`0x80` is "•", `0xE9` is "é");
  - `tests/worker.rs`: an outline of three entries over two levels, by an explicit destination, a
    named one and a `/GoTo` action, comes back in order with its levels, titles, pages and tops. A
    `/Next` that loops back ends the walk. A document without `/Outlines` answers no entries.
- **`unit/PdfOutlineReplyTest`:** entries with and without a place; a truncated body (null); a
  title with a tab and doubled spaces, cleaned.
- **`unit/DocumentContentsTest`:**
  - `currentEntry` before the first entry's page is null; on a page between two entries it is the
    earlier one; with two entries on one page it is the later one;
  - `cleanTitle` gives "Untitled" for blank.
- **`ui/PdfContentsUiTest`** (the real worker, `PdfLinkFixtures.outlined`: three pages, with the
  entries "Summary" → page 1, "Details" → page 3, and "Costs" under "Details" → page 3):
  - the Contents button opens the panel with the three rows; the strip hides; the × closes it and
    the strip comes back;
  - "Summary" is marked current on page 1;
  - a click on "Costs" scrolls to page 3, the position label says "Page 3 of 3", and "Costs" is
    marked;
  - a PDF without an outline (`bare`) says "This PDF has no contents.".

## Done when

- The tests above, `cargo test`, `cargo clippy` and `cargo fmt --check` green, and
  `./gradlew :shared:build` green, with failures elsewhere checked against a clean copy and
  reported. The anti-FQN check is clean, and every file is under 150 lines.
- The ISO spec: the worker answers 823 entries over levels 0–4, every one with a page, and the
  titles read as `pdftotext`'s contents page has them.
- The panel checked by eye against `#viewer/pdf-contents`.
- `woka_pdf.exe` rebuilt: it imports only system DLLs and runs as a GUI subsystem program.
- The author, on Windows: the ISO spec's Contents, a jump deep into section 7, the current entry
  following the scroll.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **Tests.**
  - `cargo test`: the wire round-trips op 6, and `HELLO` says protocol 6 and ops 0–6. The
    `text_string` test decodes all three encodings. The worker test gets the outline back depth
    first: an explicit destination, a named one in UTF-16 ("Détails") and a `/GoTo` action, each
    with its level, title, page and top. A child shared by two parents is listed once. A document
    without `/Outlines` answers no entries; an unknown document is refused. `cargo clippy` and
    `cargo fmt --check` are clean.
  - `PdfOutlineReplyTest` 3/3 and `DocumentContentsTest` 3/3 are green.
  - `PdfContentsUiTest` is 4/4 green, on the real worker, and `PagesAcrossUiTest` 4/4, with the
    Contents button beside Pages across.
- **Mutations.** Sixteen were made, and each failed at least one test.
  - In the worker:
    - the guard against an entry reached twice removed;
    - the UTF-16 byte-order mark not recognised;
    - PDFDocEncoding's upper table read from the wrong index;
    - a child given its parent's level;
    - destinations not read.
  - In the client and the viewer:
    - a click on a row not jumping;
    - the current entry's page compared with `<` instead of `<=`;
    - the strip not hidden;
    - a title not cleaned;
    - an entry without a page given page −1;
    - the outline read again on every opening;
    - the current row not marked;
    - no text for an empty outline;
    - the Contents button wired to Find;
    - the left inset not widened;
    - Contents not closed when the file changes.

  Three passed at first:
  - The guard against an entry reached twice: hayro itself refuses a reference back up the chain
    it is resolving, so a `/Next` loop never reached it. The fixture now shares a child between two
    parents, and the mutation fails.
  - The left inset and the reset on a file change: the UI test now checks that the pages move right
    past the panel, and that another file opens with Contents closed.
- **The ISO spec** through the worker's pipes: 823 entries in 0.068 s over levels 0–4 (31, 163,
  293, 280 and 56), every one with a page and a top. Titles such as "Bézier" and "Printer’s" read
  as `pdftotext` has them. In the viewer the panel opens on page 57 with "7.5.8.2
  Cross-Reference Stream Dictionary" current and scrolled into view
  (`assets/r111-131-contents.png`).
- **The panel against `#viewer/pdf-contents`:** as the mockup has it, the heading scrolls with the
  rows, and at a 1024-wide window the owner-restrictions notice, centred at the top, overlaps the
  panel's right edge.
- **Departures from the steps.**
  - There is no `ContentsButton.kt`. Find's button became a private `PillIconButton` in
    `FindButton.kt`, and Contents uses it.
  - `cleanTitle` is in `core/pdf/PdfOutline.kt`, and the reply cleans the titles.
  - The outline is read by `readOutline` in `DocumentContents.kt` through the document cache,
    not by `PageBitmaps.outline`: `PageBitmaps.kt` is at 140 lines. It opens the document again
    once if the cache closed it in between.
  - The rows are in `ContentsRows.kt` (new), to keep `ContentsPanel.kt` under 150 lines.
  - No `bare` fixture: `PdfFixtures.words` has no outline.
  - The panel opens with three rows above the current one.
- **`woka_pdf.exe`** is cross-built for protocol 6. It imports only Windows system DLLs, as before,
  and runs as a GUI subsystem program.
- **Build.** `:shared:build`: 2183 tests, 36 failed, 20 skipped. The failures are the
  environmental baseline only.
- **Anti-FQN check:** clean. Every changed file is at most 150 lines.

## Checked on Windows (2026-12-11)

- Checked by the author: Contents on the ISO spec, a jump deep into section 7, the current entry
  following the scroll.
- **Changed** (`7816f92`, the author): a PDF without an outline offers no Contents button. The
  outline is read once the pages open, not when the panel does.
- **Changed** (the author): the heading no longer scrolls away with the rows; it sits above them
  and only the rows scroll. While the panel is open the owner's notice is centred over the pages,
  right of the panel (`CONTENTS_PANEL_END`, 276 dp), so at 1024 px it no longer covers the panel.
  The mockup has both. `PdfRestrictionUiTest` checks the notice starts right of the panel; without
  the shift it fails (the notice from 202 px, the panel to 270).
