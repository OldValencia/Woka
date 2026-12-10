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

**Settled 2026-12-10: neither is used.** Neither won (results below), and AGPL or GPL would need
GraalVM Community Edition instead of Oracle GraalVM, whose free terms, as read here (not legal
advice), do not mix with GPL in one binary; the author found Community Edition slower to build and
to run. The candidates are PDFium, PDFBox and hayro, hayro first.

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

## Results so far (2026-12-10, Linux cloud session)

A cloud container: 4 vCPU Xeon at 2.3 GHz, 16 GB, Ubuntu 24.04, JDK 25. Absolute times are slower
than the author's PC; only the ratios between engines compare with R111-001. PDFium `chromium/8206`
for `linux-x64` from `_temp/pdf-corpus/pdfium/`, PDFBox 3.0.8 as bundled, with no JBIG2 or JPEG 2000
plugin. Outputs stay outside the repo.

### The probe runs off Windows

- `PdfiumProbeFileAccess.kt` (new): `FPDF_FILEACCESS` and `m_GetBlock` take C's `unsigned long`,
  so their shape comes from FFM's `canonicalLayouts()["long"]`: 32 bits on Windows, 64 on Linux and
  macOS. The old upcall bound `m_GetBlock`'s two arguments as `int`, which is wrong outside Windows.
- `PdfProbeMemory.kt` (new): `workingSetMb()` per OS. Linux reads `VmRSS`/`VmHWM`; macOS reads
  `ps -o rss=` and `getrusage`'s `ru_maxrss` for the peak. **The macOS branch is untested**: no Mac
  here.
- `PdfPasswordProbe`: `captureCallState("GetLastError")` exists on Windows only; elsewhere only
  `FPDF_GetLastError` is read.
- `PdfPrintProbe` returns early off Windows (GDI, "Microsoft Print to PDF").
- `WOKA_PDFIUM_DLL` keeps its name and takes `libpdfium.so` or `libpdfium.dylib` too.

### Error codes off Windows

`PdfPasswordProbe` on the AES-256 fixture:

| case | opened | `FPDF_GetLastError` afterwards |
|---|---|---|
| no password | no | 4 |
| wrong password | no | 4 |
| its password | yes | **4** |

The code lives in a PDFium global here and survives the next call, so a separate getter is reliable
right after a failure. It is **not reset by a success**: the opened document still reads 4.
`fpdfview.h` says so ("if the previous SDK call succeeded, the return value is not defined"). For
R111-102: read the code only when the load returned null, captured on Windows, plain elsewhere.
`FPDF_GetLastError` returns `unsigned long`; the probe binds it as `int`, which works because the
codes fit in the low 32 bits. Woka's binding should use the platform's `long`.

### PDFium crashes on one corpus file

`edge-cases/jpx_numcomps.pdf` (a JPEG 2000 image with an unusual number of components) **kills the
process** with SIGTRAP (exit 133) inside `FPDF_RenderPageBitmap` on page 0. Reproduced outside the
JVM with a 40-line C program (`_temp/pdf-bench/crashstep.c`) over the same `libpdfium.so`: it dies at the same call, so the binding
is not the cause. PDFBox opens the file and draws a blank page.

Every other file was stepped through the same C program (load, each page's render, form draw, text):
the 62 `perf/` files, the other 13 `edge-cases/`, the 96 `jbig2-conformance/` files and ISO
32000-1. None crashed; none failed to load. The damaged ones (`helloworld-bad`, `pdfjsbad1586`,
`bad-PageLabels`) open after PDFium's own repair.

This is the risk R111-001 accepted ("a crash inside PDFium takes Woka down"), now with a real file
behind it. **Still to check:** the same file with `pdfium.dll` on Windows, and whether a newer
`chromium/*` build fixes it. If it does not, R111-101 has to decide between rendering in a child
process and accepting it. The grid tile is the exposed path: a folder with such a file would crash
Woka on opening the folder, not on opening the file.

### The R111-001 table re-run on the new corpus

76 documents: `perf/` (62), `edge-cases/` without the crashing file (13), ISO 32000-1. Plus the 96
JBIG2 cases in a separate run. Reports are in `report.md` beside the PNGs (outside the repo).

**Fidelity**, checked by eye on side-by-side sheets with a difference map, not only by the numbers:

| what | PDFBox | PDFium |
|---|---|---|
| JPEG 2000 (`bug_jpx`, `jp2k-resetprob`, `jpx_smaskindata`, `jpx_subsampling`, `perf_codecs_jpx`) | blank page | drawn |
| JBIG2 (`perf_codecs_jbig2`) | blank page | drawn |
| JBIG2 conformance, 96 files | 0 of 96: blank | **96 of 96**: identical to each other, as the suite intends |
| hairlines (`perf_paths_hairlines`, 41 % differ) | thin, light | at least one device pixel wide, as the spec asks of a zero-width line |
| CJK, not embedded (`perf_text_cjk_nonembedded`) | missing glyphs as boxes | missing glyphs left out |
| text pages, 10–12 % differ | the same glyphs and layout; only anti-aliasing differs (PDFium a little lighter) | |

The CJK row depends on the fonts installed: the container has IPA Gothic and little else, so both
engines lack some glyphs. Re-check on Windows.

PDFBox without plugins draws nothing for JPX and JBIG2 and throws nothing to the caller. For JBIG2
it logs `SEVERE: Cannot read JBIG2 image: jbig2-imageio is not installed` (288 times in the run);
for JPX it logs nothing at all. Scans from archives use both.

**Speed**, the mean of up to 20 pages at 144 DPI, PDFBox ÷ PDFium, over 69 documents. Left out: the
six where PDFBox drew a blank page and pages faster than 3 ms.

| median | lower quartile | upper quartile |
|---|---|---|
| 2.0× | 1.6× | 5.4× |

PDFium is slower on two: `ArabicCIDTrueType` (18 vs 20 ms) and `perf_text_transformed` (157 vs
200 ms). The large gaps are images and shadings:
`perf_transparency_group_stacks` 2409 vs 149 ms, `perf_shadings_function_based` 1758 vs 271 ms,
`perf_images_inline_raw` 1199 vs 42 ms.

ISO 32000-1 (756 pages): open 684 vs 19 ms, mean page 36 vs 5 ms, every page's thumbnail 4.8 s vs
1.2 s. Text, links (3966) and outline (823) agree with R111-001's Windows run.

**Memory**: both engines in one run, so not per engine: peak 897 MB for the 76-document run, 339 MB
for the JBIG2 run. Per-engine runs as in R111-001 are still to do.

### The crash is old and deliberate

- **Not a regression.** The same file crashes PDFium `chromium/6462`, `7483`, `8149` (from the
  `pypdfium2` 4.30, 5.0 and 5.15.2 wheels on PyPI) and `8206`: over two years of builds.
- **No newer build to try.** `chromium/8206` is the latest tag of `bblanchon/pdfium-binaries` on
  2026-12-10. PDFium's own source (`pdfium.googlesource.com`) is closed to this session's network.
- **Where.** gdb: `fxcodec::CJPX_Decoder::Decode` ← `CPDF_DIB::LoadJpxBitmap` ←
  `CPDF_ImageRenderer` ← `FPDF_RenderPageBitmap`. A trap instruction: a `CHECK` failing, PDFium's
  deliberate stop on a broken invariant, not a stray pointer.
- **What it means.** PDFium has many such checks; Chrome survives them because PDFium runs in a
  sandboxed process. Fixing this one file does not protect Woka from the next. The choice for
  R111-101 is whether to render in a separate process, not how to patch this file.

### Every engine over the same corpus (native, outside the JVM)

Each engine as a native process over the same 76 documents and the 96 JBIG2 cases: the first ≤ 20
pages at 144 DPI on white, two runs, the faster kept. Wall time includes start, open and render.
- PDFium `chromium/8206`: `pdfium_bench`, a 40-line C program (forms drawn);
- hayro 0.10.0 (Rust, MIT/Apache 2.0): `hayro-bench`, a 40-line Rust program, built with Cargo;
- MuPDF 1.23.10 (`mutool draw`, Ubuntu's build, **without ICC colour management**: it warns
  "ICC support is not available", so its CMYK and ICC rows are not a fair verdict on MuPDF);
- Poppler 24.02 (`pdftoppm`).

The programs and the driver are in `_temp/pdf-bench/`, temporary like the corpus. MuPDF
and Poppler write PPM to a RAM disk; the other two render without writing.

**Robustness.** No engine but PDFium crashed or failed on any file. On `jpx_numcomps.pdf`, the one
that kills PDFium: hayro draws it, MuPDF stops with exit code 1, Poppler draws it with 18 warnings.

**Speed**, against PDFium (below 1 = faster than PDFium):

| engine | whole process, median (quartiles) | per page in the process, median | ISO 32000-1, 756 pages | peak memory, ISO 756 pages |
|---|---|---|---|---|
| PDFium | 1 | 1 | 3.7 s | 45 MB |
| hayro | 0.96 (0.69–1.30) | 0.89 | 3.7 s | 74 MB |
| MuPDF | 1.21 (1.00–1.52) | 1.07 | 5.4 s | 95 MB |
| Poppler | 2.34 (1.69–3.16) | — | 11.3 s | 41 MB |

On the JBIG2 cases: hayro 1.00, MuPDF 1.75, Poppler 4.75. hayro is slowest against PDFium on
Type 3 fonts and soft masks (`perf_text_type3_bitmap` 137 vs 19 ms, `perf_transparency_soft_masks`
317 vs 83 ms).

**Fidelity**, page 1 against PDFium's, then by eye on side-by-side sheets where they differ:

| | hayro | MuPDF 1.23 | Poppler |
|---|---|---|---|
| main corpus, > 15 % of pixels differ from PDFium | 4 of 76 | 8 | 9 |
| JBIG2 conformance, drawn right | **96 of 96** | 72 (refinement cases come out black) | 87 (halftone-skip cases blank) |

- hayro against PDFium: identical on 19 of 76 documents, under 1 % on 45, under 5 % on 59.
- **`jpx_subsampling.pdf`: PDFium is the one that is wrong.** It draws the top half only: two images
  are missing and the colours differ. hayro and MuPDF, independently, draw the same full page.
  That is PDFium's second JPEG 2000 failure in this corpus, after the crash.
- `perf_structure_transfer_functions`: all four differ in one panel; without a reference rendering
  it is not known which is right.
- `perf_text_cjk_nonembedded`: about 22 % in every engine — the container's missing CJK fonts.
- Not checked by eye: `perf_text_labels` (11–17 % in all three) and the MuPDF-only differences on
  hairlines, colour spaces and images, which its missing ICC support may explain.

### hayro as a candidate

What the numbers above say: as fast as PDFium, close to it on this corpus, better on JPEG 2000, and it
did not crash. What it costs, from its source:
- **No C API.** Woka would need its own small Rust library with a C interface for FFM, and Rust in
  the build for Windows and macOS.
- **Rendering only.** No ready text extraction with glyph boxes, links or outline: its interpreter
  hands out each glyph with its Unicode and position, so text, search and selection (R111-103) would
  be built on top. Links and outline would be read from its object layer (`hayro-syntax`).
- It draws annotation appearance streams (`/AP`); form widgets without one were not checked.
- It opens encrypted files (`hayro-syntax` has a decryption module); passwords not tried yet.
- **Safe Rust** (`#![forbid(unsafe_code)]`): a broken file ends in a panic, which a C boundary can
  catch and turn into an error, instead of a trap that ends the process. Stack overflow, abort and
  out-of-memory still end it.
- Young: version 0.10, one main author, active. Its own suite is about 1500 files from pdf.js and
  PDFBox.

### PDFium as the writer too

From `fpdf_save.h`, `fpdf_edit.h`, `fpdf_annot.h`, `fpdf_ppo.h`, `fpdf_attachment.h`,
`fpdf_signature.h`, `fpdf_doc.h` of `chromium/8206`:

| R111-104…115 needs | PDFium |
|---|---|
| incremental save | yes, `FPDF_SaveAsCopy(…, FPDF_INCREMENTAL)` |
| page import, rotation, deletion | yes (`fpdf_ppo.h`, `fpdf_edit.h`) |
| annotations | yes, 66 functions |
| attachments | read and write |
| **encryption on save** | **no**: it can only remove security (`FPDF_REMOVE_SECURITY`) |
| **a private dictionary for Woka's recipe** | **no** general object API |
| **metadata, XMP** | **read only** (`FPDF_GetMetaText`) |
| signatures | read only: `ByteRange` and `Contents`, so verification is Woka's own |

PDFium cannot replace PDFBox as the writer: encryption, the recipe and metadata editing are
missing. **PDFBox writes** stands.

### PDFBox plugins (for R111-108 and R111-109)

Only needed if PDFBox decodes images, for the optimizer or image extraction; rendering is PDFium's.
Licences not confirmed: Maven Central answered 429 all afternoon. From memory, to be checked:
`org.apache.pdfbox:jbig2-imageio` (latest 3.0.5) is Apache 2.0; `jai-imageio-jpeg2000` carries a
Sun BSD-style licence plus the JJ2000 licence, not a standard OSI one. Decoding images through
PDFium (or hayro) instead avoids both.

### Not done here — for the author at home

Needs Windows, macOS, the author's documents or an application install:
1. `PdfEngineProbe` on Windows once: the Windows shape of `FPDF_FILEACCESS` was rewritten here and
   could not run.
2. `jpx_numcomps.pdf` and `jpx_subsampling.pdf` with `pdfium.dll`, and in Edge or Chrome (PDFium in a
   sandbox: does the tab crash, is the half page the same?).
3. The R111-001 table over d01–d21 with hayro added: the scans and signed forms are where speed and
   fidelity matter. A Windows build of the bench programs is needed (MSVC for PDFium, `cargo build`
   for hayro). MuPDF is no longer needed here (settled above).
4. The OS engines, the application timings, printing (unchanged from above).
5. A decision for R111-101: PDFium in-process, PDFium in a child process, or hayro behind a Rust
   shim. The numbers for it are above; the deciding measurements are item 3.

## Done when

- Every candidate above is measured or ruled out with a reason, recorded here with a date.
- The corpus covers the additions, and the R111-001 table is re-run over it.
- The probe runs on Windows and macOS.
- The application table and the optimizer comparison are recorded, and the printing path is known on
  both platforms.
- The decision log in the feature doc either confirms PDFium + PDFBox or records the replacement,
  and the author agrees.
