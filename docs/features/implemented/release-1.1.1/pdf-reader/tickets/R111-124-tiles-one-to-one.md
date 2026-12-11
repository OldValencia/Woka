# R111-124 — Deep zoom's tiles drawn one to one once the zoom rests

| | |
|---|---|
| **Order** | After R111-123, before R111-121 |
| **Depends on** | R111-123 (the tiles, `PageTileLayer`, `TileWants`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Once the zoom has rested for 150 ms, draw the tiles in view at exactly the shown scale, one
tile pixel to one screen pixel. Keep the previous scale's tiles on screen until the new ones cover
the view.

**Why now.** R111-123 draws tiles at the quarter-octave at or above the shown scale. Compose then
shrinks them by up to 16 % with a bilinear filter: text comes out a little soft, and each tile is
filtered alone, so on a flat grey its edge could show. Each new tile scale also drops the tiles on
screen, and the soft whole page shows for the 20–50 ms the new ones take. The author asked for the
best tiles possible (2026-12-10). An overlap between tiles was weighed and dropped: a scan's tiles
differ from its whole render by single pixels spread over the tile, not along its edges (R111-123,
Measured), and moving a tile's origin moves those pixels, it does not remove them.

## Shape

**Two tile scales.**
- While the scale changes: R111-123's `tileScale`, the quarter-octave, so a wheel zoom renders at
  most every ~19 %.
- Once it has rested for `SETTLE_MS` = 150: the shown scale itself, capped at the worker's 64 px per
  point (`exactTileScale`). A tile's bitmap is then as large as its place on screen, at a whole-pixel
  offset, and is copied without filtering.
- A file opens at rest, so opening costs no extra pass. A change of pages across or of the window's
  size is a change of scale like a zoom.

**The pass at rest** draws the tiles in view and their ring once more: 30 to 54 tiles at ~2 ms on four
threads, 15–30 ms. It is asked at the priorities R111-123 gives.

**While the new tiles load,** the previous scale's tiles stay, each placed by its own scale's ratio,
under the new ones and over the whole page. They go once every tile in view at the new scale has
landed, or with the sheet. One previous set is kept, never more: during a long wheel zoom the
newest set that showed anything stays, and the empty ones between are skipped.

**Unchanged:**
- the worker;
- the cache: tiles of an exact scale are keys of their own (`"@$s/…"`), and the byte budget evicts
  them as it does every bitmap;
- whole pages, still drawn at R111-120's quarter-octave. Drawing those one to one at rest is the same
  idea below the 4096 px clamp; it is not in this ticket.

## Steps

1. **`PageLayout.kt`:**
   - `exactTileScale(scale) = min(scale, PdfRegion.MAX_SCALE)`;
   - `tileScaleFor(scale, settled: Boolean)`: `exactTileScale` at rest, `tileScale` otherwise.
2. **`TileSets.kt`** (new), the layer's state outside Compose so it is unit-tested:
   - `class TileSet(val s: Float)` with `shown = mutableStateMapOf<Tile, ImageBitmap>()`;
   - `class TileSets`, holding `front: TileSet` and `back: TileSet?`:
     - `aim(s)`: when `s` is not the front's, the front becomes the back if it shows any tile, and
       a new front starts empty; answers whether the front changed;
     - `covered(visible)`: drops the back once every tile of `visible` is in the front.
3. **`PageTileLayer.kt`:**
   - `class SheetPlace` keeps where the sheet last was on the stage (`sheet: Rect?`, `stage: Size`)
     and answers `wants(size, scale, s)`. The scale comes to rest with the sheet standing still, and
     then no move reports it, so the new tile scale is reckoned from the place kept;
   - `tileWants(viewport, place, size, scale, s, onWants)` takes `s` from its caller instead of
     reckoning it, and fills `place`;
   - `PageTileLayer` keeps one `TileSets` per `(file, page)`. Its `LaunchedEffect(wants)` calls
     `aim(wants.s)`; when the front changed, it cancels every job. Then it fills the front as
     R111-123 does, and calls `covered(wants.visible)` after each landing.
   - The `Canvas` draws the back's tiles first, each by `tileOnScreen` at the back's own `s`, then
     the front's.
4. **`DocumentScroll.kt`:**
   - `SETTLE_MS = 150L`;
   - `var settledScale by remember(file) { mutableStateOf(scale) }`;
   - `LaunchedEffect(scale) { delay(SETTLE_MS); settledScale = scale }`;
   - passes `settled = settledScale == scale` to `DocumentRow`.
5. **`DocumentRow.kt`:** `DocumentPage` gets `settled` and hands `tileScaleFor(scale, settled)` to
   `tileWants`. A `LaunchedEffect(tiled, s)` asks `place.wants` for the new tile scale.
6. **`PdfFixtures.dense`** (test support): one A4 page of 12 pt Helvetica lines from top to bottom,
   so any tile in view has text in it.

## Files

- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/`:
  - `PageLayout.kt`, `PageTileLayer.kt`, `DocumentScroll.kt`, `DocumentRow.kt` (edit)
  - `TileSets.kt` (new)
- Tests:
  - `jvmTest/unit/TileSetsTest.kt` and `jvmTest/ui/PdfTileSharpnessUiTest.kt` (new)
  - `jvmTest/unit/PageLayoutTest.kt`, `jvmTest/ui/PdfDeepZoomUiTest.kt` and
    `jvmTest/support/PdfFixtures.kt` (edit)

## Tests

- `unit/PageLayoutTest`: at rest, a tile's scale is the shown scale, capped at 64. While the zoom
  moves, it is the quarter-octave.
- `unit/TileSetsTest`:
  - aiming at a new scale puts the shown tiles behind and starts an empty front;
  - an empty front aimed again does not push out the back;
  - the same scale changes nothing;
  - the back goes once every visible tile is in the front, and not before.
- `ui/PdfTileSharpnessUiTest`, with the real worker (skipped when it is not built), over
  `PdfFixtures.dense` at 800 %, once at rest:
  - the tile under the stage's centre is cached at the shown scale itself;
  - its bitmap is as large as its place on screen;
  - a 64 × 64 patch of the stage at that tile's centre holds text and equals the tile's own
    pixels within one level.
- `ui/PdfDeepZoomUiTest` looks for its tiles at the scale at rest.
- `ui/PdfScrollUiTest`, `ui/PdfViewerUiTest` and `integration/PageBitmapsTest` unchanged and green.

## Done when

- At rest, deep zoom's tiles are drawn one to one: the test above, and by eye on the ISO spec at
  800 % against R111-123's screenshot.
- A wheel zoom past the clamp never shows the soft whole page where tiles were showing.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The author, on Windows: a wheel zoom on the ISO spec and on a scan, at rest and while it moves.
- The pdf-reader status row says **done**, with the date.

## Checked

On Linux x64, 2026-12-10:

- The new and changed tests, all green: `TileSetsTest` 4, `PageLayoutTest` 9, `PageTilesTest` 8,
  `PdfTileSharpnessUiTest` 1, `PdfDeepZoomUiTest` 3.
- `PdfTileSharpnessUiTest` on the dense page at 800 %: the tile in the middle is drawn at the shown
  scale, its bitmap is as large as its place, and the stage's 64 × 64 patch equals its pixels
  within one level, with text in the patch. With `settled` forced off, the test fails.
- By eye, the ISO spec's page 21 at 800 % at rest; then, two frames after a step to 900 % with the
  test clock held, the heading is still sharp: the last scale's tiles are on screen, not the soft
  whole page. That frame also shows the page not yet moved to the zoom's anchor, which the next
  frame does (R111-120's anchor, which its Checked leaves to the author).
- `./gradlew :shared:build`: 2110 tests, 19 skipped, 36 failed, all in the classes that fail the
  same way on a clean copy in this container (R111-120's Checked). None is new.
- The anti-FQN check is clean; the longest file touched is `PdfDeepZoomUiTest.kt` at 148 lines.

Not checked, left for the author's run: a wheel zoom on a real window, at rest and while it moves,
and whether the zoom's first frame jumps before it reaches its anchor.

## Checked on Windows (2026-12-11)

- Checked by the author: a wheel zoom at rest and while it moves.
