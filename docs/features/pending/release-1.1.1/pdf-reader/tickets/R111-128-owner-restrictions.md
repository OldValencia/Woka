# R111-128 — Say when the owner restricted a PDF

| | |
|---|---|
| **Order** | After R111-127, before R111-103 |
| **Depends on** | R111-101 (the worker), R111-122 (the client), R111-120 (the stage), R111-102 (the stage's opening) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** A PDF whose owner restricted printing, copying text or changes opens in full, and a notice
over its pages says what was restricted and that Woka does not enforce it, as `#viewer/lease` draws
it.

**Why now.** Woka shows such a file fully and says nothing. Its owner asked readers not to copy it,
and the reader should know Woka does not honour that (decision 2026-12-10, `release-1.1.1.md`).
R111-103 (copy) and R111-118 (print) make the restriction concrete, so the notice comes before them.

## Shape

- **What is read.** The `/P` entry of the file's encryption dictionary: bit 3 printing, bit 4
  changes, bit 5 copying text (ISO 32000-1, table 22). A clear bit is a restriction. A file
  without encryption, or one whose `/Encrypt` cannot be found, has none.
- **Where it is read.** hayro keeps the trailer and the permission bits crate-private (R111-003). The
  worker finds the last `/Encrypt N G R` in the file's bytes, the newest trailer's. It reads that
  object's `/P` through `pdf.xref().get::<Dict>(…)`, which is public.
  - The probe, 2026-12-11: the ISO spec answers `P = -28` (copying text and changes restricted),
    `owner-only-r6.pdf` `-3376`, and `base.pdf` no `/Encrypt`.
  - An `/Encrypt` written as a direct dictionary in the trailer is not read: no notice. Writers put it
    in an object of its own.
- **Protocol 3.** The `OPEN` reply ends with a `u32 restrictions`: bit 0 printing, bit 1 copying
  text, bit 2 changes. A protocol-2 worker is `Unavailable`, as any other protocol is. The author
  rebuilds `woka_pdf.exe` (`build.ps1`).
- **The notice** (`.pdf-notice`):
  - glass, 1 dp border, radius 12, top-centre of the stage 16 dp down, at most 620 dp wide;
  - the shield (`icon('shield')`, 18 dp, accent), then the sentence at 13 sp, then a quiet `OK`;
  - the sentence: "The owner of this PDF restricted *list*. Woka shows it fully and does not enforce
    these restrictions." The list names only what this file restricts, in the order printing,
    copying text, changes, joined "a, b and c". With one item the end reads "this restriction".
- **`OK` hides it** for as long as the viewer shows this file. Opening the file again shows it
  again, as the mockup's `pdfDefaults` does. Nothing is stored.
- **A protected file** shows the notice once its password opens it, if its owner restricted it.

## Steps

1. **`natives/pdf/src/rights.rs`** (new):
   - `pub fn restrictions(pdf: &Pdf) -> u32`: the last `/Encrypt` followed by `N G R` in
     `pdf.data()`; `pdf.xref().get::<Dict>(ObjectIdentifier::new(N, G))`; its `P` as `i64`;
   - bits 3, 5 and 4 (1-based) clear map to 1, 2 and 4. No `/Encrypt`, no object or no `P` gives 0;
   - unit tests on the bit mapping (`-28` → copying text and changes; `-4` → none; `-64` → all).
2. **`natives/pdf/src/store.rs`:** `open` answers `(sizes, restrictions)`, read once the `Pdf` parses,
   inside `guarded`.
3. **`natives/pdf/src/main.rs`** and **`wire.rs`:** `PROTOCOL = 3`; `sizes` becomes `opened(pages,
   restrictions)`, which appends the `u32`. `natives/pdf/README.md`: protocol 3, the `OPEN` reply's
   new field.
4. **`core/pdf/PdfValues.kt`:** `enum class PdfRestriction { Printing, CopyingText, Changes }`.
   **`core/pdf/PdfEngine.kt`:** `PdfDocument.restrictions: Set<PdfRestriction>`.
5. **`core/pdf/worker/PdfWire.kt`:** `PROTOCOL = 3`.
   **`PdfReplies.kt`:** `pageSizes` becomes `opened(body): PdfOpenedBody?` with `pages` and
   `restrictions`. The body is the sizes and then exactly 4 bytes; anything else is null.
6. **`core/pdf/worker/PdfSchedulerReplies.kt`:** the open path passes the restrictions to
   `WorkerPdfDocument`. The reopen path compares the pages as before.
   **`WorkerPdfDocument.kt`:** takes `restrictions`.
7. **`feature/viewer/document/PageBitmaps.kt`:**
   `DocumentOpening.Pages(sizes, restrictions = emptySet())`.
8. **`shield.svg`** (the mockup's path, stroke 1.5) and `Icons.Static.Shield`.
   **`feature/viewer/document/DocumentNotice.kt`** (new):
   - `RESTRICTION_NOTICE_TAG`, `RESTRICTION_OK_TAG`;
   - `fun restrictionNotice(restrictions): String`;
   - `@Composable RestrictionNotice(restrictions, onDismiss)`, drawn as the Shape says.
9. **`feature/viewer/document/DocumentStage.kt`:** `var noticed by remember(file)`. The
   `DocumentScroll` sits in a `Box` with `RestrictionNotice` top-centre while the restrictions are
   not empty and `noticed` is false.

This is one ticket of 11 production files. The read, the protocol and the notice are one behaviour:
without the notice the worker's answer shows nothing, and without the read the notice has nothing to
say (§4).

## Files

- `natives/pdf/src/rights.rs` (new), `store.rs`, `main.rs`, `wire.rs`, `README.md` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt, the cross build)
- `shared/src/jvmMain/kotlin/com/woka/core/pdf/PdfValues.kt`, `PdfEngine.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/core/pdf/worker/PdfWire.kt`, `PdfReplies.kt`,
  `PdfSchedulerReplies.kt`, `WorkerPdfDocument.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/PageBitmaps.kt`, `DocumentStage.kt`
  (edit), `DocumentNotice.kt` (new)
- `shared/src/commonMain/composeResources/drawable/shield.svg` (new),
  `shared/src/commonMain/kotlin/com/woka/core/ui/icons/Icons.kt` (edit)
- Tests: `natives/pdf/tests/worker.rs`, `jvmTest/unit/PdfWireTest.kt`,
  `jvmTest/support/FakePdfWorker.kt`, `jvmTest/support/PdfFixtures.kt` (edit);
  `jvmTest/ui/PdfRestrictionUiTest.kt` (new)

## Tests

- `cargo test`:
  - the bit mapping;
  - the worker's `OPEN` of a plain PDF ends in `0`.
- `unit/PdfWireTest`: `opened` reads the sizes and the restrictions; a body without the 4 bytes, or
  with more, is null.
- `FakePdfWorker` answers all three for a file named `restricted`, 0 otherwise.
- `PdfFixtures.restricted`: PDFBox, empty user password, owner password, printing, copying and
  changes not allowed.
- `ui/PdfRestrictionUiTest`, with the real worker (skipped when it is not built):
  - `restricted` shows the notice with all three named;
  - `OK` hides it;
  - `plain` shows none;
  - `restrictionNotice` for one, two and three items.

## Done when

- The tests above, `cargo test` and `./gradlew :shared:build` green (failures elsewhere checked
  against a clean copy and reported), the anti-FQN check clean, every file under 150 lines.
- The notice checked by eye against `#viewer/lease`.
- The author, on Windows, after `build.ps1`:
  - the ISO spec shows "copying text and changes";
  - their own restricted PDF, if they have one, shows what it restricts.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **The worker.** `cargo test` green: 9 unit tests, 7 pipe tests. `cargo fmt --check` and
  `cargo clippy --all-targets` are clean.
  - The bit tests first held only `-28`, `-4` and `-64`, which do not tell bit 4 from bit 5. A
    mutation swapping them passed. `-3376` (R111-003's `owner-only-r6.pdf`) and `-8` were added;
    both swaps now fail.
  - `woka_pdf.exe` was rebuilt with the cross build (`x86_64-pc-windows-gnu`). It imports only
    Windows system DLLs, GUI subsystem. The Linux binary was rebuilt with `build.sh`.
- **The client.** `PdfRestrictionUiTest` 4/4 and `PdfOpenReplyTest` 3/3 are green.
  `PdfWireTest`, `PdfDocumentCacheTest` and `PdfPasswordUiTest` are green too.
  - A mutation dropping the bits in `PdfReplies.opened` failed both notice tests and the reply test.
- **A deviation.** The `OPEN` reply's test moved out of `PdfWireTest` into `PdfOpenReplyTest`.
  `PdfWireTest` stood at the 150-line bound.
- **Build.** `:shared:build`: 2133 tests, 38 failed, 19 skipped.
  - The failures are the environmental baseline, plus `VideoCanvasHoldUiTest` and
    `FolderDeleteConfirmUiTest`.
  - `FolderDeleteConfirmUiTest` passes alone: 2/2.
- **Anti-FQN check:** clean. Every changed file is at most 150 lines.
- **By eye, against `#viewer/lease`** ([screenshot](../assets/r111-128-notice.png)): glass,
  top-centre, 620 dp at most, the accent shield, the sentence on two lines, a quiet `OK`. The
  mockup's glass blurs what is behind it. Woka's glass does not blur, as `PagePositionLabel`'s does
  not.
- **Left to the author, on Windows:**
  - pull the rebuilt `woka_pdf.exe`, or run `build.ps1`. A protocol-2 worker reads no PDF at all;
  - the ISO spec shows "copying text and changes";
  - their own restricted PDF, if they have one.

## Checked on Windows (2026-12-11)

- Checked by the author: the ISO spec shows the notice, and `OK` hides it.
