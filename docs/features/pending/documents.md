# Documents, read-only

**Scope.** Woka shows documents **read-only**: nothing is edited or saved back. Asked for by the author
on 2026-12-10. **No version yet.** Two families:

- **Office documents** — Word, Excel, PowerPoint and their OpenDocument kin — converted to PDF on the
  fly and shown in the PDF reader of 1.1.1.
- **Text documents** — `txt` and other plain-text files (the author, 2026-12-10), converted to PDF
  too, by Woka itself.

**Woka is a viewer, not a text editor** (the author, 2026-12-10). A text processor would be a second
product — editing, undo, encodings on save, syntax — for files Woka only has to show; laying them out
into PDF keeps one reader for everything.

**Why waiting.** It shows through the PDF reader ([`release-1.1.1/pdf-reader/`](../implemented/release-1.1.1/pdf-reader/pdf-reader.md):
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

### Text documents (the author, 2026-12-10)

- **Laid out by Woka**, through the PDF writer of 1.1.1 (PDFBox): a text file has no layout to
  reproduce, so it needs no external converter and does not wait for OFF-001.
- **Every text format listed below becomes PDF**, so find, copy, the page strip and 1–4 across work
  on all of them.
- **Markdown and CSV have a switch: Rendered and Source.** Each mode is a PDF of its own, cached
  separately; switching to a mode not yet cached generates it on the fly, in seconds, behind a
  progress bar.
- **CSV rendered as a table**, the way Numbers on macOS or Excel shows a sheet: columns aligned,
  numbers to the right, the header row repeated on every page. A table wider than a paper page gets
  a page as wide as the table (PDF allows custom page sizes), so it is never cut.
- **Generated progressively, as Firefox shows a PDF**: page 1 first, the rest after it, with the
  progress shown. A jump from page 1 to page 500 moves the generation to page 500.

What the last point needs, to settle in its ticket: where page 500 starts depends on how the text
before it wraps, so either a pagination pass runs ahead of the drawing (measuring line breaks is far
cheaper than drawing them) or the page is placed by its position in the file first and corrected
when the pass catches up. The reader opens a finished PDF, so the document is probably written as a
run of small PDFs that the reader shows as one, each part generated on demand.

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
- **Text formats**: `txt`, `log`, `md`, `csv`, `json`, `xml`, `yaml`, `ini`, `srt`, source code (the
  author: all of them, as PDF). The exact extension list is fixed in OFF-003.
- **The encoding** detected (UTF-8, UTF-16 with its BOM, the system's legacy code page); long lines
  wrapped.
- **Fonts.** Cyrillic, CJK and emoji need an embedded font that covers them, probably bundled (Noto
  is OFL); a CJK font alone is over 10 MB. A size decision for the author.
- **Markdown's renderer**: a parser (commonmark-java is BSD, from memory, to check) and Woka's own
  layout of headings, lists, code, tables, images and links into PDF. The ready HTML-to-PDF libraries
  are LGPL as far as remembered, to check against the GraalVM native image before use.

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

`txt` and the other text formats become a supported kind, read-only, laid out into PDF by Woka and
shown in the PDF reader, generated progressively from the page in view. Markdown and CSV get the
Rendered / Source switch. The grid tile is page 1. Encoding detected; a very large file opens
without being read whole. Independent of OFF-001: it needs no external converter. Likely split in
its ticket: plain text first, then Markdown, then CSV.

## A possible idea, not a decision: editing some of them later

Raised by the author on 2026-12-10 as a thought to keep, **not decided and not planned**; the decision
above (a viewer, not a text editor) stands.

- **Not a round trip through PDF.** PDF holds placed glyphs and lines, not paragraphs, styles or
  cells, so a document edited as PDF cannot be turned back into `md`, `csv` or `docx` without loss.
- **The source is the truth, the PDF is only its view.** An edit changes the file's own model — the
  text, the cells — and the PDF is redrawn from it, as the Rendered / Source switch already does.
  Where Woka lays the PDF out itself, it can remember which part of the file each line came from, so
  a click on a word on the page puts the caret at that place in the source.
- **Order by difficulty:** `txt`, logs and code; CSV (cells edited, saved with the same separator and
  encoding); Markdown (source with a live view, or edited on the page through that map); simple Word
  last, and only for documents that hold nothing but text, headings and lists — anything more opens
  read-only with the reason, because saving it would lose formatting. Word's PDF comes from an
  external converter, so it has no such map, and `docx` would be read and written by Woka itself.
- The PDF editor of 1.1.1 edits PDFs (pages, markup, images), not text; what it could lend is its
  shell, its history, undo and save.

## Decisions

| Date | Decision | Reason |
|---|---|---|
| 2026-12-10 | Office documents are shown converted to PDF, read-only | The author: drawing them directly is hard, and the PDF reader exists |
| 2026-12-10 | Text documents are shown as PDF too, laid out by Woka; no text editor or processor | The author: Woka is a viewer; one reader for everything |
| 2026-12-10 | Markdown and CSV switch between Rendered and Source, each a cached PDF, regenerated with a progress bar | The author |
| 2026-12-10 | Text is generated progressively from page 1, and from wherever the user jumps | The author: as Firefox shows a PDF |
