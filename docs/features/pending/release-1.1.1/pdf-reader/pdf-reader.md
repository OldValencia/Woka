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
| [R111-122](tickets/R111-122-pdf-engine-client.md) | Woka talks to the worker: open, pages, render, restarts | **Built 2026-12-10**, shown since R111-119: rebuilt in `core/pdf/` with a multithreaded worker, priorities and the review's fixes, before R111-119 (the author) |
| [R111-119](tickets/R111-119-pdf-in-grid-and-viewer.md) | A PDF in the grid and the viewer, page by page | **done** 2026-12-10 on Linux: a PDF is a kind, page 1 is its tile, its pages are the strip; tiles carry a chip (`PDF`, `GIF`, a video's length, a burst's count) and a junk file shows a torn page. The author, on Windows: the MSI offers `.pdf`, Explorer and a drop open the viewer, `.ai` unchanged |
| [R111-120](tickets/R111-120-pdf-scroll-of-pages.md) | The pages as a scroll, 1–4 across; the position remembered | **done** 2026-12-10 on Linux: the scroll, Fit/Fill/Actual on a row, Pages across in the pill, the strip and "Page n of N" following the row in view, the position kept per file; the worker renews a document every 50 renders and stays flat over 756 pages. The author, on Windows: the same with the rebuilt `woka_pdf.exe` |
| [R111-123](tickets/R111-123-deep-zoom-tiles.md) | Deep zoom draws tiles of the region in view | **done** 2026-12-10 on Linux: past a page's 4096 px, 512 px tiles of the part in view at the shown scale, over the whole page; no seam on text or scans (the scans' differences are spread, not on the edges); the worker renews after 50 different pages, not 50 renders. The author, on Windows: the same with the rebuilt `woka_pdf.exe` |
| [R111-124](tickets/R111-124-tiles-one-to-one.md) | Deep zoom's tiles drawn one to one once the zoom rests | **done** 2026-12-10 on Linux: 150 ms after the zoom stops, the tiles in view are drawn at the shown scale and copied to the screen pixel for pixel; while it moves, the last scale's tiles stay until the new ones cover the view. The author, on Windows: a wheel zoom on the ISO spec and a scan |
| [R111-125](tickets/R111-125-pages-one-to-one.md) | Whole pages drawn one to one once the zoom rests | **done** 2026-12-10 on Linux: 150 ms after the scale stops, the pages in view are drawn whole at the shown scale, up to the 4096 px clamp, and copied to the screen pixel for pixel; tiles start only past the clamp. The author, on Windows: the ISO spec at Fit, two across and at 150 % |
| [R111-121](tickets/R111-121-several-dropped-files.md) | Several dropped files show a notice and open nothing | **done** 2026-12-10 on Linux: more than one file, with no folder among them, opens nothing and shows the toast "Several files were dropped. Woka opens one file at a time." for 4.5 s; folders and one file behave as before. The author, on Windows: a drag from Explorer of several PDFs, one PDF and a folder with files |
| [R111-102](tickets/R111-102-pdf-password.md) | A protected PDF asks for its password in the viewer | **done** 2026-12-11 on Linux: the form in the stage's place; a wrong password says so; the right one opens the pages and is kept in memory until Woka closes; nothing drawn from the file is written to disk. Its tile shows a lock since R111-127. The author, on Windows: their own protected PDF, the tax form, the cache folder, a restart |
| [R111-127](tickets/R111-127-locked-pdf-tile.md) | A protected PDF's tile and chip show a lock | **done** 2026-12-11 on Linux: the tile draws a lock in the page's place, before and after the password; the grid and carousel chips read lock + `PDF`; no page of the file is drawn in the grid and its caption counts none. The author, on Windows: their own protected PDF in a folder |
| [R111-128](tickets/R111-128-owner-restrictions.md) | Say when the owner restricted a PDF | **done** 2026-12-11 on Linux: the worker reads `/P` from the file's `/Encrypt` and answers it with `OPEN` (protocol 3); a notice over the pages names what the owner restricted and that Woka does not enforce it, until `OK`. `woka_pdf.exe` rebuilt with the cross build. The author, on Windows: the ISO spec, their own restricted PDF |
| [R111-103](tickets/R111-103-pdf-find.md) | Find text in a PDF | **done** 2026-12-11 on Linux: Ctrl+F or the pill's Find opens a bar over the pages; the worker answers each page's glyphs and boxes (`TEXT`, protocol 4); every match is marked, the bar counts them, and Enter and Shift+Enter step through them. Searching the ISO spec's 756 pages takes about a second. `woka_pdf.exe` rebuilt with the cross build. The author, on Windows: the ISO spec, an OCR'd scan, a scan without text |
| [R111-129](../tickets/backlog.md#r111-129--select-and-copy-a-pdfs-text) | Select and copy a PDF's text | Backlog |
| [R111-130](../tickets/backlog.md#r111-130--follow-a-pdfs-links) | Follow a PDF's links | Backlog |
| [R111-131](../tickets/backlog.md#r111-131--contents-a-pdfs-outline) | Contents: a PDF's outline | Backlog |
| [R111-110](../tickets/backlog.md#r111-110--viewer-extras-copy-a-page-night-reading-presentation) | Copy a page, night reading, presentation mode | Backlog |
| [R111-117](../tickets/backlog.md#r111-117--search-every-pdf-in-a-folder) | Search the text of every PDF in a folder, on request | Backlog |
| [R111-118](../tickets/backlog.md#r111-118--print-a-pdf) | Print a PDF through the system's print path | Backlog |
| [R111-126](../tickets/backlog.md#r111-126--decide-how-several-files-open) | Decide how several files open: a set, a folder with no path | Backlog: a decision for the author |

Order: 101 → 122 → 119 → 120 → 123 → 124 → 125 → 121, then 102 → 127 → 128 → 103 → 129 → 130 → 131; 110, 117 and 118 after 131; 126 when the author decides.
