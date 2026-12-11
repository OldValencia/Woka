# R111-130 — Follow a PDF's links

| | |
|---|---|
| **Order** | After R111-129. Before R111-131 (Contents) |
| **Depends on** | R111-120 (the scroll of pages), R111-129 (the sheet's pointer: `selectText`), R111-103 (a per-page op through the scheduler: `TEXT`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** A click on a link inside a PDF goes where it points. A link to another place in the
document scrolls there. A link to a web page or a mail address opens it in the system's browser or
mail program. Before the click, the hover shows where the link goes.

**Why now.** Every contents page, index and cross-reference in a long PDF is a link. The ISO spec
has 3966 of them (R111-003). Without links, a reader scrolls by hand to a page the document already
offers to open.

## What the files hold

R111-130's probe of the ISO spec, 2026-12-11 (`hayro-probe links`):

- 3966 link annotations: 3915 to a place in the document and 51 to a URI;
- every internal link is a **named** destination: a string looked up in the catalog's
  `/Names` → `/Dests` name tree;
- the value is a dictionary whose `/D` is the explicit destination `[page /XYZ left top zoom]`;
- all 3915 resolve to a page, in 0.4 s for the whole file.

Other files write the destination in other ways: an explicit array in the annotation's `/Dest`, a
`/GoTo` action with `/D`, or a name looked up in the catalog's `/Dests` dictionary (PDF 1.1). The
worker reads all of them.

## Shape

- **What is a link.**
  - An annotation with `/Subtype /Link` on the page, with a rectangle (`/Rect`).
  - Its target is one of two kinds:
    - **a place:** a page, and the height on it that should come to the top, if the destination
      gives one;
    - **a URI:** `/A` with `/S /URI`.
  - Anything else is left out: `/Launch`, `/GoToR` (another file), JavaScript, a destination
    whose page is not found.
- **Which URIs open.** Only `http:`, `https:` and `mailto:`, compared without case. A `file:`
  URI or any other scheme could start a program on the author's machine, so it is not a link
  for Woka: no hand cursor, no hint, no click.
- **The pointer.**
  - Over a link it is a hand, ahead of the I-beam over text.
  - A hint shows at once, 24 dp under the pointer, in `ViewerTooltip`'s look. It says the URI,
    or "Page N" for a place. A URI longer than 80 characters is cut with "…".
  - The hint goes when the pointer leaves the link.
- **A click** (a press and a release within the touch slop) on a link follows it.
  - **A place:** the scroll brings the target page's row to the top of the stage. If the
    destination gives a height, that height is at the top. Sideways is unchanged.
  - **A URI:** it opens through `Desktop.browse`, off the UI thread.
  - A press on a link that moves past the slop is a selection drag, as R111-129's, if it started
    on text. Otherwise it does nothing. The contents page of a spec is one link per line, and its
    text can still be selected.
- **A right click** on a link does what it does today: the selection's menu, if there is a
  selection.
- **Reading.** A page's links are asked for when its sheet is first shown, at `Background`
  priority. They are kept per file, 200 pages, least recently used out, as its text is.
- **Not in this ticket:**
  - a way back after a jump (Alt+←);
  - the URI copied from a right click;
  - links drawn visibly. A PDF draws its own link boxes if it has any.

## Wire: protocol 5

- **New op:** `LINKS`, op 5, body `u32 doc · u32 page`. It is answered by the pool, like `TEXT`.
- **Reply** `OK`: `u32 n` links. Each link is:
  - `f32 left top right bottom`: its rectangle in the page's points, y down, rotation applied, as
    `TEXT`'s boxes;
  - then `u8 kind`:
    - `0` a place: `u32 page` (counted from 0) · `f32 top` (y down, in the target page's points;
      NaN when the destination gives none);
    - `1` a URI: `u32 n` + its bytes. The bytes are UTF-8, or the PDF string's own bytes read
      lossily.
- **`HELLO`** says protocol 5 and the ops `0 1 2 3 4 5`. The client refuses a worker on another
  protocol, as it does today.

**Reading a destination** (`links.rs`):

- An explicit array's first element is a page reference, or an integer page index. The page's
  number comes from matching its object id against `pdf.pages()`.
- The height is the array's top:
  - `/XYZ left top zoom`: index 3;
  - `/FitH top` and `/FitBH top`: index 2;
  - `/FitR left bottom right top`: index 5.
  - A `null` or a missing top is no height.
- The height goes through the target page's `initial_transform(true)`, as the glyphs' boxes do.
- A name tree is searched through `/Kids` by `/Limits`, then in `/Names`, at most 32 levels deep.
- A link's rectangle is its `/Rect` through its own page's transform, normalised. A rectangle
  with no area is left out.
- Everything runs inside `guarded`. A broken annotation is skipped; the rest of the page still
  answers.

## Steps

1. **`natives/pdf/src/links.rs`** (new): `page_links(store, doc, page)`, as above.
   - **`wire.rs`:** `PROTOCOL = 5`, `OPS` adds 5, `Request::Links { doc, page }`, parsed from op 5.
   - **`main.rs`:** `mod links`; the pool answers `Request::Links`.
   - **`README.md`:** protocol 5, the `LINKS` row and its reply.
2. **`core/pdf/PdfLinks.kt`** (new):
   - `sealed interface PdfLinkTarget { Place(page, top: Float?), Uri(uri) }`;
   - `data class PdfLink(left, top, right, bottom, target)`;
   - `sealed interface PdfLinks { Read(links), Failed(reason) }`.

   **`PdfEngine.kt`:** `suspend fun links(page: Int, priority): PdfLinks` on `PdfDocument`.
3. **`core/pdf/worker/`:**
   - **`PdfWire.kt`:** `PROTOCOL = 5`, `LINKS = 5`, `fun links(tag, doc, page)`.
   - **`PdfPageJobs.kt`** (new): `PdfJob.Text` moves here from `PdfJobs.kt`, which is at 134
     lines, beside the new `PdfJob.Links`.
   - **`PdfLinkReplies.kt`** (new): `PdfReplies.links(body): List<PdfLink>?`. It is null for a
     reply that does not parse to its last byte, or a kind it does not know. `PdfReplies.kt` is at
     130 lines.
   - **`WorkerPdfDocument.kt`:** `links()`, refused before the queue like `text()`.
4. **`core/utils/DesktopUtils.kt`** (common `expect`, jvm `actual`): `openInBrowser(uri)` on a
   daemon thread. It is a no-op where `Desktop.Action.BROWSE` is not supported.
   **`feature/viewer/shell/MediaViewerState.kt`:** `var browse: (String) -> Unit = ::openInBrowser`.
   This is how the viewer opens a URI; a test swaps it.
5. **`feature/viewer/document/DocumentLinks.kt`** (new):
   - `class DocumentLinks(read, browse)` keeps the links, 200 pages, observable, as `PageTexts`
     does.
   - It holds `hover` (page, link, pointer) and `jump` (target, raised as an event).
   - `follow(link)` and `fun List<PdfLink>.linkAt(x, y)`: the last drawn link holding the point.
   - `isWebLink(uri)` and `hintOf(target)`.

   **`LinkHint.kt`** (new): `LinkHint(page, links)`, the hint popup, tag `pdf-link-hint`, and
   `LinkJumpEffect(links, view)`, the scroll.
6. **`PageBitmaps.kt`:** `suspend fun links(file, page): List<PdfLink>?`, the same reopen-once as
   `searchable`. It keeps only the URIs that `isWebLink` accepts.
   **`DocumentSelection.kt`:** `PageMarks` gains `links: DocumentLinks`.
   **`SelectionEffects.kt`:** `rememberPageMarks` makes it with `state.browse`.
7. **`SelectText.kt`:**
   - the hand cursor and the hover;
   - a press on a link follows it on release within the slop, or else falls through to the
     selection drag.

   **`DocumentRow.kt`:** asks for its page's links with `LaunchedEffect(file, page)` and draws
   `LinkHint`.
   **`DocumentScroll.kt`:** `LinkJumpEffect` beside `FindRevealEffect`.
8. **`woka_pdf.exe`:** rebuilt with the cross build, so Windows speaks protocol 5.

The ticket is larger than §4a's eight files. The worker's op without the viewer shows the author
nothing, and the viewer cannot follow a link the worker does not read (§4). Two of the new files
are moves that keep files under 150 lines.

## Files

- `natives/pdf/src/links.rs` (new); `wire.rs`, `main.rs`, `README.md`, `tests/worker.rs` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt)
- `shared/src/commonMain/kotlin/com/woka/core/utils/DesktopUtils.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/pdf/`: `PdfLinks.kt` (new), `PdfEngine.kt` (edit);
  - `core/pdf/worker/`: `PdfPageJobs.kt` and `PdfLinkReplies.kt` (new); `PdfWire.kt`,
    `PdfJobs.kt` and `WorkerPdfDocument.kt` (edit);
  - `core/utils/DesktopUtils.kt` (edit);
  - `feature/viewer/shell/MediaViewerState.kt` (edit);
  - `feature/viewer/document/`:
    - new: `DocumentLinks.kt`, `LinkHint.kt`;
    - edit: `PageBitmaps.kt`, `DocumentSelection.kt`, `SelectionEffects.kt`, `SelectText.kt`,
      `DocumentRow.kt`, `DocumentScroll.kt`
- Tests:
  - new: `jvmTest/unit/PdfLinkReplyTest.kt`, `jvmTest/unit/DocumentLinksTest.kt`,
    `jvmTest/ui/PdfLinksUiTest.kt`, `jvmTest/support/PdfLinkFixtures.kt`;
  - edit: the worker's `HELLO` expectations, if any test names protocol 4.

## Tests

- **`cargo test`:**
  - `wire.rs` round-trips op 5;
  - `HELLO` says protocol 5 and ops `0..=5`;
  - `tests/worker.rs` builds a page with four links: an explicit `/Dest` array, a `/GoTo` action, a
    named destination through a `/Names` tree, and a URI. It checks each rectangle (y down) and
    target, the `/XYZ` top through the page's transform, and that a `/Launch` link is left out.
- **`unit/PdfLinkReplyTest`:** a place with a top and one with NaN (top null), a URI, a truncated
  reply (null), an unknown kind (null).
- **`unit/DocumentLinksTest`:**
  - `linkAt` takes the last drawn of two overlapping links and misses outside;
  - `isWebLink` takes `https:`, `HTTP:` and `mailto:` and refuses `file:`, `javascript:` and a
    relative path;
  - `hintOf` says "Page 3" and cuts a long URI.
- **`ui/PdfLinksUiTest`** (the real worker, `PdfLinkFixtures.links`: three pages; page 1 has a
  link to page 3 and a link to `https://example.com/woka`):
  - hovering the URI link shows the hint with the URI;
  - clicking the page link scrolls to page 3, and the position label says 3;
  - clicking the URI link calls `state.browse` with the URI;
  - a drag from the page link's text still selects.

## Done when

- The tests above, `cargo test`, `cargo clippy` and `cargo fmt --check` green, and
  `./gradlew :shared:build` green, with failures elsewhere checked against a clean copy and
  reported. The anti-FQN check is clean, and every file is under 150 lines.
- The ISO spec: the worker answers all 3966 links, 3915 places and 51 URIs, and its contents page's
  links land on the pages its entries name.
- `woka_pdf.exe` rebuilt: it imports only system DLLs and runs as a GUI subsystem program.
- The author, on Windows:
  - the ISO spec's contents page, a click on an entry;
  - a link to a web page;
  - a drag over a contents line, which still selects.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **Tests.**
  - `cargo test`: the wire round-trips op 5, `HELLO` says protocol 5 and ops 0–5. The worker test
    gets five links back, each with its rectangle y down and its target: an explicit `/Dest`, a
    `/GoTo` action, a named destination through the `/Names` tree, the catalog's own `/Dests`, and
    a URI. The `/Launch` link is left out. `cargo clippy` and `cargo fmt --check` are clean.
  - `PdfLinkReplyTest` 3/3 and `DocumentLinksTest` 4/4 are green.
  - `PdfLinksUiTest` is 5/5 green, on the real worker. The fifth test checks a `file:` link: it
    shows no hint, and a click on it opens nothing.
- **Mutations.** Fourteen were made, and each failed at least one test.
  - In the viewer:
    - no scroll on a jump;
    - a URI not opened;
    - the first link at a point taken instead of the last;
    - `file:` accepted;
    - the hint's page counted from 0;
    - every press on a link taken as a click;
    - no hover.
  - In the client and the worker:
    - URIs not filtered when read;
    - NaN kept as a top;
    - bytes after the last link accepted;
    - the `/XYZ` top read from the wrong index;
    - the name tree's `/Limits` misread;
    - the top not passed through the page's transform;
    - `/GoTo` not read.

  The URI-filter mutation first passed, because no test had a link Woka refuses. The `file:` link
  was added to the fixture, and the mutation now fails.
- **The ISO spec** through the worker's pipes:
  - all 756 pages answer 3966 links in 0.13 s: 3915 places, all with a height, and 51 URIs;
  - on the contents page, Foreword goes to page 6, Introduction to page 7, and "2 Conformance" to
    page 9 at 464 pt. The heading's top is at 467 pt in `pdftotext -bbox`.
- **`woka_pdf.exe`** is cross-built for protocol 5. It imports only Windows system DLLs, as before,
  and runs as a GUI subsystem program.
- **Build.** `:shared:build`: 2172 tests, 38 failed, 20 skipped. The failures are the environmental
  baseline, plus `FolderDeleteConfirmUiTest`, which passes alone (2/2).
- **Anti-FQN check:** clean. Every changed file is at most 150 lines.
- **By eye** ([screenshot](../assets/r111-130-link.png)): the hint shows the URI 24 dp under the
  pointer.
- **Deviations:**
  - `PdfJob.Text` became the top-level `PdfTextJob` in `PdfPageJobs.kt`, beside `PdfLinksJob`. A
    nested class cannot live in another file.
  - `PdfReplies.text(ByteBuffer)` is now internal, not private, so `PdfLinkReplies.kt` can read a
    URI with it.

## Checked on Windows (2026-12-11)

- Checked by the author: the ISO spec's contents page, a web link in the browser, a drag over a
  contents line.
