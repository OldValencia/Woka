# Woka 1.1.1 — the PDF reader

A part of [Woka 1.1.1 — PDF](../release-1.1.1.md): opening a PDF and reading it — the worker that
draws pages, the grid and the viewer, protected files, text, links and the outline, the viewer
extras, searching a folder, and printing. The screens are R111-002's approved scenes
(`woka.html#library/documents`, `#viewer/report` and the scenes beside them), reproduced one to one
(the author, 2026-12-10).

**No architecture of its own**; the umbrella holds it ("Reading in a worker process", "The viewer").

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-101](tickets/R111-101-pdf-worker.md) | hayro draws pages in a process of its own, `woka_pdf` | **Landed 2026-12-10 on Linux, open for the PDFium decision.** `cargo test` green; the release build drove the pdf.js corpus (172 files, `jpx_numcomps.pdf` included) and R111-003's encrypted set without a failure. Shows nothing in the app yet. Committed `woka_pdf.exe` is a cross build; the author runs `build.ps1`, `dumpbin /dependents` and `cargo test` on Windows. Whether PDFium joins the worker is decided after R111-003's Windows checks (the author, 2026-12-10) |
| [R111-122](tickets/R111-122-pdf-engine-client.md) | Woka talks to the worker: open, pages, render, restarts | **Built 2026-12-10, nothing visible yet.** `PdfEngine` behind Koin; 19 tests green on Linux against the real worker and a fake that dies or hangs on cue. R111-119 is its first user |
| [R111-119](../tickets/backlog.md#r111-119--a-pdf-in-the-grid-and-the-viewer) | A PDF in the grid and the viewer, page by page | Backlog |
| [R111-120](../tickets/backlog.md#r111-120--read-a-pdf-as-a-scroll-of-pages) | The pages as a scroll, 1–4 across; the position remembered | Backlog |
| [R111-121](../tickets/backlog.md#r111-121--several-dropped-files-show-a-notice) | Several dropped files show a notice and open nothing | Backlog |
| [R111-102](../tickets/backlog.md#r111-102--passwords-and-owner-restrictions) | Open a protected PDF; say when the owner restricted it | Backlog |
| [R111-103](../tickets/backlog.md#r111-103--find-select-copy-links-outline) | Find, select and copy text; follow links and the outline | Backlog |
| [R111-110](../tickets/backlog.md#r111-110--viewer-extras-copy-a-page-night-reading-presentation) | Copy a page, night reading, presentation mode | Backlog |
| [R111-117](../tickets/backlog.md#r111-117--search-every-pdf-in-a-folder) | Search the text of every PDF in a folder, on request | Backlog |
| [R111-118](../tickets/backlog.md#r111-118--print-a-pdf) | Print a PDF through the system's print path | Backlog |

Order: 101 → 122 → 119 → 120 → 121, then 102 → 103; 110, 117 and 118 after 103.
