# Woka 1.1.1 — PDF

## Scope

PDF becomes a format Woka opens, reads, edits and writes. Planned for 1.1.1 by the author on
2026-11-23; the editor's tool set and the optimizer were added on 2026-12-10, and everything stays in
this release (the author, 2026-12-10). The release covers:

- opening a PDF from the grid, Explorer, a drop or a file association, and reading it in the viewer;
- finding, selecting and copying text, following links and the outline, opening protected files;
- an editor with the image editor's tools that make sense on a page, plus page operations;
- assembling a PDF from images, from other PDFs, or from picked pages;
- exporting pages as images;
- optimizing a PDF's size;
- splitting a PDF, extracting its images and attachments;
- copying a page, night reading, a presentation mode;
- document info with a size breakdown, and editing metadata;
- redaction, watermarks and a signature image;
- cleaning scans, and turning photos of sheets into a PDF;
- revisions and signature verification;
- comparing two versions;
- searching every PDF in a folder;
- printing (moved from 1.1.6).

The author added the items from splitting onwards on 2026-12-10, all for 1.1.1. R111-003 researches
them before any becomes a ticket ("research, then decide").

**Not in it:**
- OCR or any AI API: a scan without a text layer offers no search or copy;
- filling forms;
- editing a page's own text;
- cryptographic signing;
- PDF/A conformance;
- opening several files at once (a known gap, `next_steps.md` → Backlog).

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-001](tickets/R111-001-pdf-engine-spike.md) | Pick the engine that renders and reads PDF, by measurement on real files | Done 2026-12-10: PDFium reads, PDFBox writes |
| [R111-002](tickets/R111-002-pdf-prototype-scenes.md) | Every PDF surface drawn in `woka.html` and approved | In progress: the reader (library, viewer, Contents, Find, selection, password, restriction notice) drawn and approved 2026-12-10; the editor and the dialogs not drawn |
| [R111-003](tickets/R111-003-pdf-engine-recheck.md) | The engine choice re-checked against every viable candidate and a wider corpus, on Windows and macOS | In progress: d05 error code and the Windows printing path measured 2026-12-10; the probe ported off Windows; PDFium, PDFBox, hayro, MuPDF and Poppler measured on the pdf.js corpus on Linux. PDFium crashes on one JPEG 2000 file and misdraws another; hayro matches its speed, and its passwords, text, tiles, threads and a C shim called from Java were probed. Windows checks listed for the author |
| [R111-004](tickets/R111-004-arrows-change-volume-on-stills.md) | ↑/↓ on an image no longer show the volume slider (bug) | Done 2026-12-10, checked by the author |
| [R111-005](tickets/R111-005-viewer-navigation-test-needs-koin.md) | `ViewerNavigationUiTest` passes again; `:shared:build` green (bug) | Fixed 2026-12-10 on Linux; Windows build to confirm |
| [R111-101](tickets/backlog.md#r111-101--open-and-read-a-pdf) | Open a PDF and scroll its pages in the viewer | Backlog |
| [R111-102](tickets/backlog.md#r111-102--passwords-and-owner-restrictions) | Open a protected PDF; say when the owner restricted it | Backlog |
| [R111-103](tickets/backlog.md#r111-103--find-select-copy-links-outline) | Find, select and copy text; follow links and the outline | Backlog |
| [R111-104](tickets/backlog.md#r111-104--the-pdf-editor-pages-and-save) | Edit pages and save, revertibly, with the security on save | Backlog |
| [R111-105](tickets/backlog.md#r111-105--editor-tools-on-a-page) | Crop, straighten, resize, markup, Adjust and filters on a page | Backlog |
| [R111-106](tickets/backlog.md#r111-106--assemble-a-pdf) | Build a PDF from images, from several PDFs, or from picked pages | Backlog |
| [R111-107](tickets/backlog.md#r111-107--pages-to-images) | Export pages as images | Backlog |
| [R111-108](tickets/backlog.md#r111-108--optimize-a-pdf) | Make a PDF smaller with little visible loss | Backlog |
| [R111-109](tickets/backlog.md#r111-109--take-things-out-of-a-pdf) | Split a PDF; save its images as stored and its attachments | Backlog |
| [R111-110](tickets/backlog.md#r111-110--viewer-extras-copy-a-page-night-reading-presentation) | Copy a page, night reading, presentation mode | Backlog |
| [R111-111](tickets/backlog.md#r111-111--document-info-and-metadata) | Ctrl+I with what the size consists of; edit, remove or write metadata | Backlog |
| [R111-112](tickets/backlog.md#r111-112--redaction) | Remove what is under a redaction box, for real | Backlog |
| [R111-113](tickets/backlog.md#r111-113--stamps-watermark-and-signature-image) | Watermark copies; place a signature image | Backlog |
| [R111-114](tickets/backlog.md#r111-114--clean-a-scan-photo-of-a-sheet-to-pdf) | Clean a scan; straighten a photo of a sheet into a PDF | Backlog |
| [R111-115](tickets/backlog.md#r111-115--revisions-and-signatures) | Open earlier revisions; verify signatures | Backlog |
| [R111-116](tickets/backlog.md#r111-116--compare-two-versions-of-a-pdf) | Two versions side by side, changed words highlighted | Backlog |
| [R111-117](tickets/backlog.md#r111-117--search-every-pdf-in-a-folder) | Search the text of every PDF in a folder, on request | Backlog |
| [R111-118](tickets/backlog.md#r111-118--print-a-pdf) | Print a PDF through the system's print path | Backlog |

Order: R111-001, R111-002 and R111-003, then 101 → 102 → 103 → 104 → 105 → 106 → 107 → 108. 106 and
107 need only 104's save path and 101's rendering; 108 is independent of 105–107. R111-004 fits
anywhere before 101. R111-005 comes first: the build is red until it lands.

Dependencies of 109–118:
- 110 and 117 need 101 and 103;
- 109, 111, 113 and 115 need 104;
- 112 needs 103 and 104;
- 114 needs 105 and 106;
- 116 needs 103;
- 118 needs 101 and the printing path from R111-003.

**Size.** 4 tickets and 18 blocks, more than the fifteen per feature `tickets.md` sets. When the
blocks are promoted, split the release into features under this folder, each with its own doc and
tickets: for instance the reader, the editor, the tools.

## Architecture

### Two engines, one seam

Reading and writing are separate jobs. **Writing is PDFBox** — already bundled for `.ai`, Apache 2.0,
and the only candidate with a Java API for page import, rotation, annotations, encryption and
incremental save. **Reading** (rendering, text with glyph boxes, links, outline) is **PDFium**
(R111-001, 2026-12-10), re-checked against every viable candidate by R111-003 before R111-101. The
reader sits behind one interface, so the viewer, the grid and the editor never name the library.
MuPDF is excluded: AGPL, and Woka is MIT.

### The viewer

A PDF is a multi-page still in the image viewer — the frame-set idea that already shows a HEIC burst
or a GIF's frames (`ImageFrameSet`) — reusing its frame strip as the page strip. The main area is a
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
encryption, font mapping, annotations, the PDFium binding — is exercised under the agent,
and each ticket is checked on the native MSI.

### Test files

The author's own PDFs stay where they are: never copied into the repo, named in reports by a neutral
label ("scan, 15 pages"). Fixtures for tests are generated by PDFBox inside the tests.

### What later releases expect from this one

From the author's local plan (`next_steps.md`, not in git), so a session without it knows what the
seams have to carry:

- **Drag and drop** (a requirement for every new format): a single PDF dropped from Explorer opens.
  Several files open nothing and show a notice; that is a known gap with no version, and opening
  them in turn, merging or assembling is decided later.
- **1.1.2: PDF as a comic.** A comic mode over the 1.1.1 viewer: single pages or spreads, left to
  right or right to left, navigation, the position kept. Pages come straight from the PDF, never
  converted to images on disk or to CBZ, and the document is untouched. The viewer's layout must
  leave room for a second reading mode.
- **1.1.2: a PDF inside a ZIP/RAR.** Opened from the archive without extracting it to disk. The reading
  interface therefore takes a random-access source, not only a `File`. PDFium's block-reading load
  (`FPDF_LoadCustomDocument`, R111-001) fits that.
- **1.1.3: two files side by side**, for images, PDF, CBZ/CBR and video, mixed types included. It
  reuses R111-116's comparison.
- **1.1.3: slideshow.** It reuses R111-110's presentation mode.
- **1.1.3: contact sheet**, saved as an image or a PDF. It reuses R111-106's writer.
- **1.1.4: "Continue"** lists unfinished films, comics and PDFs with their last position. R111-101
  keeps the page and the position within it.
- **1.1.6: printing images and contact sheets**, through R111-118's path. Checked without a physical
  printer, through "Microsoft Print to PDF". Check the resulting document's pages and their order,
  paper size, orientation, scale, margins and absence of clipping, the cancelled dialog and print
  errors. Record what a virtual printer cannot confirm: hardware margins, duplex, trays, colour,
  drivers.
- **No version yet: bookmarks, pins, tags and categories.** Named bookmarks on a PDF page, consistent
  with folder pins and the "Continue" position.

## Open

- How the file kind is modelled: PDF as an image kind, or a new document kind. Settle in R111-101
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
