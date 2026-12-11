# Woka 1.1.2 — the PDF editor and tools

## Scope

What 1.1.1 planned past reading a PDF. The author released the reader alone as 1.1.1 on 2026-12-11,
because the release had grown too large, and moved the rest here. Every later release moved one
version on. The release covers:

- an editor with the image editor's tools that make sense on a page, plus page operations;
- assembling a PDF from images, from other PDFs, or from picked pages;
- exporting pages as images;
- optimizing a PDF's size;
- splitting a PDF, extracting its images and attachments;
- document info with a size breakdown, and editing metadata;
- redaction, watermarks and a signature image;
- cleaning scans, and turning photos of sheets into a PDF;
- revisions and signature verification;
- comparing two versions;
- searching every PDF in a folder;
- printing;
- three additions to 1.1.1's reader (the author, 2026-12-11): a way back after a jump — a notice
  styled as the find bar offers to return, and Alt+← returns to where a link or a Contents entry was
  followed from; Contents with folding levels and the keyboard in its panel; selecting text across
  pages. R111-130, R111-131 and R111-129 left them out. Scenes in `woka.html` first, then tickets;
- zoom in a presentation (the author, 2026-12-11): the viewer's zoom pill in R111-133's
  presentation, with its presets (Fit, Fill, Actual) and a manual zoom;
- bug fixes from 1.1.1: Ctrl + wheel zoom jerks a PDF's page; a photo's does not (the author, on the
  native MSI, 2026-12-11).

The tickets keep their `R111-` numbers. R111-003 researches each tool before it becomes a ticket
("research, then decide"). Both foundation tickets closed for 1.1.1 with work left that this
release carries: [R111-002](../../implemented/release-1.1.1/foundation/tickets/R111-002-pdf-prototype-scenes.md)'s
editor and dialog scenes, and
[R111-003](../../implemented/release-1.1.1/foundation/tickets/R111-003-pdf-engine-recheck.md)'s OS engines,
application timings, printing path and the editor's tools. Until R111-104 ships, a PDF has no Edit (`PDF_EDITING_ENABLED`).

**Not in it**, as in 1.1.1: OCR or any AI API, filling forms, editing a page's own text,
cryptographic signing, PDF/A conformance.

## Parts

One [backlog](tickets/backlog.md) serves both parts, a section each.

| Part | What it owns | State |
|---|---|---|
| [`pdf-editor/`](pdf-editor/pdf-editor.md) | The page list and save, tools on a page, assembling, redaction, stamps, revisions and signatures | Backlog |
| [`pdf-tools/`](pdf-tools/pdf-tools.md) | Pages to images, the optimizer, splitting and extracting, document info and metadata, clean scan, compare, folder search, printing | Backlog |
| [`pdf-reader/`](pdf-reader/pdf-reader.md) | The reader's additions: back after a jump, Contents folding and keys, selection across pages | R111-134 specified |

Order: the editor 104 → 105 → 106, then the tools 107 → 108. 106 and 107 need only 104's save path
and 1.1.1's rendering (R111-119); 108 is independent of 105–107.

Dependencies of the rest:
- 117 needs 1.1.1's rendering and find (R111-119, R111-103);
- 109, 111, 113 and 115 need 104;
- 112 needs 1.1.1's text (R111-103) and 104;
- 114 needs 105 and 106;
- 116 needs R111-103;
- 118 needs R111-119 and the printing path from R111-003.

## Architecture

[1.1.1's umbrella](../../implemented/release-1.1.1/release-1.1.1.md#architecture) holds it for both releases: writing
is PDFBox, an edit is kept as an incremental update, assembling is the editor, and images go into a
PDF as it says.

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-11 | Ctrl + wheel zoom jerking the page is fixed here | The author found it on 1.1.1's native MSI |
| 2026-12-11 | Zoom in a presentation: the viewer's zoom pill, presets and manual | The author |
| 2026-12-11 | A way back after a jump (a notice and Alt+←), Contents folding and keys, and selection across pages join this release | The author, after 1.1.1 shipped without them |
| 2026-12-11 | The editor, the tools, folder search and printing move here from 1.1.1; tickets keep their `R111-` numbers; a PDF's Edit is hidden until R111-104 | The author: 1.1.1 had grown too large. 1.1.1's decisions of 2026-12-10 on these blocks stand |
