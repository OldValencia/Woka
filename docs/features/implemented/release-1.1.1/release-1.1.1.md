# Woka 1.1.1 — PDF

**Shipped 2026-12-11.** Every reader ticket is done; R111-002 and R111-003 closed for 1.1.1, their rest
carried by 1.1.3 (1.1.2 until 2026-12-12). [Release notes](release-notes-1.1.1.md). The native MSI checked by the author
2026-12-11: PDF, opening, the native image; Ctrl + wheel zoom jerking, found then, goes to [1.1.2](../../pending/release-1.1.2/release-1.1.2.md).

## Scope

PDF becomes a format Woka opens and reads. Planned for 1.1.1 by the author on 2026-11-23, with an
editor, tools and printing added on 2026-12-10. On 2026-12-11 the author released the reader alone
as 1.1.1: the release had grown too large, and the editor, the tools, folder search and printing
moved to 1.1.2, every later release one version on. On 2026-12-12 the author split 1.1.2: the
reader's additions stay [1.1.2](../../pending/release-1.1.2/release-1.1.2.md), the editor and the tools are
[1.1.3](../../pending/release-1.1.3/release-1.1.3.md), every later release one version on again. Until then
a PDF has no Edit in the grid's menu, the viewer's pill or its right-click (`PDF_EDITING_ENABLED`).
The release covers:

- opening a PDF from the grid, Explorer, a drop or a file association, and reading it in the viewer;
- finding, selecting and copying text, following links and the outline, opening protected files;
- copying a page, night reading, a presentation mode.

This file keeps the architecture of both releases: 1.1.3's parts write through PDFBox as
"Keeping an edit" below says.

**Not in it:**
- OCR or any AI API: a scan without a text layer offers no search or copy;
- filling forms;
- editing a page's own text;
- cryptographic signing;
- PDF/A conformance;
- opening several files at once (a known gap, `next_steps.md` → Backlog).

## Parts

Split on 2026-12-10, when the first block was promoted: 4 tickets and 18 blocks were more than the
fifteen per feature `tickets.md` sets. Each part keeps its own status table; this file keeps the
architecture and the decisions, and no ticket rows. The [backlog](tickets/backlog.md) holds the
reader's one open block.

| Part | What it owns | State |
|---|---|---|
| [`foundation/`](foundation/foundation.md) | The engine research (R111-001, R111-003), the prototype scenes (R111-002), two fixes (R111-004, R111-005) | Done; what is left of R111-002 and R111-003 is carried by 1.1.3 |
| [`pdf-reader/`](pdf-reader/pdf-reader.md) | The worker that draws pages, the grid and the viewer, protected files, text, links and the outline, viewer extras | 101–103, 110, 119–125 and 127–133 done, checked by the author on Windows 2026-12-11; 117 and 118 moved to 1.1.2, now 1.1.3; 126 moved to `next_steps.md` |
| [`pdf-editor/`](../../pending/release-1.1.3/pdf-editor/pdf-editor.md) | The page list and save, tools on a page, assembling, redaction, stamps, revisions and signatures | Moved to 1.1.2, now 1.1.3 (the author, 2026-12-11, 2026-12-12) |
| [`pdf-tools/`](../../pending/release-1.1.3/pdf-tools/pdf-tools.md) | Pages to images, the optimizer, splitting and extracting, document info and metadata, clean scan, compare, folder search, printing | Moved to 1.1.2, now 1.1.3 (the author, 2026-12-11, 2026-12-12) |

Order: `foundation/`, then the reader 101 → 122 → 119 → 120 → 121 → 102 → 103, then the viewer
extras 110 → 132 → 133. R111-005 comes first: the build is red until it lands. 1.1.3's order and
dependencies are [its own](../../pending/release-1.1.3/release-1.1.3.md#parts).

## Architecture

### Two engines, one seam

Reading and writing are separate jobs. **Writing is PDFBox** — already bundled for `.ai`, Apache 2.0,
and the only candidate with a Java API for page import, rotation, annotations, encryption and
incremental save. **Reading** (rendering, text with glyph boxes, links, outline) is **hayro**, in a
process of its own (the author, 2026-12-10, after R111-003). R111-001 had picked PDFium; R111-003
found that PDFium ends the process on a JPEG 2000 file it was not built to survive, and that hayro
is as fast and closer on JPEG 2000. The reader sits behind one interface, so the viewer, the grid
and the editor never name the library. MuPDF and Poppler are not used: AGPL and GPL, and Woka stays
MIT.

### Reading in a worker process

hayro runs in `woka_pdf`, a small Rust program Woka ships beside itself and starts on first use. Woka
sends it requests on its standard input and reads replies on its standard output: open a document
(a path and a password), the pages' sizes, a region of a page drawn at a scale as RGBA pixels, close.
Why a process and not a library called in Woka's own:

- **A failure inside the engine cannot take Woka down.** A panic is caught inside the worker and
  answered as an error; an abort, a stack overflow or running out of memory end only the worker,
  which Woka restarts. Chrome keeps PDFium in a sandboxed process for the same reason.
- **Memory comes back.** hayro's cache grows while a long document is read and is not returned to
  the system in place (R111-003); ending the worker returns all of it.
- **A slow page can be cancelled** by ending the worker, which hayro has no call for.
- **Nothing native enters the JVM or the GraalVM image**: no FFM binding, no reachability metadata.

The worker is one process drawing on 2 to 4 threads at once (the author, 2026-12-10; R111-003: 4.1 s
on one thread, 1.1 s on four). Woka's side (`core/pdf/`, R111-122) sends the most urgent request
first — a page on screen before the grid's covers, the covers before a search — and works out which
file to blame when the worker dies with several requests in it.

The cost is a copy of every drawn region through a pipe — 8 MB for an A4 page at 144 DPI, a few
milliseconds — and one more binary to build per platform. Whether PDFium joins hayro in the same
worker, for what hayro lacks or as a second opinion, is decided after R111-003's Windows checks (the
author, 2026-12-10); the worker is where it would go, so it is isolated in the same way.

### The viewer

A PDF is a kind of its own, `MediaKind.Document` (the author, 2026-12-10): a document of pages, not
a many-frame image, so the reader's scroll, the 1.1.4 comic mode and later converted documents share
one stage. It keeps the image viewer's frame strip as the page strip. The main area is a
**vertical continuous scroll**, as every PDF reader has it, with 1, 2, 3 or 4 pages side by side (the
author, 2026-12-10: a book layout would surprise a user who expects a PDF reader). ←/→ go to the
previous and next **file** in the folder, as for any other media; the pages scroll.

Only visible pages are rendered, at screen scale, from a cache bounded in bytes; deep zoom renders
the visible region of a page, never the whole page at that scale. A document is never rasterized
whole (minimal resource use).

The grid shows page 1 as the tile, through the existing still-cover path and thumbnail cache.

### Keeping an edit: incremental update

The image editor keeps a recipe beside untouched pixels; history and Revert follow from that. PDF has
the same shape built in: an **incremental update** appends changed objects after the original bytes
and leaves those bytes as they were. Woka's save:

- **Save** appends one update holding the edit and Woka's recipe (a private dictionary). Revert cuts
  the file back to the original length, verified by a stamp of the original's tail.
- Any PDF reader shows the edited document; a signature over the original bytes reads as "changed
  after signing" rather than broken.
- The file never shrinks under Save, even when pages are deleted. **Export** writes a flat PDF:
  markup burned into the page, the recipe and the history gone. **Optimize** writes a full file too.
- A save that fails or is cancelled leaves the original untouched (the existing atomic-write path).

Markup is native PDF annotations: every reader shows them, and they stay movable and removable.
Adjust and filters apply to the **images inside a page** — what a scan needs — and rasterize a whole
page only on an explicit choice, because that loses search, copy and vector sharpness.

### Assembling is the editor

Merging PDFs, building a PDF from images and saving picked pages as a new PDF are one surface: the
editor's page list, opened with different initial pages. Each source page is a reference (document,
page, rotation) until the save writes it; PDF pages are imported as PDF pages, never rasterized.

### Images into a PDF

- A JPEG goes in byte for byte (DCT passthrough): no loss, no growth.
- A lossless source (PNG and alike) goes in Flate-compressed.
- A format PDF cannot hold (HEIC, AVIF, JXL, WebP, RAW, PSD, HDR) is decoded through Woka's own
  decoders and written as JPEG, quality 90 by default.

### Native image

PDFBox already runs in the native image (`ReachabilityRules`). Every new path — text extraction,
encryption, font mapping, annotations — is exercised under the agent, and each ticket is checked on
the native MSI. The worker is a separate program, so the native image needs nothing for it beyond
starting a process.

### Test files

The author's own PDFs stay where they are: never copied into the repo, named in reports by a neutral
label ("scan, 15 pages"). Fixtures for tests are generated by PDFBox inside the tests.

### What later releases expect from this one

From the author's local plan (`next_steps.md`, not in git), so a session without it knows what the
seams have to carry:

- **Drag and drop** (a requirement for every new format): a single PDF dropped from Explorer opens.
  Several files open nothing and show a notice; that is a known gap with no version, and opening
  them in turn, merging or assembling is decided later.
- **1.1.4: PDF as a comic.** A comic mode over the 1.1.1 viewer: single pages or spreads, left to
  right or right to left, navigation, the position kept. Pages come straight from the PDF, never
  converted to images on disk or to CBZ, and the document is untouched. The viewer's layout must
  leave room for a second reading mode.
- **1.1.4: a PDF inside a ZIP/RAR.** Opened from the archive without extracting it to disk. The reading
  interface therefore takes a source, not only a `File`. The worker reads a path today; hayro holds
  a document's bytes in memory, so an archive entry is sent to it as bytes by a request added then.
- **1.1.5: two files side by side**, for images, PDF, CBZ/CBR and video, mixed types included. It
  reuses R111-116's comparison.
- **1.1.5: slideshow.** It reuses R111-133's presentation mode.
- **1.1.5: contact sheet**, saved as an image or a PDF. It reuses R111-106's writer.
- **1.1.6: "Continue"** lists unfinished films, comics and PDFs with their last position. R111-120
  keeps the page and the position within it.
- **1.1.8: printing images and contact sheets**, through R111-118's path. Checked without a physical
  printer, through "Microsoft Print to PDF". Check the resulting document's pages and their order,
  paper size, orientation, scale, margins and absence of clipping, the cancelled dialog and print
  errors. Record what a virtual printer cannot confirm: hardware margins, duplex, trays, colour,
  drivers.
- **No version yet: bookmarks, pins, tags and categories.** Named bookmarks on a PDF page, consistent
  with folder pins and the "Continue" position.

## Open

- How the file kind is modelled: PDF as an image kind, or a new document kind. Settle in R111-119
  against the grid's counting and filtering.
- Whether "folder → PDF" includes subfolders. Settle in R111-106.
- Page size and image placement options for images into a PDF. Settle in R111-002.

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-11-23 | PDF reading, a minimal editor, images → PDF, pages → images, merge, picked pages → PDF in 1.1.1 | The author |
| 2026-11-23 | No OCR, no AI API | A scan without a text layer does not promise search or copy |
| 2026-12-10 | Vertical continuous scroll, 1–4 pages across | Every PDF reader works this way; a book layout breaks expectations |
| 2026-12-10 | ←/→ switch files, not pages | Pages scroll vertically |
| 2026-12-10 | The grid shows page 1; the viewer shows every page with the frame strip | Reuses the HEIC/GIF component |
| 2026-12-10 | No separate "PDF as a folder of pages" grid | The page strip and the editor's page list cover it |
| 2026-12-10 | The editor gets the image editor's tools that apply to a page, markup included | The author |
| 2026-12-10 | Owner restrictions are not enforced; a notice says so, and the editor can set or clear them | The author |
| 2026-12-10 | Saving an encrypted PDF asks each time: keep, change or remove the password | The author |
| 2026-12-10 | A signed PDF warns before the editor opens, not before save | The warning is useless after the work is done |
| 2026-12-10 | Forms and existing annotations are shown and carried, not edited | The author |
| 2026-12-10 | Edits are kept as an incremental update with a recipe; Revert restores the original bytes | Same model as images; PDF supports it natively |
| 2026-12-10 | No Photoshop-style layers: the original bytes plus the update and its annotations are the editable layers; Export writes a flat PDF | Layered private data is what makes 30 MB PDFs |
| 2026-12-10 | Images go in as they are where PDF can hold them; size is the optimizer's job | Efficient by default, smaller on request |
| 2026-12-10 | Pages → images: the user picks the format and DPI; PNG at 150 DPI by default | A4 at 150 DPI is 1240×1754: readable, not huge |
| 2026-12-10 | Several dropped files open nothing and show a notice | Woka opens one file; a known gap |
| 2026-12-10 | `.pdf` is registered in the MSI's file associations | The author |
| 2026-12-10 | The optimizer and the editor's full tool set stay in 1.1.1 | The author |
| 2026-12-11 | hayro alone draws PDF, in the `woka_pdf` worker; PDFium does not join it | hayro drew every file tried, including the one that crashes PDFium; a second engine adds a build per platform for nothing (R111-101) |
| 2026-12-11 | Woka opens one file at a time; how several open waits in `next_steps.md` (R111-126) | The author |
| 2026-12-11 | Copy a page: Ctrl+C with nothing selected copies the page in the position label as a picture, and a page's right-click menu has Copy page; the selection's menu has it too, without a key | The author (R111-110) |
| 2026-12-11 | Night reading inverts the pages' lightness and leaves every picture in them as it is, a scan included | The worker knows where each picture is drawn: no guess (R111-132) |
| 2026-12-11 | Presentation: a pill button and F5; one page on the whole screen, arrows, Space and Page keys turn, Esc leaves on the page shown; a mouse move shows ‹ n / m › and Exit, because Esc alone looks like a bug | The author (R111-133) |
| 2026-12-11 | A PDF's password is kept in memory until Woka closes, per file; nothing drawn from a protected PDF is written to disk | Proposed in R111-102, for the author to confirm: a file reopens without asking, and its pages do not outlive the password in the cache folder |
| 2026-12-10 | PDFium reads, PDFBox writes | R111-001: PDFBox renders 3.6× slower on the median page, same fidelity; the author agreed |
| 2026-12-10 | Re-check the engines for the best possible choice; code from MIT/BSD/Apache projects may be taken and rewritten | The author: the fastest, best, most efficient solution, not the better of two |
| 2026-12-10 | Two save modes stay: Save (incremental, with the recipe, revertible) and Export (flat, no history). A dialog explains the difference | The author: what Save keeps is the point, and the user needs to know it |
| 2026-12-10 | All in 1.1.1: split, extract images and attachments, copy a page, document info, metadata editing, redaction, watermark, clean scan, photo → PDF, revisions, signature verification, version compare, folder search, presentation, night reading, signature image | The author. R111-003 researches them before they become tickets |
| 2026-12-10 | PDF printing moves from 1.1.6 to 1.1.1; the print path is picked after R111-003 | The author: a PDF without printing is incomplete |
| 2026-12-10 | The engines are PDFium, PDFBox and hayro, hayro first to study; MuPDF and Poppler are not used, Woka stays MIT | Going GPL needs GraalVM Community Edition, which builds and runs slower (the author); R111-003: neither beat PDFium or hayro on the pdf.js corpus |
| 2026-12-10 | Before the editor tickets are specified, confirm PDFBox covers them (R111-104) | The author: the basic editor must work; gaps are solved then |
| 2026-12-10 | "1–4 pages" is pages side by side in a row, picked by a pill button; Fit, Fill and Actual as for photos | R111-002; the author approved |
| 2026-12-10 | The tile and the carousel crop a page from its top; a locked PDF shows a lock | R111-002; the author approved |
| 2026-12-10 | Pages stay paper-white in both themes; only night reading darkens them | R111-002; the author approved |
| 2026-12-10 | The app reproduces the approved reader scenes of `woka.html` one to one | The author: it looks the way it was meant to |
| 2026-12-10 | The release is split into parts: `foundation/`, `pdf-reader/`, `pdf-editor/`, `pdf-tools/`, with one shared backlog | `tickets.md`'s fifteen per feature; the author |
| 2026-12-10 | The reader is hayro in a worker process of its own; PDFium in the same worker is decided after R111-003's Windows checks, and R111-101 stays open until then | The author: hayro first, fail-safe; R111-003: PDFium ends the process on a JPEG 2000 file |
| 2026-12-10 | R111-101 is re-cut into the worker (101), Woka's client (122), the grid and the viewer (119), the scroll (120) and the drop notice (121) | `tickets.md` §4a: one ticket per sitting; each part complete on its own |
| 2026-12-10 | R111-122 is rebuilt before R111-119: `core/pdf/`, a source in and pixels out, priorities and cancellation, the review's six bugs fixed | The author, after the architecture review: the shape served one caller |
| 2026-12-10 | The worker is one process with threads, not a pool of processes | The author; R111-003: 4.1 s on one thread, 1.1 s on four |
| 2026-12-10 | A PDF is `MediaKind.Document`, not a many-page image; it lands with R111-119 | The author: the reader's scroll, comics and converted documents are pages, not frames |
| 2026-12-10 | Deep zoom's tiles leave R111-120 for R111-123; R111-120 draws a page whole up to 4096 px | `tickets.md` §4a: the scroll is complete without them, and they replace only how a page is drawn |
| 2026-12-10 | The worker parses a document again after 50 different pages drawn, not 50 renders | R111-123: a deep zoom draws one page in dozens of tiles, and renewing on those would drop the decoded fonts and images every two screens |
| 2026-12-10 | Deep zoom's tiles stay 512 px with no overlap; a scan's tiles may differ from its whole render by single pixels | R111-123's Measured: the differences are spread over the tiles, not lined up on their edges, and do not show. The author chose R111-124's tiles drawn one to one at rest over an overlap |
| 2026-12-11 | 1.1.1 ships the reader alone; `pdf-editor/` and `pdf-tools/`, folder search (R111-117) and printing (R111-118) move to 1.1.2, and every later release moves one version on. Tickets keep their `R111-` numbers. A PDF's Edit is hidden until the editor ships | The author: 1.1.1 had grown too large |
