# Woka 1.1.1 — backlog

**The single backlog for the three parts** of [Woka 1.1.1](../release-1.1.1.md): one section per part,
in build order. Each block says what it is for and what shape it takes, and **names no files**: those
are written when a block is promoted into its own ticket, against the tree as it is then
(`docs/conventions/tickets.md`). A promoted ticket leaves this file for its part's `tickets/`, and its
row appears in that part's status table. Nothing here records state.

R111-101 was the block "Open and read a PDF". It was re-cut on 2026-12-10 into the worker that draws
pages (R111-101, a ticket now), Woka's side of it (R111-122), the PDF in the grid and the viewer
(R111-119), the scroll of pages (R111-120) and the notice for several dropped files (R111-121).

---

## The reader: [`pdf-reader/`](../pdf-reader/pdf-reader.md)

### R111-122 — The PDF engine in Woka

Woka's side of R111-101's worker. One interface for reading a PDF — open (with a password), page
count and sizes, render a region of a page at a scale, close — so the viewer, the grid and the
editor never name hayro or the worker; failures come back as values (needs a password, unreadable,
the worker died). The client starts the worker on first use, keeps one request in flight, kills it
past a deadline, restarts it after a death and reopens the documents it held. A file that ends the
worker twice is unreadable for the session, so a folder holding one cannot crash-loop the grid.
Built by Koin; tested against the real worker on PDFBox-generated fixtures and against a fake one
that never answers.

### R111-119 — A PDF in the grid and the viewer

`.pdf` becomes a supported kind, read-only as `.ai` is: Edit shows the editor notice until R111-104.
The grid shows page 1 as the tile, cropped from the page's top (R111-002). A double-click, Explorer,
the MSI file association and a single dropped PDF open it in the viewer, one page at a time, with the
frame strip as the page strip; ←/→ switch files. Pages come from R111-101's worker; a PDF the worker
cannot draw is a placeholder tile, never a crash. Removes PDF from the excluded formats in the
author's `already_done.md` (not in git).

### R111-120 — Read a PDF as a scroll of pages

The viewer's stage becomes R111-002's reader: pages scroll vertically, 1–4 across from a pill button;
Fit, Fill and Actual apply to a row; the page strip marks the row in view and a chip says "Page n of
N". Only visible pages are drawn, at screen scale, from a cache bounded in bytes; deep zoom draws
tiles of the visible region. The reading position (page and offset) is remembered per file. The
worker's memory over a long document is measured here (R111-003: reopening the document every 50
pages kept it flat).

### R111-121 — Several dropped files show a notice

Dropping more than one file, with no folder among them, opens nothing and shows the notice drawn in
`#library/drop-many`: "Several files were dropped. Woka opens one file at a time." For every kind of
file, not only PDF (decision 2026-12-10).

### R111-102 — Passwords and owner restrictions

A password-protected PDF asks for its password, in the grid tile's place and in the viewer; a wrong
password says so. An owner-restricted PDF opens fully, with a notice that the owner restricted it and
Woka does not enforce it.

### R111-103 — Find, select, copy, links, outline

Search over the text layer with hits highlighted and next/previous; text selection by drag and
copy to the clipboard; internal links scroll to their target, external ones open in the browser; the
outline panel jumps to its entries. A page without a text layer says that search does not cover it.

### R111-110 — Viewer extras: copy a page, night reading, presentation

Added by the author 2026-12-10.
- **Copy a page.** Ctrl+C on a page copies it as an image, as the image viewer copies a picture.
- **Night reading** inverts the pages' lightness for a dark room. Images stay natural where the engine
  can tell them apart.
- **Presentation mode.** Full screen, one page at a time, controls hidden. The 1.1.3 slideshow
  reuses it.

### R111-117 — Search every PDF in a folder

Added by the author 2026-12-10. From the grid, search the text of every PDF in the open folder. The
results are listed per file, with the page and a snippet, and a result opens the file at the hit.
The search runs only on request, with no background index (minimal resource use). Progress, cancel,
and a cache bounded in size.

### R111-118 — Print a PDF

Moved from 1.1.6 by the author 2026-12-10. The user picks the printer, pages, copies, paper size,
orientation and scale (fit or actual size), and previews the placement. Printing goes through the
system's print path, picked after R111-003. It is checked on "Microsoft Print to PDF", and the limits
of a virtual printer are recorded (`next_steps.md` 1.1.6). 1.1.6 prints images and contact sheets
through the same path.

---

## The editor: [`pdf-editor/`](../pdf-editor/pdf-editor.md)

### R111-104 — The PDF editor: pages and save

The editor opens a PDF with a page list: rotate, delete, reorder, insert pages from images or another
PDF, multi-select. A signed PDF warns before the editor opens. Save appends an incremental update
with Woka's recipe; Revert restores the original bytes; history as for images. Save as and Export
(flat). An encrypted PDF asks on each save: keep, change or remove the password; owner restrictions
can be set or cleared. A failed or cancelled save leaves the original intact.

**Check before starting** (the author, 2026-12-10). The editor is PDFBox; MuPDF is out (AGPL, Woka
stays MIT). Before this ticket, 105 or 112 is specified, confirm that PDFBox 3 does each operation
they name: page import, rotation and reorder, the crop box and the page matrix, annotations, images
replaced inside a page, encryption on save, the incremental update with the recipe. The basic editor
must work; what PDFBox lacks is listed with how each gap is closed. Redaction (112) is the known
gap: PDFBox has no call that applies a redaction, so removing what lies under a box means rewriting
content streams ourselves.

### R111-105 — Editor tools on a page

Crop sets the crop box; straighten and transform change the page's matrix; resize changes the page
size; Markup writes PDF annotations; Adjust and filters change the images inside a page, and rasterize
a whole page only on explicit choice. Saved, shown in the viewer and the grid, reverted like 104.

### R111-106 — Assemble a PDF

"Create PDF…" on picked images or a folder (natural order `1, 2, 10`), "Merge…" on picked PDFs, and
"New PDF from pages" on picked pages all open the editor's page list with those pages; the sources are
kept. JPEG passthrough, Flate for lossless sources, JPEG 90 for formats PDF cannot hold. Page size and
placement options per R111-002. Subfolders: decide here.

### R111-112 — Redaction

Added by the author 2026-12-10. The user marks areas or search hits. Applying the redaction removes
the text, image pixels and vector content under them, and draws a box in their place.

An incremental update keeps the original bytes, so a redaction is written only as a full file
without history. The dialog says so and explains the two save modes (the author, 2026-12-10).
R111-003 researches how to remove content from content streams.

### R111-113 — Stamps: watermark and signature image

Added by the author 2026-12-10.
- **Watermark** on chosen pages, for copies of ID documents: text such as "Copy for X only,
  2026-12-10", or an image. Angle, opacity, size and tiling are adjustable.
- **Signature image.** The user's scanned handwritten signature, placed on a page like markup and kept
  in Woka's settings for reuse. It is not a cryptographic signature.

### R111-115 — Revisions and signatures

Added by the author 2026-12-10.
- **Revisions.** Every earlier save inside the PDF, Woka's or another application's, is a complete
  file, cut at its end marker. The viewer lists the revisions and opens any one read-only. For a
  document changed after signing, it shows the signed version.
- **Signatures.** Who signed and when, whether the signature is intact and covers the document, and
  what changed after it. Qualified (Polish) signatures need their certificate chains; R111-003
  researches this.

---

## The tools: [`pdf-tools/`](../pdf-tools/pdf-tools.md)

### R111-107 — Pages to images

Export picked pages or the whole document: format (PNG by default, every still format Woka encodes),
DPI (150 by default; 72, 300 and custom), destination folder, numbered names (`<name>_p001`). A pixel
cap so a poster page at high DPI cannot exhaust memory. Progress and cancel.

### R111-108 — Optimize a PDF

"Optimize…" on any PDF, writing a new full file: downsample images above a target ppi, recompress
JPEG, turn lossless photos into JPEG, encode bilevel scans as CCITT G4, convert colour scans that are
grey to greyscale, drop application private data (`PieceInfo`), thumbnails and unused objects,
deduplicate identical streams, use object streams and maximum Flate. Presets plus settings, with the
size before and after shown before saving. Benchmark: the author's 13 MB scan against its 4 MB
iLovePDF copy, at equal visible quality.

### R111-109 — Take things out of a PDF

Added by the author 2026-12-10.
- **Split.** By every page, by ranges, or by the outline's top entries. Each part is a new PDF, with
  pages imported, never rasterized.
- **Images.** Save the images a page or the document holds as they are stored, with no re-encoding:
  a JPEG byte for byte, the rest losslessly.
- **Attachments.** List the files embedded in a PDF (document attachments and file annotations), and
  save one or all of them.

### R111-111 — Document info and metadata

Added by the author 2026-12-10. Ctrl+I on a PDF shows:
- version, producer, page count and sizes;
- fonts, embedded or not;
- encryption and owner restrictions, signatures, attachments;
- **what the size consists of**: images, fonts, other content, unused and duplicate data. This points
  to R111-108.

The metadata (title, author, subject, keywords, dates, custom keys, XMP) can be edited, removed or
written fresh. "Remove all" clears both the Info dictionary and XMP. Saved like any other edit (104).

### R111-114 — Clean a scan; photo of a sheet to PDF

Added by the author 2026-12-10.
- **"Clean scan"** works on pages that are images: white background, contrast, optional black and
  white (R111-108 then encodes it as CCITT G4 or JBIG2), deskew and margin crop. Deskew and crop are
  automatic only where measured reliable; the manual mode is always there.
- **Photo of a sheet.** The user places four corners. The page is straightened by perspective, cleaned
  the same way and put into a PDF (106).

### R111-116 — Compare two versions of a PDF

Added by the author 2026-12-10. Two PDFs side by side, scrolled together. The changed words are
highlighted in both (a text diff over the text layers), with next and previous change. Pages without
a text layer are compared as images. The 1.1.3 side-by-side comparison reuses it.
