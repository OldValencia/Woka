# R111-125 — Whole pages drawn one to one once the zoom rests

| | |
|---|---|
| **Order** | After R111-124, before R111-121 |
| **Depends on** | R111-120 (the page's whole bitmap, the prefetch), R111-124 (`settled`, `SETTLE_MS`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Once the scale has rested for 150 ms, draw each page in view whole at exactly the shown scale,
one bitmap pixel to one screen pixel, as R111-124 draws deep zoom's tiles.

**Why now.** Below the 4096 px clamp a page is drawn at R111-120's quarter-octave at or above the
shown scale. Compose then shrinks it by up to 16 % with a bilinear filter, at Fit as at any zoom. So
plain reading, the commonest case, shows text a little soft. R111-124 left this out of its scope, and
the author asked for it next (2026-12-10).

## Shape

**Two whole scales,** as for tiles:
- while the scale changes, R111-120's `renderBucket`;
- at rest, the shown scale itself, capped at the 4096 px clamp (`exactRenderScale`).

A file opens at rest, so at Fit the first render is already one to one. Scrolling does not change the
scale, and pages coming into view are drawn one to one. A zoom, a change of pages across or a resize
draws at the quarter-octave while it moves, then once more at rest.

**One to one means no scaling at all.**
- A page's sheet is `round(w × scale)` px wide; `PdfRegion.whole` asks `ceil(w × scale)`.
- Stretched over the sheet (`ContentScale.FillBounds`, today), a bitmap one pixel wider is still
  resampled, at 0.998, over the whole page.
- So the sheet draws its bitmap at the bitmap's own size times `scale / its scale`. At rest that is
  its own size: copied from the sheet's top-left, with the last pixel clipped. While moving it
  stretches as today.

**Tiles follow.** At rest, a page tiles only past the clamp: `scale` above what the whole bitmap
draws. Today a page between the clamp and its next quarter-octave tiles at rest as well, which is
redundant once the whole page is exact.

**The prefetch** of the rows beside the screen asks the same scale the rows will ask when they
arrive, so it is not wasted.

**Unchanged:** the worker, the cache (an exact scale is a key of its own; the byte budget evicts),
the carousel's and the grid's covers.

## Steps

1. **`PageLayout.kt`:**
   - `exactRenderScale(scale, page) = min(scale, cap)`, with `cap` the clamp `renderBucket` uses,
     now a private function shared by both;
   - `wholeScaleFor(scale, page, settled)`: `exactRenderScale` at rest, `renderBucket` otherwise;
   - `needsTiles(scale, page, settled)`: `tileScaleFor(scale, settled) > wholeScaleFor(scale, page,
     settled)`. While the scale moves this is R111-123's test unchanged.
2. **`DocumentView.kt`:** `DocumentView` gets `settled: Boolean`, which `DocumentScroll` passes as
   it passes it to the rows.
3. **`DocumentScrollEffects.kt`:** the prefetch asks `wholeScaleFor(view.scale, size, view.settled)`
   and is keyed on `view.settled` too.
4. **`DocumentRow.kt`:**
   - `DocumentPage` renders at `wholeScaleFor(scale, size, settled)`;
   - it keeps the bitmap with the scale it was drawn at (`PageBitmap(bitmap, scale)`);
   - it draws it in a `drawBehind`-style `Canvas` at `bitmap size × scale / its scale`, rounded,
     from the top-left, in place of `Image(ContentScale.FillBounds)`;
   - `needsTiles` gets `settled`.

## Files

- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/`: `PageLayout.kt`, `DocumentView.kt`,
  `DocumentScroll.kt`, `DocumentScrollEffects.kt`, `DocumentRow.kt` (edit)
- Tests: `jvmTest/ui/PdfPageSharpnessUiTest.kt` (new), `jvmTest/unit/PageLayoutTest.kt` (edit)

## Tests

- `unit/PageLayoutTest`:
  - at rest a whole page is drawn at the shown scale up to the clamp, and the quarter-octave while
    moving;
  - at rest an A4 page tiles past 4.86 px per point and not at 4.8. While moving it tiles from
    4.76.
- `ui/PdfPageSharpnessUiTest`, with the real worker (skipped when it is not built), over
  `PdfFixtures.dense` at Fit:
  - page 1 is cached at the shown scale itself;
  - a 64 × 64 patch at the stage's centre holds text and equals the bitmap's pixels within one
    level. Fails with `settled` forced off.
- `ui/PdfScrollUiTest`, `ui/PdfViewerUiTest`, `ui/PdfDeepZoomUiTest`, `ui/PdfTileSharpnessUiTest`
  and `integration/PageBitmapsTest` unchanged and green.

## Done when

- At rest, pages are drawn one to one at Fit and at any zoom under the clamp. Checked by the test,
  and by eye on the ISO spec at Fit against the build before this ticket.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The author, on Windows: reading the ISO spec at Fit, two across and at 150 %.
- The pdf-reader status row says **done**, with the date.
