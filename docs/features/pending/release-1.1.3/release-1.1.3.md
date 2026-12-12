# Woka 1.1.3 — the PDF editor and tools

## Scope

What 1.1.1 planned past reading a PDF. The author released the reader alone as 1.1.1 on 2026-12-11,
because the release had grown too large, and moved the rest to 1.1.2. On 2026-12-12 the author split
1.1.2 in turn: the reader's additions and the zoom fix ship first as
[1.1.2](../../implemented/release-1.1.2/release-1.1.2.md), and the editor and the tools are this release. Every
later release moved one version on each time. The release covers:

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
- printing.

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
| 2026-12-11 | The editor, the tools, folder search and printing move here from 1.1.1; tickets keep their `R111-` numbers; a PDF's Edit is hidden until R111-104 | The author: 1.1.1 had grown too large. 1.1.1's decisions of 2026-12-10 on these blocks stand |
| 2026-12-12 | 1.1.2 is split: the reader's additions, presentation zoom and the Ctrl + wheel fix stay 1.1.2; the editor and the tools become 1.1.3; every later release moves one version on | The author: ship the small reader release first and give the editor a release of its own. A Windows Installer version is three numbers, so a tagged `1.1.1-…` could not upgrade 1.1.1 |
