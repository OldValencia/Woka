# R111-123 — Deep zoom draws tiles of the region in view

| | |
|---|---|
| **Order** | After R111-120, before R111-121 |
| **Depends on** | R111-120 (the stage, `PageBitmaps`, `renderBucket`), R111-122 (`PdfRegion`), R111-101 (`woka_pdf`), R111-003 (regions measured) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Past the 4096 px a page is drawn whole at, draw only the part of the page in view, in
512 × 512 tiles at the shown scale, over the whole page's bitmap until they land.

**Why now.** R111-120 clamps a page's longer side to 4096 px (`renderBucket`), so past that it is
enlarged and soft. On an A4 page that is past about 360 % of Actual at 100 % display scaling and
180 % at 200 %: a HiDPI screen reaches it at Fill with one page across. The umbrella promises "deep
zoom renders the visible region of a page, never the whole page at that scale" (`release-1.1.1.md`,
The viewer).

## Shape

**Nothing new on screen but sharpness.** No control, no indicator. A page past the clamp looks as
it would drawn whole at its scale.

**When a page tiles.** `renderBucket` rounds the scale up to a quarter-octave and caps it at the
worker's 4096 px a side. The unclamped bucket is the **tile scale**. A page tiles when its tile
scale is larger than its whole bucket, so a page never tiles at a scale its whole bitmap already
draws at. The tile scale is itself capped at the worker's `MAX_SCALE`, 64 px per point (4608 DPI);
past that, tiles are enlarged as the whole page is now.

**The tiles.** A page at tile scale `s` is a grid of 512 × 512 px tiles, the last column and row
narrower. Tile (c, r) is `PdfRegion(page, s, c·512, r·512, w, h)`, the same call as a whole page
(R111-122). R111-003 measured 2 ms a tile at 4× and 8× on a text page.
- **Which tiles.** Those the stage shows of the page. The region is the page's sheet intersected
  with the stage, taken from layout, so the inset, a centred row and a sideways scroll need no
  arithmetic of their own. A ring of one tile around it is asked at `Nearby`, so a short scroll
  finds them ready.
- **Order.** From the centre of the region out, at `Visible`; the worker's queue is first come,
  first served within a priority.
- **Leaving view.** A tile that leaves the region is cancelled. A request not yet sent is withdrawn,
  a sent one finishes and its answer is cached.
- **Drawing.** Over the whole page's bitmap, which stays as the underlay. A tile's edges on screen
  are its edges in tile pixels times `scale / s`, rounded. Two neighbours round the same shared
  edge, so they meet with no gap and no overlap.
- **A new tile scale** (every quarter-octave of zoom) drops the tiles shown; the underlay shows soft
  until the new ones land. Holding the old scale's tiles until then is not built.

**The cache.** Tiles go in `ImageBitmapCache`, the viewer's LRU bounded in bytes, keyed
`"$path#pdf$page@$s/$c,$r"`, so `removeAllFor(path)` drops them with the file. A tile is 1 MB. A
2560 × 1440 stage shows at most 6 × 4 of them, plus the ring; a 3840 × 2160 one 8 × 5. Both fit the
256 MB budget beside the whole pages.

**Seams.** On text and vector pages a tile equals the same area of a whole render to the pixel
(R111-003). On a grey scan at 6×, single pixel columns differed, 0.6 % of a tile (the image's
resampling phase). Step 1 measures the seams before anything is drawn. A seam is a line: the
differences gathered on the tiles' edges. The resampling phase is spread over the whole tile and is
not a seam. 512 stays if the differences on the edges are as rare as inside a tile and the
stitched page looks the same; otherwise the step stops and the numbers go to the author. The
first draft asked for at most 2 levels a channel. Measured, that bound fails on every scan without
a seam in sight, because a column of image pixels one screen pixel wider moves a grey or a black
edge by a whole pixel; see Measured.

**The worker renews by pages, not by renders.** R111-120 parses a document again every 50 renders,
because hayro's caches grow with every *page* drawn. Every tile is a render, so deep zoom would
reparse every two screens and drop each thread's cache: fonts, and a scan's decoded image, decoded
again. The count becomes the number of **different pages** drawn since the last renewal. The ISO
spec drawn end to end renews as before; one page zoomed and panned never renews.

## Steps

1. **Measure the seams** (`natives/pdf/tests/worker.rs`):
   - `pages_pdf(n, content)` replaces `one_page_pdf()`. Its callers ask for one page with today's
     content.
   - New fixture `image_page_pdf()`: one 200 × 100 pt page drawing a 16 × 16 DeviceGray image,
     uncompressed, with a gradient and a checker, over the whole page (`200 0 0 100 0 0 cm /Im0 Do`).
   - New test `tiles_stitch_to_the_whole_page`, on the vector page and the image page at scale 8
     (1600 × 800 px):
     - render the page whole;
     - render its 512 tiles, stitch them, compare;
     - assert vector equals to the pixel, image within 2 levels;
     - print the number of differing pixels and the largest difference.
   - New `#[ignore] tiles_stitch_on_a_scan`: the same over page 1 of `WOKA_PDF_SCAN` at 6×, cut to
     4096 px, printing the share of differing pixels on the tiles' edges and inside them. Run by
     hand on the corpus's scans. Write the results into this ticket.
2. **Renew by pages** (`natives/pdf/src/store.rs`, `render.rs`):
   - `Held.renders: u32` becomes `pages: PagesDrawn`, a struct in `store.rs` over a
     `HashSet<u32>` with `fn drawn(&mut self, page: u32) -> bool`: it inserts the page and answers
     true, clearing the set, when the set reaches `RENEW_EVERY`;
   - `rendered(doc, page)` renews when `drawn` answers true;
   - `render.rs` passes `region.page`;
   - the README's renewal paragraph and the module doc say pages.
   - Unit tests in `store.rs`, as `wire.rs` keeps its own: 120 draws of page 0 never answer true;
     pages 0–49 answer true at the 50th, and the count starts again.
   - `a_document_renewed_along_the_way_draws_the_same_pixels` draws page 0 of a 60-page `pages_pdf`
     first, the other 59 next, then page 0 again, and compares the two.
   - Rebuild `woka_pdf.exe` with the cross build and copy the Linux binary as R111-120 did.
3. **`PdfRegion.MAX_SCALE = 64f`** (`core/pdf/PdfValues.kt`), the worker's `MAX_SCALE`, beside
   `MAX_SIDE`.
4. **The tile scale** (`PageLayout.kt`):
   - `scaleBucket(scale)` is today's quarter-octave rounding;
   - `renderBucket` becomes `min(scaleBucket(scale), cap)`, unchanged in value;
   - `tileScale(scale) = min(scaleBucket(scale), PdfRegion.MAX_SCALE)`;
   - `needsTiles(scale, page) = tileScale(scale) > renderBucket(scale, page)`.
5. **The grid** (`PageTiles.kt`, new, pure):
   - `TILE_PX = 512`;
   - `data class Tile(val column: Int, val row: Int)`;
   - `tilesIn(region: Rect, page: PdfPageSize, s: Float, ring: Int): List<Tile>`: `region` is in
     tile px; the tiles it touches, widened by `ring` and clipped to the page, nearest the region's
     centre first;
   - `tileRegion(page: Int, size: PdfPageSize, s: Float, tile: Tile): PdfRegion`;
   - `tileOnScreen(tile, size, s, scale): IntRect`, edges rounded as in Shape;
   - `regionInTiles(sheet: Rect, stage: Size, ratio: Float): Rect`: the sheet's bounds in the stage
     cut to the stage, from the sheet's top-left, times the tile scale over the shown one.
6. **Tiles in `PageBitmaps`**:
   - `tile(file, page, s, tile, priority): ImageBitmap?` and `cachedTile(...)`, keyed as in Shape;
   - `render` and `tile` share one private draw over a `PdfRegion`, with the one retry on `Closed`.
7. **The layer** (`PageTileLayer.kt`, new):
   - `class StageViewport { var coordinates: LayoutCoordinates? }`;
   - `DocumentScroll` fills it from `onPlaced` on its box, which runs before the sheets inside are
     placed, so the first frame already has it, and passes it to `DocumentRow`;
   - `Modifier.tileWants(viewport, size, scale, onWants)` on the sheet: from its
     `onGloballyPositioned`, the sheet's bounds in the viewport (`localBoundingBoxOf`) through
     `regionInTiles` and `tilesIn` to `TileWants(s, visible, ring)`. `DocumentPage` keeps it in
     state, which an equal answer does not touch, so a scroll within a tile recomposes nothing.
   - `PageTileLayer(file, page, size, scale, wants, bitmaps)` keeps the shown tiles in a
     `mutableStateMapOf`. Its `LaunchedEffect` on the two lists cancels the jobs of tiles that
     left, drops them from the map, and starts the new ones from the cache or `bitmaps.tile` (the
     visible ones at `Visible`, the ring at `Nearby`).
   - A `Canvas` draws each tile with `drawImage(image, dstOffset, dstSize)` at `tileOnScreen`.
   - Keyed on `(file, page, s)`, so a new tile scale starts empty.
8. **`DocumentPage`** (`DocumentRow.kt`) adds `PageTileLayer` inside the sheet when
   `needsTiles(scale, size)`. The whole bitmap below it is unchanged.

## Files

- `natives/pdf/tests/worker.rs`, `natives/pdf/src/store.rs`, `natives/pdf/src/render.rs`,
  `natives/pdf/README.md` (edit)
- `desktopApp/appResources/windows-x64/woka_pdf.exe` (rebuilt)
- `shared/src/jvmMain/kotlin/com/woka/core/pdf/PdfValues.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/`:
  - `PageLayout.kt`, `PageBitmaps.kt`, `DocumentRow.kt`, `DocumentScroll.kt` (edit)
  - `PageTiles.kt`, `PageTileLayer.kt` (new)
- Tests: `jvmTest/unit/PageTilesTest.kt` and `jvmTest/ui/PdfDeepZoomUiTest.kt` (new),
  `jvmTest/unit/PageLayoutTest.kt` and `jvmTest/integration/PageBitmapsTest.kt` (edit)

Nine source files with the worker's, over §4a's eight. The worker's change is what makes tiles
usable rather than a separate outcome (§4): without it deep zoom reparses every two screens.

## Tests

- `unit/PageLayoutTest`:
  - `renderBucket` answers what it did;
  - an A4 page does not tile at 4.7 px/pt and tiles at 4.9;
  - `tileScale` stops at 64.
- `unit/PageTilesTest`:
  - a region inside one tile is that tile, and one across a corner is four;
  - the ring adds the neighbours and stops at the page's edge;
  - the order starts at the centre;
  - a region ending on a tile's edge does not take the next one, and an empty one wants nothing;
  - the last column and row are narrower, and their regions end at the page's edge;
  - for any two neighbours at a non-integer `scale / s`, one's right edge is the other's left;
  - `regionInTiles` cuts a sheet to the stage and scales it, and a sheet off the stage is empty.
- `integration/PageBitmapsTest`, on `FakePdfWorker`:
  - a tile is one `RENDER`, drawn at its region's width and height (the last column and row
    narrower; the fake answers the size asked, so left and top are `PageTilesTest`'s);
  - a second ask is a cache hit;
  - a tile and the whole page are different keys;
  - `removeAllFor(path)` drops tiles too.
- `ui/PdfDeepZoomUiTest`, on `ViewerHarness` with the real worker (skipped when it is not built),
  over `PdfFixtures.long` at one across:
  - at Fit, no tile of page 1 is cached;
  - at `SizeMode.Zoom(800)` the tile under the stage's centre is cached and one at the far corner
    of the page is not;
  - scrolling down a screen caches the tiles now under the centre.
- `natives/pdf/tests/worker.rs` and `store.rs`'s unit tests: steps 1 and 2.
- `ui/PdfScrollUiTest`, `ui/PdfViewerUiTest` and `integration/PageBitmapsTest`'s whole-page tests
  unchanged and green.

## Done when

- Past the clamp, a zoomed page is as sharp as a whole render at its scale. Scrolling and panning
  fill in tiles with no seam in text, vector or a scan. Checked by eye on the ISO spec and on a
  scan, with a screenshot of each in this ticket.
- Below the clamp nothing changes: no tile is asked.
- The ISO spec scrolled end to end at Fit still renews every 50 pages
  (`long_document_memory`, numbers unchanged within noise). A page panned at 800 % renews never.
- The seams measured in step 1 are written here.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), `cargo test` green, `cargo fmt --check` clean, the anti-FQN check clean, every file
  under 150 lines.
- The author, on Windows: the same, with the rebuilt `woka_pdf.exe`.
- The pdf-reader status row says **done**, with the date.

## Measured

Linux x64, 2026-12-10.

**Seams.** `tiles_stitch_to_the_whole_page`: the vector page and the image page (a 16 × 16 grey
image over the whole page) stitch to the whole render with 0 of 1 280 000 pixels different.

`tiles_stitch_on_a_scan`, page 1 at 6×, 3672 × 4096 px, 512 tiles:

| file | pixels different | most levels | on the tiles' edges | inside the tiles |
|---|---|---|---|---|
| `perf_images_scan_gray.pdf` | 71 964 | 232 | 1.87 % | 0.47 % |
| `perf_images_scan_bilevel.pdf` | 6 944 | 255 | 0.18 % | 0.05 % |
| `perf_images_jpeg_large.pdf` | 252 811 | 29 | 0.80 % | 1.69 % |
| `perf_codecs_jbig2.pdf` | 7 147 | 255 | 0.25 % | 0.05 % |
| `perf_codecs_ccitt.pdf` | 6 848 | 255 | 0.13 % | 0.04 % |

The differences are spread over every tile, not gathered on its edges. A seam would be a line, close
to 100 % of the pixels on an edge. A tile is not a whole pixel shifted either: on the
black-and-white scan, no shift of ±1 px brings a tile closer to the whole render. On the grey scan, single columns of the image's pixels
come out one screen pixel wider or narrower than in the whole render; on the black-and-white ones,
a block's edge moves by one pixel. The edges carry 2–4 times the share inside a tile on four of the
five, still under 2 %, and less than inside on the JPEG. Crops around an edge, whole and tiled side
by side, show no difference to the eye. 512 stays. The first draft's bound of 2 levels does not
hold on scans, and nothing on screen shows it.

**The worker, renewing by pages.** `long_document_memory` over the ISO spec, 756 pages at 144 DPI:

| page | 0 | 50 | 150 | 300 | 500 | 700 | 756 | time |
|---|---|---|---|---|---|---|---|---|
| resident | 34 MB | 101 MB | 107 MB | 108 MB | 109 MB | 107 MB | 96 MB | 10.9 s |

Flat as with R111-120's every 50 renders (110–113 MB), because each page there was one render.

**On screen.** At 1600 %, the stage in the test harness with a page drawn whole at its 4096 px
(left) and with tiles (right), the ISO spec's page 21 and the grey scan:

![Text at 1600 %, whole and tiled](../assets/r111-123-text-1600.png)

![A scan at 1600 %, whole and tiled](../assets/r111-123-scan-1600.png)

At 400 % on a screen at 100 % (5.3 px per point against the whole page's 4.86) the two look alike.
At 1600 % the whole page is enlarged 4.4 times and is plainly soft; the levels between were not
looked at.

## Checked

On Linux x64, 2026-12-10:

- The new and changed tests, all green: `PageTilesTest` 8, `PageLayoutTest` 8, `PageBitmapsTest` 6,
  `PdfDeepZoomUiTest` 3; beside them `PdfScrollUiTest` 4 and `PdfViewerUiTest` 3. With the tile
  layer switched off, `PdfDeepZoomUiTest`'s two zoomed tests fail, so they test the layer.
- `cargo test --release`: 6 unit tests (2 new in `store.rs`) and 7 of the worker's passed, 2
  ignored (`long_document_memory`, `tiles_stitch_on_a_scan`). `cargo fmt --check` clean.
- `./gradlew :shared:build`: 2104 tests, 19 skipped, 36 failed, all in the classes that fail the
  same way on a clean copy in this container (R111-120's Checked; `VideoCanvasHoldUiTest` passed
  this time). None is new.
- The anti-FQN check is clean; the longest file touched is `PdfDeepZoomUiTest.kt` at 147 lines.
- `woka_pdf.exe` rebuilt with the cross build; it imports only system DLLs.

Not checked, left for the author's run:

- deep zoom on a real window: Ctrl + wheel past the clamp, a pan with the mouse, a quick scroll;
- how long the soft underlay shows at each new tile scale.

The author, on Windows: `build.ps1` with MSVC, `dumpbin /dependents` and `cargo test` for the
rebuilt `woka_pdf.exe`, then the same zoom on the ISO spec and on a scan.

## Checked on Windows (2026-12-11)

- Checked by the author: a wheel zoom deep into the ISO spec and a scan.
