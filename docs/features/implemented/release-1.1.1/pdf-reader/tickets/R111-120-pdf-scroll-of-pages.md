# R111-120 — Read a PDF as a scroll of pages

| | |
|---|---|
| **Order** | After R111-119, before R111-123 and R111-121 |
| **Depends on** | R111-119 (the kind, the page strip, `PdfDocumentCache`), R111-122 (`core/pdf/`), R111-101 (`woka_pdf`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Replace the viewer's one-page-at-a-time picture for a PDF with R111-002's reader: the
pages scroll vertically, 1–4 across; Fit, Fill and Actual size a row; the strip marks the row in
view; "Page n of N" says where you are; and the file reopens where it was left.

**Why now.** R111-119 shows a PDF and its strip, but a PDF is read by scrolling, and every
later reader ticket (R111-102's lock, R111-103's find and links, R111-110's extras) draws on this
stage. R111-123's deep-zoom tiles replace how a page is drawn past 4096 px, not the stage.

## Shape

**The stage replaces `MediaViewerContent`, nothing else** (`#viewer/report`, `pdf-2`, `pdf-4`).
The toolbar, the arrows, the carousel, the strip and the pill stay the viewer's. ←/→ still change
the file. The still load stops at page 1's preview for a PDF: it is the carousel's poster and the
ambient backdrop's, while the stage draws the pages itself. R111-119's full decode of the page in
view is no longer asked for.

**Rows.** Pages are laid out `across` to a row (1–4), 16 dp apart both ways. The stage is inset as
`.pdf-view` is (16 top, 72 right, 132 bottom, 96 left: the strip's side). A row narrower than the
stage is centred. A row wider than it scrolls sideways, with Shift + wheel or a drag. A vertical
scrollbar in the stage's right edge, styled by `LocalScrollbarStyle` as the grid's.

**One scale for the whole document.** Fit, Fill and Actual are reckoned on the document's widest
row and tallest page, not the row in view. A landscape page in a portrait document does not make
the zoom jump as it scrolls past; it is drawn at the same scale and centred.
- **Actual is the printed size:** a point is 4/3 dp (96 per inch), as the mockup's
  `ACTUAL_WIDTH = 595 * 96 / 72`.
- **Fit shows a whole row and one whole page,** the mockup's `min(fitWidth, fitPage)`.
- **Fill fills the width with the row.** A scroll has no bottom to fill to.
- **The pill's arithmetic is unchanged** (`ZoomScale`, `SizeControl`). The stage reports a
  container and a native size that make it right:
  - the native size is the row's pages at Actual, without the gaps, which do not scale;
  - the container is the stage less the row's gaps, never taller than the row at full width
    (`scrollContainer`). `fitPercent` is then the mockup's Fit, `fillPercent` its Fill, and the
    label reads `Fit · 68%` as in the mockup.
- `startSizeMode` already gives a `Document` the videos' default, as R111-119 left it.

**A new size keeps the page in view** (the mockup's `layoutPdf`). Ctrl + wheel zooms one step
(`stepUp` / `stepDown`) and keeps the point under the cursor where it is. The pill's ± and its menu
keep the row in view at the same fraction of its height. A plain wheel scrolls. A drag pans both
axes, as on a picture; R111-103 makes a drag over text select it. A double-click does nothing, as in
Preview.

**The row in view** is the first row more than 8 dp of which is below the stage's top edge, the
mockup's `onPdfScroll`. `state.frameIndex` is its first page. That one value drives everything:
- the stage writes it as it scrolls;
- the strip reads it, and a strip click writes it. The stage then scrolls to a page that is not in
  the row in view, and only then, so its own writes do not move it;
- PageUp / PageDown step a row (`frameIndex ± across`);
- "Page n of N" reads `frameIndex + 1`.

↑/↓, which change the volume on a film, scroll 40 dp on a PDF.

**Drawing a page.**
- A page is drawn at the scale it is shown, rounded up to the next quarter-octave (2^(k/4)), so a
  wheel zoom renders anew at most every ~19%.
- Until the new render lands, the page keeps the bitmap it had, scaled. Before its first, it is a
  blank sheet.
- The longer side is clamped to `PdfRegion.MAX_SIDE` (4096). Past that the page is drawn enlarged
  and soft until R111-123's tiles.
- The rows in view render with `PdfPriority.Visible`; one row either side with `Nearby`. A row that
  leaves the composition cancels its request.
- Bitmaps go to `ImageBitmapCache`, the viewer's 256 MB LRU, keyed `"$path#pdf$page@$bucket"`, so
  the cache is bounded in bytes and `removeAllFor(path)` still drops them.

**A sheet is paper in both themes** (`--page`, `--page-shadow`): white, radius 2 dp, the mockup's
two shadows. Night reading is R111-110.

**"Page n of N"** is a glass label top-right, 16 dp in (`.pdf-position`): 12 sp semibold,
`textSecondary`, tabular figures, 4 / 10 dp in, radius 10 dp, `Theme.colors.glass`, a 1 dp border.
It shows and hides with the strip (`state.isUiVisible`).

**The strip marks the row in view.** All `across` thumbnails of the row are selected (the mockup's
`syncPdfPage`). When the first of them is not wholly in view, the strip brings it there, centred,
and it does this for every strip: a burst stepped past the strip's edge with PageDown used to leave
its selection out of sight. Each thumbnail says it is selected to a screen reader too.

**Pages across** is an icon button in the pill, after the size control and a divider, as
`#pdf-across` sits (`icons.across`: two pages side by side). It opens a popover titled
"Pages across" with a `SegmentedControl` 1–4. A change keeps the page in view. It is offered for a
PDF only. The fullscreen pill does not carry it; R111-110's presentation mode is the full-screen
reading.

**The position is remembered per file.** It is stored as the row in view's first page, how far into
that row the top edge is (a fraction of the row's height), `across`, and the page count, which
1.1.6's "Continue" needs to show progress.
- `WokaSettings.readingPositions: Map<String, ReadingPosition>`, keyed by absolute path as
  `watchRecords` is.
- Swept by a folder's unlink and restored by its undo.
- Written as `PlaybackResume` writes a film's: every 5 s while it changed, and when the file is
  left.
- Read when the file opens, before the first row is drawn, so it does not open at page 1 and jump.
  A stored page beyond the document (the file was replaced) opens at page 1.

**The worker's memory over a long document.**
- R111-003 measured hayro's growth: one render cache over 756 pages is 79 MB; the document reopened
  every 50 pages stays flat at 57–58 MB.
- `woka_pdf` does that itself. Every 50th render of a document parses its bytes again and puts the
  new `Pdf` in place, so `render.rs`'s existing `retain` drops every thread's cache bound to the old
  one.
- This needs no new message and no new read of the file: the bytes and the password are kept with
  the document. It is measured on the ISO spec and the numbers are written into this ticket.

**Rejected: the stage as a mode of `MediaViewerContent`.** Its gestures pan one picture inside a
fixed frame (`PanBounds`, `ViewerTransform`), and the stage needs none of them. Two layouts in one
composable would leave each half the other's dead code.

**Rejected: the zoom reckoned on the row in view.** Simpler, but the zoom jumps at every
landscape page.

## Steps

1. **Make room in `MediaViewerPlayer.kt`** (147 lines). Move its `if (media != null) { … } else
   WokaSpinner(…)` block, unchanged, into `BoxScope.MediaViewerPlayerStage(…)` in
   `MediaViewerPlayerStage.kt`. Build.
2. **The arithmetic, `feature/viewer/document/PageLayout.kt`** (pure, no Compose state):
   - `PAGE_GAP = 16.dp`, `DP_PER_POINT = 4f / 3f`;
   - `class PageRows(pages: List<PdfPageSize>, across: Int)`, with `rowCount`, `rowOf(page)`,
     `pagesIn(row)`, and `widestRowPt` / `tallestPagePt` (the document's one scale);
   - `nativeRow(density)`: `IntSize` of `widestRowPt` × `tallestPagePt` at Actual, in px;
   - `scrollContainer(stage, native, gapsPx)`: the stage less the gaps, its height at most
     `width * native.height / native.width`;
   - `pointScale(percent, density)`: px per point;
   - `renderBucket(scale, page)`: up to a quarter-octave, clamped to `MAX_SIDE`.
3. **Page bitmaps, `feature/viewer/document/PageBitmaps.kt`.**
   - `class PageBitmaps(documents: PdfDocumentCache)`;
   - `suspend fun render(file, page, scale, priority): ImageBitmap?`: open through the cache, render
     `PdfRegion.whole` at the bucket, convert with `PdfPixels.toImageBitmap()`, store under the
     key above;
   - `fun cached(file, page, scale): ImageBitmap?`;
   - anything but `Drawn` answers `null`, and the sheet stays blank.
   - Koin: `single { PageBitmaps(get()) }` in `PlatformModule`.
4. **The stage, `feature/viewer/document/`.**
   - **`DocumentStage.kt`:** opens the document for its page sizes and puts the stored position
     into the state, then draws one `DocumentScroll` per file (`key(file)`, so what is saved on
     leaving is that file's position).
   - **`DocumentScroll.kt`:**
     - holds a `LazyListState` per file, created at the stored position before the first row;
     - draws a `LazyColumn` of rows inside a horizontal scroll, the scrollbar and the label;
     - reports `state.containerSize` and `state.nativeSize` (Step 2).
   - **`DocumentView.kt`:** one composition's view for the effects; the row in view; Ctrl + wheel
     at `PointerEventPass.Initial`, consumed, with the cursor kept as the point to hold.
   - **`DocumentScrollEffects.kt`:**
     - writes `frameIndex` from `snapshotFlow` over the list, and scrolls to an outside
       `frameIndex`;
     - keeps the page in view across a new scale or a new number across;
     - scrolls a line on `lineEvent`, and draws the rows either side ahead with `Nearby`;
     - sets `state.pageStride = across` while composed, and 1 on dispose.
   - **`DocumentRow.kt`:** one row's sheets. Each sheet's `LaunchedEffect(page, bucket)` renders it
     with the priority above, keeping its last bitmap.
   - **`PagePositionLabel.kt`:** "Page n of N".
   - **`ReadingPositionEffect.kt`:** the 5 s save and the save on dispose, as `PlaybackResume`.
   - **`ViewerChrome`** gains `page = Color.White` and
     `pageShadow = Color.Black.copy(alpha = 0.28f)`.
5. **Wire it into the viewer.**
   - `MediaViewerPlayerStage`: a `MediaItem.Document` with its poster loaded draws `DocumentStage`
     where `MediaViewerContent` was. The toolbar is unchanged.
   - `StillLoadEffect`: for a `Document`, the frame is 0 whatever `frameIndex` is, and it returns
     after the preview, so no full decode.
   - `MediaViewerState`:
     - `pageStride` (1);
     - `pagesAcross` (1), set from the stored position on open;
     - `lineEvent` and `lineDirection`, shaped as `skipEvent` and `skipDirection`.
   - `MediaViewerPlayerModifier`: `onStepFrame` steps by `step * state.pageStride` from the row's
     first page.
   - `MediaViewerKeyHandler`: ↑/↓ raise `onScrollLine(dir)` where they do not step the volume.
     `DocumentStage` scrolls 40 dp on `lineEvent`.
6. **The strip follows the row.**
   - `FrameStrip` gains `selectedCount: Int = 1`: the frames `selectedIndex until selectedIndex +
     selectedCount` are selected.
   - It also gains a `LazyListState` that centres the first selected frame whenever it changes, as
     `syncPdfPage` does.
   - `MediaViewerPlayerFrames` passes the row's first page and `pagesAcross` for a `Document`.
7. **Pages across.**
   - `drawable/pages_across.svg` (the mockup's `icons.across`), `Icons.Static.PagesAcross`.
   - `feature/viewer/document/PagesAcrossButton.kt`: the button and its popover, as
     `HdrModeControl` / `HdrModeMenu` are built, with
     `SegmentedControl(listOf("1", "2", "3", "4"), …)` in its light default (the popover is the
     pill's surface, as `HdrModeMenu` is) and the title "Pages across".
   - `MediaViewerNormalControls` gains `pagesAcross: PagesAcrossControl? = null` (value, onChange).
     When it is not null, a divider and the button follow the size control.
   - `MediaViewerEffects` passes it for a `Document`, wired to `state.pagesAcross`.
8. **The remembered position.**
   - `core/data/ReadingPosition.kt`: `@Serializable data class ReadingPosition(page, offset,
     across, pages)` and `WokaSettings.withReadingPosition(path, position)`.
   - `WokaSettings.readingPositions`.
   - `withoutFolder` / `withFolderRestored` sweep and restore it beside `watchRecords`.
   - `PlaybackSettings.setReadingPosition(filePath, position)`, implemented in
     `PlaybackSettingsImpl`.
9. **The worker's memory.**
   - `natives/pdf/src/store.rs` keeps each document's bytes (shared, not copied) and password, and
     counts its renders.
   - `renew(doc)` parses them again and replaces the `Arc<Pdf>` on every 50th.
   - `render.rs` calls it after a render; its `retain` already drops the stale caches.
   - Rebuild `woka_pdf` for Linux and Windows as R111-101 does.
   - Measure resident memory over the ISO spec's 756 pages at 144 DPI, every 50 pages, with
     `tests/worker.rs`'s ignored `long_document_memory` (it reads `/proc`, so Linux only, and takes
     the file from `WOKA_PDF_LONG`).
   - Write the numbers below, beside R111-003's.

## Files

- `shared/src/jvmMain/kotlin/com/woka/`:
  - `feature/viewer/document/PageLayout.kt`, `PageBitmaps.kt`, `DocumentStage.kt`,
    `DocumentScroll.kt`, `DocumentView.kt`, `DocumentScrollEffects.kt`, `DocumentRow.kt`,
    `PagePositionLabel.kt`, `ReadingPositionEffect.kt` and `PagesAcrossButton.kt` (new)
  - `feature/viewer/shell/MediaViewerPlayer.kt` (edit), `MediaViewerPlayerStage.kt` (new)
  - `feature/viewer/shell/MediaViewerStillLoad.kt`, `MediaViewerState.kt`,
    `MediaViewerPlayerModifier.kt`, `MediaViewerKeyHandler.kt`, `MediaViewerPlayerFrames.kt`,
    `MediaViewerGlobalControls.kt`, `MediaViewerEffects.kt`, `MediaViewerLayoutWrapper.kt` and
    `MediaViewerScreen.kt` (edit): the across control travels to the pill
  - `core/data/PlaybackSettingsImpl.kt` and `app/di/PlatformModule.kt` (edit)
- `shared/src/commonMain/kotlin/com/woka/`:
  - `core/ui/components/frames/FrameStrip.kt` and `FrameThumbnail.kt` (edit)
  - `core/ui/theme/ViewerChrome.kt` and `core/ui/icons/Icons.kt` (edit),
    `composeResources/drawable/pages_across.svg` (new)
  - `core/data/ReadingPosition.kt` (new), `WokaSettings.kt`, `SettingsMutations.kt` and
    `SettingsRepository.kt` (edit)
- `natives/pdf/src/store.rs`, `render.rs` and `tests/worker.rs` (edit); `woka_pdf` binaries
  (rebuilt)
- `docs/conventions/layout.md` (edit): `viewer/document/`; `natives/pdf/README.md` (edit): the
  renewal and its numbers
- `jvmTest/.../support/PdfFixtures.kt` (edit): `long`
- Tests below.

**Over §4a's eight files**, as §4 allows: the scroll, the row in view, the strip's marking, the
label and the across button are one screen the author reads. Without the strip and the label the
scroll gives no position; without the button, `pdf-2` and `pdf-4` cannot be reached. The
remembered position is the stage's one write, with its one reader.

## Tests

- `unit/PageLayoutTest`:
  - 10 pages 3 across make 4 rows; page 7 is in row 2; row 3 holds page 10 alone;
  - a portrait A4 document in a 1200 × 800 stage at 1×:
    - one across, Fit is the page's height;
    - four across, Fit is the row's width;
    - Fill is always the row's width;
    - Actual is 794 px wide;
  - a landscape page among portrait ones does not change the scale;
  - `renderBucket` rounds up to a quarter-octave and never passes 4096 on a side.
- `unit/ReadingPositionTest`:
  - `withReadingPosition` writes one path and leaves the others;
  - `withoutFolder` sweeps the folder's positions and `withFolderRestored` brings them back;
  - an old `settings.json` with no `readingPositions` reads as empty.
- `integration/PageBitmapsTest`, against `FakePdfWorker`:
  - a page rendered once is a cache hit the second time, one `RENDER` in the log;
  - two scales in one bucket are one render;
  - `removeAllFor(path)` drops them;
  - `junk` answers `null`.
- `ui/PdfScrollUiTest`, on `ViewerHarness` with the real worker (skipped when it is not built),
  over `PdfFixtures.long` (new: 40 A4 pages, each with its number printed), the strip given as
  `PdfStillDecoder` reports it:
  - it opens reading "Page 1 of 40";
  - a wheel scroll moves the label past page 1, and the strip's selection with it;
  - `frameIndex` 29, as a click on strip entry 30 writes it, reads "Page 30 of 40" with page 30
    drawn (the strip's own click is `PdfViewerUiTest`'s);
  - PageDown moves one row;
  - at two across, two strip entries are selected;
  - a stored position opens at its page;
  - leaving the file stores it.
- `ui/PagesAcrossUiTest`, on `MediaViewerNormalControls` as `CanvasPillUiTest` mounts it:
  - the button is there with a `PagesAcrossControl` and absent without;
  - its popover, titled "Pages across", offers 1–4;
  - choosing 3 calls `onChange(3)` and closes it.
- `ui/FrameStripSelectionUiTest` (new): with `selectedCount = 2` two frames are selected; selecting
  frame 30 of 40 scrolls it into view.
- `natives/pdf/tests/worker.rs`:
  - 120 renders of one page answer the pixels of the first (a renewal changes nothing drawn);
  - `long_document_memory` is ignored by default and run by hand.
- `ui/PdfViewerUiTest`, `ui/CanvasPillUiTest`, `ui/ViewerPanModeUiTest`, `ui/FrameStripUiTest` and
  `ui/FrameStripMarkUiTest` unchanged and green.

## Done when

- A PDF opens as a scroll of pages at Fit, page 1 at the top.
  - The wheel scrolls. Ctrl + wheel zooms around the cursor. The pill's label reads `Fit · n%`, and
    Fill and Actual size a row as in `#viewer/report`.
  - The pill's Pages across button switches 1–4, keeping the page in view; `pdf-2` and `pdf-4`
    look as drawn.
  - The strip marks the row in view and follows it, and a click on it scrolls there.
  - "Page n of N" follows, top-right.
  - PageUp / PageDown move a row, ↑/↓ a line, ←/→ the file.
  - Closing and reopening the file returns to the same place and the same number across.
  - A 756-page document scrolls end to end with the worker's memory flat, measured and written
    below.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), `cargo test` green, the anti-FQN check clean, every file under 150 lines.
- The author, on Windows: the same, with the rebuilt `woka_pdf.exe`.
- The pdf-reader status row says **done**, with the date.

## Measured

`long_document_memory` on Linux x64, 2026-12-10: the ISO spec (`PDF32000_2008.pdf`, 756 pages) at
144 DPI, one request at a time, resident memory of the worker (four threads):

| page | renewed every 50 renders | never renewed |
|---|---|---|
| 0 (opened) | 34 MB | 34 MB |
| 50 | 111 MB | 91 MB |
| 150 | 113 MB | 98 MB |
| 300 | 112 MB | 103 MB |
| 500 | 113 MB | 110 MB |
| 700 | 113 MB | 128 MB |
| 756 | 113 MB | 140 MB |
| time | 12.7 s | 12.3 s |

Flat from page 50 on with the renewal; without it, still climbing at the end. The level is above
R111-003's 57–58 MB because that probe drew on one thread with one cache, while the worker keeps a
cache and a page buffer per thread and the allocator an arena per thread; the reparse at page 50
holds both documents for a moment, which is the step there.

## Checked

On Linux x64, 2026-12-10:

- The new tests, all green:

  | class | tests |
  |---|---|
  | `PageLayoutTest` | 7 |
  | `ReadingPositionTest` | 3 |
  | `PageBitmapsTest` | 4 |
  | `PdfScrollUiTest` | 4 |
  | `PagesAcrossUiTest` | 3 |
  | `FrameStripSelectionUiTest` | 2 |

  Beside them, `PdfViewerUiTest` 3, `FrameStripUiTest` 9 and `FrameStripMarkUiTest` 3.
- `./gradlew :shared:build`: 2081 tests, 19 skipped, 37 failed. Every failure is in a class that
  fails the same way on a clean copy in this container: `DeinterlaceTest`,
  `DoviConfigurationTest`, `FolderCopyCancelTest`, `FolderTempSweepTest`, `JxlStillDecoderTest`,
  `LibrarySearchTest`, `OwnStillDecodersTest`, `RenderTracksTest`, `SidebarTreeTest`,
  `ThumbnailCacheTest`, `ThumbnailPipelineTest`, `VideoFrameStepTest`, `VideoPlayerEngineTest`,
  `VideoRecipeTest`, `VideoSeekTest`, `VideoTransportTest`, `VideoCanvasHoldUiTest`,
  `MarkupTextFrameTest`. None is new.
- `cargo test --release`: 6 passed, 1 ignored (`long_document_memory`), 4 unit tests.
- The anti-FQN check is clean. The longest files are `MediaViewerScreen.kt` (150) and
  `MediaViewerKeyHandler.kt` (149).
- Screenshots from a throwaway test at 2 and 4 across: pages 9–10 and 9–20, "Page 9 of 40", the
  scrollbar, and the strip selecting the row.

Not checked, left for the author's run:

- the percentages the pill's label reads at Fit and Fill on a real window;
- that Ctrl + wheel keeps the point under the cursor in place;
- that dragging with the mouse scrolls once, not twice (the drag and the list's own scrolling).

The author, on Windows:

- the rebuilt `woka_pdf.exe`: `build.ps1` with MSVC, `dumpbin /dependents`, `cargo test`;
- the reader as in Done when, on a real window;
- from R111-119: the MSI offers `.pdf`, Explorer and a drop open the viewer, `.ai` unchanged;
- R111-003's checks.

## Checked on Windows (2026-12-11)

- Checked by the author: the ISO spec scrolls; Fit, two across, 150 %; the position is kept.
- **Fixed** (`7816f92`): the Pages across popover spread over the whole window; it is the mockup's
  `.chrome-popover`, 244 dp wide, 14 dp padding, 12 dp radius, a 13 sp title.
