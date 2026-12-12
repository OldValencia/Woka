# Woka 1.1.1 — foundation

A part of [Woka 1.1.1 — PDF](../release-1.1.1.md): the research, the prototype scenes and the two
fixes that come before any PDF code. The engine choice and the drawn screens every other part builds
on are settled here.

**No architecture of its own.** What these tickets decided is written into the umbrella's
architecture and decision log; this file holds the status table.

## Status

| Ticket | Outcome | State |
|---|---|---|
| [R111-001](tickets/R111-001-pdf-engine-spike.md) | Pick the engine that renders and reads PDF, by measurement on real files | Done 2026-12-10: PDFium reads, PDFBox writes |
| [R111-002](tickets/R111-002-pdf-prototype-scenes.md) | Every PDF surface drawn in `woka.html` and approved | Done for 1.1.1: the reader (library, viewer, Contents, Find, selection, password, restriction notice) drawn and approved 2026-12-10; the editor and the dialogs, not drawn, carried by 1.1.2, now 1.1.3 (the author, 2026-12-11, 2026-12-12) |
| [R111-003](tickets/R111-003-pdf-engine-recheck.md) | The engine choice re-checked against every viable candidate and a wider corpus, on Windows and macOS | Done for 1.1.1: d05 error code and the Windows printing path measured 2026-12-10; the probe ported off Windows; PDFium, PDFBox, hayro, MuPDF and Poppler measured on the pdf.js corpus on Linux. PDFium crashes on one JPEG 2000 file and misdraws another; hayro matches its speed, and its passwords, text, tiles, threads and a C shim called from Java were probed. The author chose hayro in a worker process for the reader (2026-12-10), and dropped PDFium (2026-12-11); `_temp/` deleted, the OS engines, application timings and printing are carried by 1.1.2, now 1.1.3 (the author, 2026-12-11, 2026-12-12). Windows checks listed for the author |
| [R111-004](tickets/R111-004-arrows-change-volume-on-stills.md) | ↑/↓ on an image no longer show the volume slider (bug) | Done 2026-12-10, checked by the author |
| [R111-005](tickets/R111-005-viewer-navigation-test-needs-koin.md) | `ViewerNavigationUiTest` passes again; `:shared:build` green (bug) | Fixed 2026-12-10 on Linux; `:shared:build` green on Windows 2026-12-11 |
