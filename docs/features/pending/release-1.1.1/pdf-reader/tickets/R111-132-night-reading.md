# R111-132 — Night reading

| | |
|---|---|
| **Order** | After R111-110; before R111-133, which draws its pages the same way |
| **Depends on** | R111-131 (the shape of a new worker op), R111-123 (tiles), R111-120 (the page strip) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** The pill's Night reading button darkens a PDF's pages for a dark room and leaves every
picture in them as it is, as `#viewer/pdf-night` draws it.

**Why now.** Pages are paper-white in both themes (Decisions, 2026-12-10, R111-002); only night
reading darkens them. A white page in a dark room is the reader's most common complaint, and
presentation (R111-133) draws its pages through the same code.

## Shape

The author's answers, 2026-12-11 (`release-1.1.1.md`, Decisions):

- **The button** (`#pdf-night`): in the pill after Find, Phosphor's `moon`, tooltip "Night reading".
  It is pressed while night reading is on, tinted as Contents' button is. Hidden for a locked PDF.
- **Remembered**, in `settings.json`: night reading is the reader's, not the file's. It stays on from
  one PDF to the next and after a restart.
- **The pages:** lightness inverted, hues kept, the mockup's `invert(1) hue-rotate(180deg)
  brightness(.9)` as one colour matrix. White paper becomes black, black ink 90 % white, a blue
  chart stays blue.
- **The pictures** stay as they are: every **raster** image the page draws, a scan included,
  inside the rectangle it is drawn in, cut by its clip. No threshold and no guess: the worker reports
  where each image is drawn. A **stencil** mask (one-bit ink in a fill colour) is ink and darkens
  like text.
- **What it covers:** the pages, deep zoom's tiles, the page strip's thumbnails, and presentation
  (R111-133). Not the carousel and not the grid: those are files, not pages being read.

## Wire: protocol 7

- **New op:** `IMAGES`, op 7, body `u32 doc`, `u32 page`. Answered by the pool.
- **Reply** `OK`: `u32 n`, then `n` × `f32 left, top, right, bottom`, in points from the page's
  top-left corner with its rotation applied, as `LINKS` gives its rectangles. At most 4096; past
  that the rest are dropped (they darken).
- **`HELLO`** says protocol 7 and ops `0 1 2 3 4 5 6 7`.

## Steps

1. **`natives/pdf/`:**
   - **`src/images.rs`** (new): `struct Pictures`, a `Device` like `text.rs`'s `Glyphs`. It keeps a
     stack of clip bounding boxes (`push_clip_path` / `pop_clip_path`). `draw_image` takes a
     `RasterImage`'s unit square through `props.transform`, intersects its bounding box with the
     clip on top, and keeps it when it is not empty; a `StencilImage` is skipped;
     `fn images(store, doc, page) -> Vec<[f32; 4]>`, in the page's coordinates as `links.rs` maps
     them;
   - **`wire.rs`:** `PROTOCOL = 7`, `OPS` adds 7, `Request::Images { doc, page }`;
   - **`main.rs`:** `mod images`; the pool answers `Request::Images`;
   - **`README.md`:** protocol 7 and the `IMAGES` row.
2. **`core/pdf/PdfImages.kt`** (new): `data class PdfPicture(left, top, right, bottom)`, in points as
   `PdfLink`'s rectangle is; `sealed interface PdfImages { Read(pictures: List<PdfPicture>),
   Failed(reason) }`.
   **`PdfEngine.kt`:** `suspend fun images(page, priority): PdfImages` on `PdfDocument`.
3. **`core/pdf/worker/`:** `PdfWire.kt` (`PROTOCOL = 7`, `IMAGES = 7`, `fun images(tag, doc, page)`);
   `PdfPageJobs.kt` (`PdfImagesJob`, through `OnPage`); `PdfImageReplies.kt` (new,
   `PdfReplies.images(body)`, null for a body that does not end with its last rectangle);
   `WorkerPdfDocument.kt` (`images()`).
4. **`core/data/WokaSettings.kt`:** `val pdfNightReading: Boolean = false`.
   **`SettingsMutations.kt`:** `setPdfNightReading(on)`, a `.copy()`.
5. **`feature/viewer/document/DocumentPillControl.kt`** (new): `PagesAcrossControl` and
   `pagesAcrossFor`, moved out of `PagesAcrossButton.kt`, which is at 150 lines. The control gains
   `night: Boolean` and `onNight`. **`FindButton.kt`:** `DocumentPillButtons` draws the Night button
   after Find. **`core/ui/icons/Icons.kt`** and `composeResources/drawable/moon.svg` (new).
6. **`feature/viewer/document/NightPage.kt`** (new):
   - `val NIGHT_MATRIX: ColorMatrix`: invert, hue-rotate 180°, brightness 0.9, as one matrix;
   - `fun DrawScope.drawPage(bitmap, dst: IntRect, night: Boolean, pictures: List<PdfPicture>?, pointsToPx: Float)`
     draws [bitmap] into [dst] with `ColorFilter.colorMatrix(NIGHT_MATRIX)` when [night], then each
     picture again without a filter, under `clipRect` of its rectangle in pixels. With night off it is
     today's `drawImage`;
   - `fun nightThumbnail(bitmap, pictures, pointsToPx): ImageBitmap` bakes the same into a new small
     bitmap, for the page strip.
7. **`feature/viewer/document/PagePictures.kt`** (new): `class PagePictures(read)`, a page's
   rectangles read once and cached per file, as `PageTexts` caches text; read through the cache as
   `readOutline` reads. Asked only while night reading is on. `PageMarks` gains `pictures`.
8. **Drawing:** **`DocumentRow.kt`** and **`PageTileLayer.kt`** call `drawPage` in place of their
   `drawImage`; **`MediaViewerPlayerFrames.kt`**'s `loadPreview` for a `MediaItem.Document` passes
   the thumbnail through `nightThumbnail` while night reading is on, cached under the preview's key
   plus `#night`. **`DocumentStage.kt`** reads the setting and hands it down.
9. **`woka_pdf.exe`:** rebuilt with `build.ps1` (MSVC), for protocol 7.

The ticket is larger than §4a's eight files. The rectangles without the drawing show the author
nothing, and the drawing without them would turn every photo into a negative (§4).

## Files

- `natives/pdf/src/images.rs` (new); `wire.rs`, `main.rs`, `README.md`, `tests/worker.rs` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt)
- `shared/src/commonMain/`: `core/data/WokaSettings.kt`, `SettingsMutations.kt`,
  `core/ui/icons/Icons.kt` (edit); `composeResources/drawable/moon.svg` (new)
- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/pdf/`: `PdfImages.kt` (new); `PdfEngine.kt` (edit);
  - `core/pdf/worker/`: `PdfImageReplies.kt` (new); `PdfWire.kt`, `PdfPageJobs.kt`,
    `WorkerPdfDocument.kt` (edit);
  - `feature/viewer/document/`: `DocumentPillControl.kt`, `NightPage.kt`, `PagePictures.kt` (new);
    `PagesAcrossButton.kt`, `FindButton.kt`, `DocumentSelection.kt`, `DocumentRow.kt`,
    `PageTileLayer.kt`, `DocumentStage.kt` (edit);
  - `feature/viewer/shell/MediaViewerPlayerFrames.kt` (edit)
- Tests: `jvmTest/unit/PdfImageReplyTest.kt`, `jvmTest/unit/NightMatrixTest.kt`,
  `jvmTest/ui/PdfNightUiTest.kt` (new); `jvmTest/support/PdfFixtures.kt` (edit: `pictured`)

## Tests

- **`cargo test`:** `wire.rs` round-trips op 7 and `HELLO` says protocol 7; `tests/worker.rs` on a
  page with a raster image at a known place, the same image clipped to its left half, and a stencil
  mask: two rectangles, the second half as wide, and none for the mask. A page with no image answers
  none.
- **`unit/PdfImageReplyTest`:** rectangles read back; a truncated body is null.
- **`unit/NightMatrixTest`:** white → black; black → 90 % grey; pure red stays red-dominant (R
  above G and B).
- **`ui/PdfNightUiTest`** (the real worker, `PdfFixtures.pictured`: black text on white, and a red
  raster image of 200 × 100 pt):
  - the button turns night reading on and `settings.pdfNightReading` follows; again turns it off;
  - with it on, a pixel of the page's paper is near black (`captureToImage`), a pixel inside the
    picture is still red;
  - another file opens with night reading still on.

## Done when

- The tests above, `cargo test`, `cargo clippy` and `cargo fmt --check` green, and
  `./gradlew.bat :shared:build` green. The anti-FQN check is clean, and every file is under 150
  lines.
- The ISO spec and a scan checked by eye against `#viewer/pdf-night`: the spec's pages dark, the
  scan's page as it is.
- `woka_pdf.exe` rebuilt: it imports only system DLLs and runs as a GUI subsystem program.
- The author, on Windows: night reading on a report with photos, on the ISO spec at deep zoom, and
  after a restart.
- The pdf-reader status row says **done**, with the date.

## Checked

- **Departures from the steps.**
  - `drawPage` takes an offset and a size, not an `IntRect`, so the tiles draw through it too.
  - While night reading is on, a sheet draws nothing over its dark paper until the page's pictures
    are read, so a photo never shows as its negative; pictures are read at `Visible` for that reason.
  - The setting is written through `PlaybackSettings.setPdfNightReading`, as the reading position is,
    not through `SettingsMutations.kt`, which is at 145 lines.
  - The strip is keyed on night reading, so its thumbnails load again when it turns; a thumbnail
    whose pictures cannot be read stays as it is.
  - `pictured` is `support/PdfPictureFixture.kt`'s `writePictured`, not a `PdfFixtures` property:
    that file is at 147 lines.
- **Tests:** `cargo test` (the wire's op 7, `HELLO` protocol 7, the worker test on two pictures, one
  clipped, and a stencil mask), `cargo clippy -D warnings` and `cargo fmt --check` green;
  `PdfImageReplyTest` 3, `NightMatrixTest` 3, `PdfNightUiTest` 2 green on Windows through the real
  worker.
- **`woka_pdf.exe`** rebuilt with `build.ps1`: GUI subsystem; imports `KERNEL32`, `ntdll`,
  `bcryptprimitives` and `api-ms-win-core-synch` only.

## Checked on Windows (2026-12-11)

- Checked by the author: night reading on and off from the pill, apart from the app's theme.
