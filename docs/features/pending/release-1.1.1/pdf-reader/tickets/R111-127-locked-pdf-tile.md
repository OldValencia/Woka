# R111-127 — A protected PDF's tile shows a lock

| | |
|---|---|
| **Order** | After R111-102, before R111-128 |
| **Depends on** | R111-119 (the PDF tile, its chip, the torn page), R111-102 (`Icons.Static.Lock`, the kept password) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** A PDF that needs a password shows a lock in its tile's place, and its grid and carousel
chips read lock + `PDF`, as `Tax return 2025.pdf` does in `#library/documents`.

**Why now.** Since R111-119 a protected PDF's tile shows the torn page, which says "damaged". The
file is not damaged: R111-102 opens it. The tile should say why there is no page.

## Shape

- **"Protected"** means the file needs a password: one is kept for it (R111-102), or an open
  without one answers `NeedsPassword`. A file opened by its password stays protected for the grid.
- **The tile draws no page of a protected file,** before or after it is opened in the viewer. The
  grid is where a file is glanced at, and a password is a request not to show it. Its caption counts
  no pages either.
- **The glyph** is `Icons.Static.Lock` drawn as the torn page is (`TileGlyph`: 64 dp, half
  opacity, `textPrimary`), tagged `lock-glyph`. It shows only once the decode has answered, as the
  torn page does.
- **Which glyph** follows the chip, the tile's one probe of the file. A lock in the chip gives the
  lock, a plain `PDF` gives the torn page, and no chip yet gives nothing. So a protected tile never
  flashes the torn page while its chip is on the way.
- **The chips:** the grid's `TileChipLabel("PDF", Icons.Static.Lock)` and the carousel's
  `MediaChip`, the 8 dp lock before `PDF` (the chip already draws a glyph before its text).
- **The viewer's carousel** keeps drawing what it draws: a protected file's cover is the poster,
  which exists only after the password (R111-102).

## Steps

1. **`core/pdf/PdfDocumentCache.kt`:** `suspend fun isProtected(file): Boolean`: `unlocked(file)`,
   or `open(file, Cover)` answers `NeedsPassword`.
2. **`feature/viewer/image/PdfStillDecoder.kt`:** `suspend fun isProtected(file)` asks the cache.
3. **`core/utils/StillCover.jvm.kt`:** `loadStillCover` answers null and `countFrames` 1 for a
   protected PDF, before any decode.
4. **`feature/viewer/shell/CarouselChip.kt`:** `CarouselChip.Pdf` becomes
   `data class Pdf(val locked: Boolean)`. The probe asks `PdfStillDecoder.isProtected`.
   `MediaChip` draws `Icons.Static.Lock` before `PDF` when locked.
5. **`core/ui/components/TileChipProbe.jvm.kt`:** `CarouselChip.Pdf` maps to
   `TileChipLabel("PDF", Icons.Static.Lock.takeIf { locked })`.
6. **`core/ui/components/FolderCardPreview.kt`:**
   - `LOCK_GLYPH_TAG`;
   - a document's `unreadable` draws the lock when the chip's glyph is the lock, the torn page when
     there is a chip without it, and nothing while there is none.

## Files

- `shared/src/jvmMain/kotlin/com/woka/core/pdf/PdfDocumentCache.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/image/PdfStillDecoder.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/core/utils/StillCover.jvm.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/CarouselChip.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/core/ui/components/TileChipProbe.jvm.kt` (edit)
- `shared/src/commonMain/kotlin/com/woka/core/ui/components/FolderCardPreview.kt` (edit)
- Tests: `jvmTest/ui/PdfTileUiTest.kt` (edit), `jvmTest/integration/PdfDocumentCacheTest.kt` (edit)

## Tests

- `integration/PdfDocumentCacheTest` (`FakePdfWorker`):
  - `isProtected` is true for `open-locked`, before and after `unlock`;
  - it is false for a plain file.
- `ui/PdfTileUiTest`, with the real worker for the protected cases (skipped when it is not built):
  - `PdfFixtures.locked` with its probed chip: the lock glyph, no torn page, and the chip's glyph is
    the lock;
  - the same after `unlock` with `PDF_FIXTURE_PASSWORD`: still the lock, and `loadStillCover`
    answers null;
  - the junk file, with its probed chip, still shows the torn page. The existing two tests pass
    the chip the grid would.

## Done when

- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The tile and the chip checked by eye against `Tax return 2025.pdf` in `#library/documents`.
- The author, on Windows: a protected PDF of their own in a folder shows the lock, before and after
  opening it in the viewer.
- The pdf-reader status row says **done**, with the date.

## Checked

2026-12-11, on Linux:

- **Tests.** `PdfDocumentCacheTest` 7/7 and `PdfTileUiTest` 4/4. The new tests:
  - "a protected file stays protected once its password is given";
  - "a protected PDF shows a lock and its chip says so";
  - "opened by its password it still shows no page in the grid".

  `CarouselChipTest`, `TileChipUiTest`, `CarouselBadgesUiTest` and `PdfPasswordUiTest` are green.
- **Mutations.** Two mutations, both caught, then the code was restored:
  - `isProtected` forgetting the kept password failed the cache test and the "opened by its
    password" tile test;
  - the tile never drawing the lock failed both protected tile tests.
- **Build.** `:shared:build`: 2126 tests, 38 failed, 19 skipped.
  - The failures are the environmental baseline, plus `AudioSessionWalkTest` and
    `FolderSelectionTest`, which are flaky under load.
  - Run alone, both pass: 1/1 and 8/8.
- **Anti-FQN check:** clean. Every changed file is under 150 lines.
- **By eye, against `Tax return 2025.pdf` in `#library/documents`:**
  - the lock takes the page's place, and both chips read lock + `PDF`, as in the mockup;
  - the glyph is drawn as the torn page is (R111-119), so the two read as one family;
  - the mockup's caption says `PDF · locked · 310 KB`. Woka's first said `PDF · 310 KB`; the author
    asked for the word the same day, and the caption now reads as the mockup's (`withLocked`,
    `TileChipUiTest` "a protected PDF's caption says locked", caught by a mutation).
- **Left to the author, on Windows:** a protected PDF of their own in a folder shows the lock,
  before and after opening it in the viewer.

## Checked on Windows (2026-12-11)

- Checked by the author: the lock on a protected PDF's tile and chip in their own folder.
