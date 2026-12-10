# Documents, read-only

**Scope.** Woka shows documents **read-only**: nothing is edited or saved back. Asked for by the author
on 2026-12-10. **No version yet.** Two families:

- **Office documents** — Word, Excel, PowerPoint and their OpenDocument kin — converted to PDF on the
  fly and shown in the PDF reader of 1.1.1.
- **Text documents** — `txt` and other plain-text files (the author, 2026-12-10). How they are shown
  is open (below).

**Why waiting.** It shows through the PDF reader ([`release-1.1.1/pdf-reader/`](release-1.1.1/pdf-reader/pdf-reader.md):
R111-119, R111-120), which has to ship first, and the converter is not chosen: that is research,
below.

## Shape

- **A conversion, not a second renderer** (the author, 2026-12-10: drawing these formats directly is
  hard, and the PDF reader already exists). A Word or PowerPoint file holds flowing text, styles and
  fonts, not pages: drawing it means laying it out the way the writing application does, which is a
  word processor's whole engine. A converter carries that engine; once its output is a PDF,
  everything the reader does — the page strip, 1–4 across, find, select and copy, the outline —
  works on it unchanged, and nothing in Woka learns a second format.
- **In a process of its own**, as the PDF worker is (R111-101): a converter that crashes or hangs on
  a damaged document ends itself, not Woka, and is stopped past a deadline.
- **Cached on disk**, keyed by path, size and modification time like the thumbnails: a document is
  converted once, and again only when it changes. The cache is bounded and swept like the thumbnail
  cache.
- **Honest about it**: the viewer says the document is shown converted and that its layout can differ
  from the application that wrote it. Edit is not offered.
- The grid shows page 1 of the converted PDF as the tile, through the same path as a PDF's.

The shape above is the Office family's. A text file has no layout to reproduce, so it may not need a
converter at all; see the open points.

## Open

- **The converter.** Candidates to measure, from memory and **not checked yet**: LibreOffice run
  headless (MPL-2.0; bundled as a separate program, large on disk); Apache POI with a layout and PDF
  writer such as docx4j and FOP (Apache-2.0; weaker on complex layout); Microsoft Office through COM
  where it is installed (Windows only, best fidelity, absent on most machines). A converter under
  GPL or AGPL bundled with Woka conflicts with the decision that Woka stays MIT (1.1.1). Online
  services are out: Woka has no cloud.
- **Which formats**: `docx`, `xlsx`, `pptx` certainly; `doc`, `xls`, `ppt`, `odt`, `ods`, `odp`, `rtf`
  depending on the converter.
- **A spreadsheet's pages**: how sheets wider than a page are cut, or whether a sheet is one tall
  page.
- **The size cost** of shipping the converter, against how often a user opens such a file.
- **How a text document is shown.** Through the same PDF path (Woka lays the text out into pages and
  the reader shows them, with find, copy and the page strip for free), or directly as scrolling
  text (no converter, instant on a large log, no pages). Either way: the encoding detected (UTF-8,
  UTF-16 with its BOM, the system's legacy code page), long lines wrapped or not, a file of hundreds
  of megabytes read without loading it whole.
- **Which text formats**: `txt` and `log` certainly; candidates `md`, `csv`, `json`, `xml`, `yaml`,
  `ini`, `srt`, source code. And whether some are shown as more than text: Markdown rendered, a CSV as
  a table.

## Backlog

### OFF-001 — Pick the converter, by measurement

The candidates above over a corpus of real documents (the author's own, named by neutral labels, and
public test files): fidelity against the writing application, time to the first page, memory, the
size it adds to the MSI, and the licence. A probe; it shows nothing. Records the choice here.

### OFF-002 — Show an Office document

The chosen formats become a supported kind, read-only. Opening one converts it in the worker process,
caches the PDF and shows it in the PDF reader, with the "shown converted" notice; the grid tile is
page 1. A document that fails to convert is a placeholder with the reason, never a crash.

### OFF-003 — Show a text document

`txt` and the other chosen text formats become a supported kind, read-only, shown the way the open
point above settles. The grid tile shows the first lines (proposed, not decided). Encoding detected;
a very large file opens without being read whole.
