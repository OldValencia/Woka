# R111-003 — Re-check the PDF engines for the best possible choice

| | |
|---|---|
| **State** | Specified |
| **Order** | After [R111-001](R111-001-pdf-engine-spike.md); before R111-101 promotes into a ticket |
| **Depends on** | R111-001 (the probe and its numbers) |
| **Feature** | [Woka 1.1.1](../release-1.1.1.md) |

**Goal.** Confirm or replace "PDFium reads, PDFBox writes" against every viable candidate, so the
engine Woka ships is the fastest, most faithful and lightest available, not just the better of two.

**Why now.** The author, 2026-12-10: *the best possible solution — the fastest, the best, the most
efficient. If one exists but lacks something, we take someone else's solution and rewrite it, as
long as it is efficient.* R111-001 compared two candidates on a corpus with known gaps. Every
reading ticket builds on the answer. A probe: nothing shows in the app.

## Candidates

License is a hard gate, since Woka is MIT. Code from MIT, BSD or Apache 2.0 projects can be taken,
ported or rewritten. GPL and AGPL code (MuPDF, Poppler, Xpdf, Ghostscript) can serve only as
a benchmark for comparison: nothing from it is copied or ported.

**Reading** (rendering, text with glyph boxes, links, outline):
- PDFium as measured (`bblanchon/pdfium-binaries`, AGG rasterizer), the baseline.
- PDFium built with its Skia backend (`pdf_use_skia`): quality of anti-aliasing and speed, against
  the cost of maintaining our own build.
- The OS engines: `Windows.Data.Pdf` (WinRT) and macOS PDFKit/Quartz. They add nothing to the
  bundle but differ per platform. Check what text and link APIs each one offers.
- hayro (Rust, MIT/Apache 2.0): maturity, coverage, speed.
- pdf.js (Apache 2.0): not embeddable without a JS engine; a reference for algorithms and a source of
  test files.
- MuPDF and Poppler: a speed and fidelity benchmark only (license, above).

**Writing** (incremental save, page import, annotations, encryption):
- PDFBox 3.0.8, the baseline.
- PDFium's own edit and save APIs (`fpdf_save.h` with `FPDF_INCREMENTAL`, `fpdf_ppo.h`,
  `fpdf_annot.h`, `fpdf_edit.h`): one engine for both jobs, if they cover R111-104…106.
- qpdf (Apache 2.0, C++): structure, object streams, linearization; a candidate for R111-108.

**Optimizing** (R111-108): jbig2enc (Apache 2.0), mozjpeg (BSD-style), qpdf. The benchmark is the
pair of corpus scans d14/d15: iLovePDF got 13 MB down to 4 MB, and Woka should match it or beat it.

**MuPDF is measured as a full candidate** (the author, 2026-12-10), not only as a benchmark. Its
license is AGPL 3.0 or a paid commercial license from Artifex. Woka's source is already public, so
AGPL is a possible answer: the shipped MSI would be distributed under AGPL terms, and the repo's own
code stays MIT. That is the author's choice, to be made only if MuPDF wins clearly. Poppler (GPL)
gets the same treatment.

**Open-source toolboxes**, for features and their algorithms rather than their engines: Stirling-PDF
(built on PDFBox), pdfcpu (Go), qpdf, PDFsam. Check each one's license before taking code.

## Against applications

The same corpus, on the same machine. Installing an application needs the author's agreement:
- Edge or Chrome (PDFium), Firefox (pdf.js), Adobe Acrobat Reader, SumatraPDF (MuPDF), and Okular
  for Windows (Poppler), if a current build exists;
- time from launching the application with a file to the first page on screen, cold and warm;
- scrolling ISO 32000-1 from start to end: dropped frames, and time until every page is sharp;
- the process's working set with one document open, and with ISO 32000-1 scrolled through;
- the optimizer against PDF24, iLovePDF and Acrobat's "Reduce File Size" on d15: size, and the look
  at 100 %.

Woka's own numbers come from the probe until a viewer exists. Re-run them on the native image once
R111-101 lands.

## Printing path

Printing is in 1.1.6 (`next_steps.md`), but the engine decides how a PDF reaches the printer, so this
ticket checks that a path exists:
- Windows: PDFium renders a page to a printer DC (`FPDF_RenderPage`), as Chrome prints, against Java's
  `PrinterJob` drawing a rendered bitmap;
- macOS: CUPS takes PDF directly;
- the spool size and time for a 20-page scan and for ISO 32000-1, printed to "Microsoft Print to PDF".

## The features added on 2026-12-10

The author's rule: research first, then decide. For R111-109…118, find out which engine or library
does each job, what it costs, and whether it is reliable enough to ship:
- **Redaction (112):** removing text, image pixels and paths under a rectangle from content streams.
  What PDFBox, PDFium and qpdf offer, and how others do it (Stirling-PDF, pdfcpu, MuPDF as a
  benchmark).
- **Signatures (115):** verifying CMS/PAdES signatures. What PDFBox needs for it, whether
  BouncyCastle is already on the classpath, and its cost in the native image. Where the certificate
  chains of Polish qualified signatures come from (the EU trusted lists), and whether this works
  offline.
- **Revisions (115):** finding every `%%EOF`, opening each prefix, and telling a real revision from a
  linearization's first section.
- **Version compare (116):** a word diff over two text layers. Its cost on a 750-page document.
- **Folder search (117):** text extraction speed per page. Whether a folder of 100 PDFs can be
  searched in seconds without an index.
- **Clean scan, photo → PDF (114):** which of Woka's image-editor operations already exist
  (perspective, levels). Measure how reliable automatic deskew and margin crop are on the author's
  scans. A heuristic that is not reliable is not built.
- **Extraction (109):** storing images as they are (`/DCTDecode` byte for byte, the rest), and
  reading embedded files.
- **Night reading (110):** whether the engine can render images and the rest of a page separately,
  so that only the rest is inverted.

## Corpus additions

**Downloaded 2026-12-10, temporarily in the repo:** `_temp/pdf-corpus/`. It holds pdf.js's 62-file
performance suite, 96 JBIG2 cases, 14 edge cases including damaged files, and PDFium for Linux and
macOS. Its `README.md` lists the sources and licences. **Delete `_temp/` once the author is back
home** and the measurements are done. What is still missing from the list below: CAD drawings from
real projects, the Ghent suite, and signed PDFs, which the probe generates.

Download into a folder outside the repo, like ISO 32000-1, and record where each file came from:
- JBIG2 and JPEG 2000 images (scans from archives and libraries);
- vector-heavy pages: CAD drawings, maps, charts with thousands of paths;
- transparency groups, soft masks, blend modes (the Ghent Workgroup output suite or similar);
- fonts: non-embedded, Type 3, CJK, right-to-left;
- damaged and truncated files, to see what each engine survives;
- the test corpora of PDFium (BSD) and pdf.js (Apache 2.0).

## Measurements beyond R111-001

- Time to the first page on a cold start: open plus page 1.
- Rendering a zoomed region of a page, which deep zoom needs, against rendering the whole page.
- Memory per open document, and after closing it.
- Robustness: what happens on a damaged file (an error, a partial page, a crash).
- The binding under the native image (downcalls, the upcall).
- **macOS.** The probe runs only on Windows: `workingSetMb` calls `kernel32`, `FPDF_FILEACCESS` has a
  32-bit length, and the library is a `.dll`. On macOS `unsigned long` is 64 bits, so the length is a
  long with no padding. The library there is `libpdfium.dylib` (`mac-arm64` from the same project),
  and memory comes from `task_info` or `ps`.

## The protected tax form (d05)

The author thinks it uses state Polish encryption. Its encryption dictionary shows
`/Filter /Standard`, `/R 6`, `/EncryptMetadata true`. That is the standard password handler with
AES-256, not certificate encryption. Find out:
- where its password comes from: the issuer's rule, to be confirmed with the author;
- that the password prompt (R111-102) opens it;
- why PDFium reported error 0 on it rather than `FPDF_ERR_PASSWORD` (4), and how Woka tells "needs a
  password" from "damaged".

## Results so far (2026-12-10, Windows)

### d05: error 0 explained

`PdfPasswordProbe`. On Windows `FPDF_GetLastError` returns the thread's Win32 last error, which
PDFium sets with `SetLastError`. A second downcall made later reads whatever the JVM left there.
The probe read the code twice: once captured with FFM's `captureCallState("GetLastError")` as the
load returned, and once from `FPDF_GetLastError` called separately afterwards:

| case | opened | captured | `FPDF_GetLastError` afterwards |
|---|---|---|---|
| fixture (AES-256), no password | no | 4 | 0 |
| fixture, wrong password | no | 4 | 4 |
| fixture, its password | yes | 0 | 0 |
| d05, no password | no | 4 | 0 |
| d05, wrong password | no | 4 | 4 |
| d05, its password (the author's run) | **yes** | 0 | 0 |

- PDFium reports `FPDF_ERR_PASSWORD` correctly. The separate getter is unreliable from the JVM: in
  the author's rerun it returned 4 for "d05, no password", where the first run had returned 0.
- **d05 opens in PDFium with its password** (the author, 2026-12-10). The R6/AES-256 handler works
  and the password is passed as plain digits. The R111-102 prompt is enough for this file.
- **Woka's binding must bind every load call with `captureCallState("GetLastError")`** and read the
  code from the captured state. That is how R111-102 tells "needs a password" (4) from "damaged" (3).
- macOS and Linux keep the code in a PDFium global rather than the OS. Recheck there.
- The password comes from the issuer's rule: the holder's PESEL, digits only (the author).
- **Rerunning it:** only the author can, so the password never passes through a session: set `WOKA_PDF_PASSWORD` in their own shell and rerun the probe (it is
  never printed). The row `d05, its password` then appears in `password-probe.tsv`. PowerShell 7,
  in the author's own terminal, not through a session's `!`:
  ```powershell
  $env:WOKA_PDF_PASSWORD = Read-Host -MaskInput "PESEL"
  $env:WOKA_PDFIUM_DLL = "<pdfium.dll from bblanchon/pdfium-binaries, win-x64>"
  $env:WOKA_PDF_LOCKED = "<d05>"; $env:WOKA_PDF_OUT = "$env:TEMP\pdf-out"
  ./gradlew.bat :shared:probeTest --tests "com.woka.probe.PdfPasswordProbe"
  ```

### Printing path on Windows

`PdfPrintProbe` + `PdfiumGdiPrint`, to "Microsoft Print to PDF", 20 pages each; p01 = d17 (scan,
OCR layer), p02 = ISO 32000-1. Each output was reopened with PDFBox to count its pages.

| doc | path | ms | output | pages |
|---|---|---|---|---|
| scan | `gdi`: PDFium → printer DC (`FPDF_RenderPage`, `FPDF_PRINTING`) | 2767 | 10.0 MB | 20 |
| scan | `bitmap`: `PrinterJob` drawing PDFium's page at 300 DPI | 5758 | 9.2 MB | 20 |
| scan | `pdfbox`: `PrinterJob` over `PDFPageable` | 5382 | 10.0 MB | 20 |
| ISO | `gdi` | 7655 | 4.0 MB | 20 |
| ISO | `bitmap` | 4982 | 10.5 MB | 20 |
| ISO | `pdfbox` | 8184 | 3.8 MB | 20 |

- All three paths print without a dialog: `DOCINFOW.lpszOutput` for GDI, a `Destination`
  attribute for `PrinterJob`.
- `gdi` is the fastest on scans. On text it keeps the vectors, so the spool stays small (4.0 MB).
  `bitmap` sends rasters, 2.6× the size on text.
- **Not checked yet:** how the outputs look. Pages, scale, margins and forms are unchecked; the
  numbers above cover speed, size and page count only. Compare the PNGs of each output's page 1
  with the source before picking a path.
- One run only, no warm-up: indicative, not a benchmark.
- macOS (CUPS takes PDF) is not tried.

## Done when

- Every candidate above is measured or ruled out with a reason, recorded here with a date.
- The corpus covers the additions, and the R111-001 table is re-run over it.
- The probe runs on Windows and macOS.
- The application table and the optimizer comparison are recorded, and the printing path is known on
  both platforms.
- The decision log in the feature doc either confirms PDFium + PDFBox or records the replacement,
  and the author agrees.
