# Woka 1.1.1 — the PDF reader

A part of [Woka 1.1.1 — PDF](../release-1.1.1.md): opening a PDF and reading it — the worker that
draws pages, the grid and the viewer, protected files, text, links and the outline, and the viewer
extras. Searching a folder and printing moved to 1.1.2's tools, now 1.1.3's (the author, 2026-12-11, 2026-12-12). The
screens are R111-002's approved scenes (`woka.html#library/documents`, `#viewer/report` and the
scenes beside them), reproduced one to one (the author, 2026-12-10).

**No architecture of its own**; the umbrella holds it ("Reading in a worker process", "The viewer").

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-101](tickets/R111-101-pdf-worker.md) | hayro draws pages in a process of its own, `woka_pdf` | **Done**, checked on Windows 2026-12-11: `build.ps1` with MSVC, `dumpbin /dependents` (system DLLs only), `cargo test`, `licenses.py`, and every PDF of the author's own folder drawn; the MSVC `woka_pdf.exe` replaces the cross build. PDFium does not join (the author, 2026-12-11) |
| [R111-122](tickets/R111-122-pdf-engine-client.md) | Woka talks to the worker: open, pages, render, restarts | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-119](tickets/R111-119-pdf-in-grid-and-viewer.md) | A PDF in the grid and the viewer, page by page | **Done**, checked by the author on Windows 2026-12-11; the MSI's `.pdf` association counted done without a run (the author). A hang in `PdfDocumentCache` (a coroutine `Mutex` on two shared threads) found and fixed |
| [R111-120](tickets/R111-120-pdf-scroll-of-pages.md) | The pages as a scroll, 1–4 across; the position remembered | **Done**, checked by the author on Windows 2026-12-11; the Pages across popover sized to the mockup |
| [R111-123](tickets/R111-123-deep-zoom-tiles.md) | Deep zoom draws tiles of the region in view | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-124](tickets/R111-124-tiles-one-to-one.md) | Deep zoom's tiles drawn one to one once the zoom rests | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-125](tickets/R111-125-pages-one-to-one.md) | Whole pages drawn one to one once the zoom rests | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-121](tickets/R111-121-several-dropped-files.md) | Several dropped files show a notice and open nothing | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-102](tickets/R111-102-pdf-password.md) | A protected PDF asks for its password in the viewer | **Done**, checked by the author on Windows 2026-12-11; a protected file's preview no longer logs a stack trace; the error reads "Incorrect password. Try again." |
| [R111-127](tickets/R111-127-locked-pdf-tile.md) | A protected PDF's tile and chip show a lock | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-128](tickets/R111-128-owner-restrictions.md) | Say when the owner restricted a PDF | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-103](tickets/R111-103-pdf-find.md) | Find text in a PDF | **Done**, checked by the author on Windows 2026-12-11; Ctrl+F reached the library search first, fixed |
| [R111-129](tickets/R111-129-pdf-select-copy.md) | Select and copy a PDF's text | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-130](tickets/R111-130-pdf-links.md) | Follow a PDF's links | **Done**, checked by the author on Windows 2026-12-11 |
| [R111-131](tickets/R111-131-pdf-contents.md) | Contents: a PDF's outline | **Done**, checked by the author on Windows 2026-12-11; Contents offered only for a PDF with an outline (the author). the heading stays above the scrolling rows, and the owner's notice centres right of the panel |
| [R111-110](tickets/R111-110-copy-a-page.md) | Copy a page as a picture: Ctrl+C with nothing selected, or a page's menu | **Done** 2026-12-11, checked by the author on Windows |
| [R111-132](tickets/R111-132-night-reading.md) | Night reading: pages darkened, every picture in them as it is | **Done** 2026-12-11, checked by the author on Windows |
| [R111-133](tickets/R111-133-presentation.md) | Presentation: one page on the whole screen, with controls on a mouse move | **Done** 2026-12-11, checked by the author on Windows |
| [R111-117](../../../pending/release-1.1.3/tickets/backlog.md#r111-117--search-every-pdf-in-a-folder) | Search the text of every PDF in a folder, on request | Moved to 1.1.2's, now 1.1.3's, [`pdf-tools/`](../../../pending/release-1.1.3/pdf-tools/pdf-tools.md) (the author, 2026-12-11, 2026-12-12) |
| [R111-118](../../../pending/release-1.1.3/tickets/backlog.md#r111-118--print-a-pdf) | Print a PDF through the system's print path | Moved to 1.1.2's, now 1.1.3's, [`pdf-tools/`](../../../pending/release-1.1.3/pdf-tools/pdf-tools.md) (the author, 2026-12-11, 2026-12-12) |
| [R111-126](../tickets/backlog.md#r111-126--decide-how-several-files-open) | Decide how several files open: a set, a folder with no path | Moved to `next_steps.md` → Backlog (the author, 2026-12-11): Woka opens one file at a time for now |

Order: 101 → 122 → 119 → 120 → 123 → 124 → 125 → 121, then 102 → 127 → 128 → 103 → 129 → 130 → 131, all done; then 110 → 132 → 133, all done; 117 and 118 moved to 1.1.2, now 1.1.3.
