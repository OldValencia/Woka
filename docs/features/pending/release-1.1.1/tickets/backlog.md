# Woka 1.1.1 — backlog

**The single backlog for the three parts** of [Woka 1.1.1](../release-1.1.1.md): one section per part,
in build order. Each block says what it is for and what shape it takes, and **names no files**: those
are written when a block is promoted into its own ticket, against the tree as it is then
(`docs/conventions/tickets.md`). A promoted ticket leaves this file for its part's `tickets/`, and its
row appears in that part's status table. Nothing here records state.

R111-101 was the block "Open and read a PDF". It was re-cut on 2026-12-10 into the worker that draws
pages (R111-101, a ticket now), Woka's side of it (R111-122, a ticket now), the PDF in the grid and the viewer
(R111-119, a ticket now), the scroll of pages (R111-120, a ticket now) and the notice for several
dropped files (R111-121, a ticket now). R111-123, deep zoom, was cut from R111-120 the same day, and is a ticket now.

---

## The reader: [`pdf-reader/`](../pdf-reader/pdf-reader.md)

### R111-127 — A protected PDF's tile shows a lock

Cut from "Passwords and owner restrictions" on 2026-12-11, when R111-102 became the password in the
viewer. A PDF that needs a password shows a lock in its tile's place, where a damaged one shows the
torn page, drawn as the torn page is. Its grid chip reads lock + `PDF`, and so does its carousel
chip (`#library/documents`, `Tax return 2025.pdf`). The tile keeps the lock after the file is opened
in the viewer: page 1 of a protected file is not drawn in the grid.

### R111-128 — Say when the owner restricted a PDF

Cut from "Passwords and owner restrictions" on 2026-12-11. A PDF whose owner restricted printing,
copying text or changes opens fully, with the notice drawn in `#viewer/lease`: "The owner of this
PDF restricted printing, copying text and changes. Woka shows it fully and does not enforce these
restrictions." It has an OK button (decision 2026-12-10, `release-1.1.1.md`). The list names only
what this file restricts. The permission bits are not public in hayro (R111-003), so the worker
reads `/Encrypt` itself and its answer to an open carries them. The ISO spec restricts copying and
changes, so it shows the notice.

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

### R111-126 — Decide how several files open

Added by the author 2026-12-11. A decision to make before any code. R111-121 opens nothing when
several files are dropped and says so; this block decides what opens instead. Two pictures, or a
picture and a film, open together, as a folder does but with no folder's path behind it.

The options weighed on 2026-12-11:
- **The folder, with the files selected.** Only when they share a folder. Nothing new, but the
  viewer walks the whole folder, not the files dropped.
- **The viewer over the list, with no grid.** The strip holds only the files dropped. Closing the
  viewer returns to the first file's folder, and the list is gone.
- **A set: a folder with no path.** A grid of only these files, the path bar reading "2 files", the
  viewer walking the set and returning to its grid. Recommended. The cost is everything the grid
  ties to a folder's path: the remembered sort and scroll, the sweep of temporary files, the offer
  to link, paste and move into the folder, and watching for new files. Each needs an answer with no
  path, and that audit sizes the ticket.

To decide with it:
- the set's order: as dropped, or by name;
- a limit on how many files a set holds;
- whether a set lives until it is closed or has a place in the sidebar;
- whether `Woka.exe a.jpg b.jpg`, which Explorer's "Open with" sends for several files, opens the
  same way (`docs/launch.md` names one path today);
- comparing two pictures side by side is 1.1.3's mode, which R111-116 reuses, and is not this.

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
