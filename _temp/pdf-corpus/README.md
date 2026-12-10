# TEMPORARY — delete on the author's return

**Delete this whole `_temp/` folder** once R111-003 is measured at home: `git rm -r _temp`. It was
added on 2026-12-10 so that a cloud session (Claude Code on the web) can work on
[R111-003](../../docs/features/pending/release-1.1.1/tickets/R111-003-pdf-engine-recheck.md)
while the author's PC is off. These files are not part of Woka and never ship.

Every file here is public and third-party. None of the author's own documents are here, and none
may be added.

## `pdfjs/` — test PDFs from Mozilla pdf.js

From `mozilla/pdf.js` at commit `07b82fec091a48a97325c58e15893065f124c65d`, `test/pdfs/`. The repository
is Apache 2.0 (`pdfjs/LICENSE`).

- `perf/` — 62 files, about 30 MB. pdf.js's performance suite: JBIG2, JPEG 2000, CCITT, CMYK and
  progressive JPEG, 16-bit images, soft masks, transparency groups and blend modes, shadings,
  patterns, paths (a map, hairlines, polygons), fonts (Type 1, CFF, TrueType, Type 3, CID, CJK and
  Office fonts not embedded), optional content, forms, annotations. These close the gaps R111-001
  left open.
- `jbig2-conformance/` — 96 small JBIG2 decoder cases (`bitmap-*`).
- `edge-cases/` — 14 files: Arabic and right-to-left text, JPEG 2000 variants, knockout and blend
  groups, and damaged files (`helloworld-bad`, `scan-bad`, `pdfjsbad1586`, `bad-PageLabels`).

## `pdfium/` — PDFium binaries

`bblanchon/pdfium-binaries`, release `chromium/8206` (the same as R111-001 measured on Windows),
without V8 or XFA. BSD-3 licence and third-party notices inside each archive.
`pdfium-linux-x64.tgz` is for a cloud session on Linux; the two `mac-*` archives are for macOS.
The Windows build is at the same release URL: `pdfium-win-x64.tgz`.

## Not here

- ISO 32000-1 (Adobe's copy): its copyright does not allow redistribution. Download it from Adobe
  (`PDF32000_2008.pdf`) if the network allows.
- The author's documents (d01–d21 in R111-001): they stay on the author's PC.
- Signed PDFs: generate them in the probe with PDFBox instead. The pdf.js signature corpus
  ships only a generator that needs a mozilla-central checkout.
