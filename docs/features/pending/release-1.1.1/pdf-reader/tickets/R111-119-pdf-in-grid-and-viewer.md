# R111-119 — A PDF in the grid and the viewer

| | |
|---|---|
| **Order** | After R111-122, before R111-120 |
| **Depends on** | R111-122 (`core/pdf/`), R111-101 (`woka_pdf`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Make `.pdf` a kind of its own, `MediaKind.Document`, shown in the grid as page 1 cropped
from the top and in the viewer one page at a time, with the frame strip as the page strip.

**Why now.** R111-122 draws pages and nothing asks it to: this is the first ticket the author can
see. R111-120's scroll replaces the viewer's main area only; the kind, the tile, the page strip,
the opening paths and the page decoder written here stay.

## Shape

**A document is a kind, its pages travel the still path.** `MediaKind.Document` and
`MediaItem.Document` say what the file is (the umbrella, "The viewer"). For drawing, a page is a
frame of a still: `PdfStillDecoder` answers the `StillDecoder` contract (`frameSet` is the pages,
`nativeSize` and `frame` one page), so the thumbnail cache, the preview cache, the viewer's still
load and the frame strip work for a PDF unchanged. A PDF's pages are `FrameKind.Sequence` with no
durations: a strip with no clock, as a multi-page TIFF has today.

**Rejected: a document stage of its own now.** It would be R111-120's stage drawn twice, once
page by page and once as a scroll.

**Blocking over suspending.** `StillDecoder` is blocking, and every caller already runs it on
`ImageBitmapCache.ioDispatcher` (two threads). `PdfStillDecoder` bridges with `runBlocking`. A
request waiting for that dispatcher is still cancellable; a request already on it finishes in
milliseconds. Changing `StillDecoder` to `suspend` would touch eleven decoders for no gain here.

**Opened once per file.** `PdfDocumentCache` (`core/pdf/`) keeps up to eight `PdfDocument`s open,
keyed on path, size and modification time. It closes the least recently used, so the grid opening
a hundred covers costs eight handles, and an edited file opens again.

**Sizes.** A page's native size is its size in points at 2 px per point (144 DPI, as
`IllustratorStillDecoder`), clamped so its longer side is at most `PdfRegion.MAX_SIDE` (4096). A
preview is drawn at preview size directly, never at full size and then shrunk.

**Priorities.** The viewer's page is `PdfPriority.Visible`. The grid tile, the carousel and the
page strip are `PdfPriority.Cover`.

**Read-only.** Edit shows the editor notice ("Editing is not supported for this format"), as
`.ai` does, until R111-104. "Export frames" is not offered for a PDF; exporting pages belongs to
the tools.

**What the grid and the carousel say** (R111-002's `#library/documents`, `pdf.js`'s `mediaMeta` and
`carouselBadge`). The card's caption is `PDF · 24 pages · 2.4 MB`. It is `PDF · 2.4 MB` for a single
page or a file that cannot be read, as a single still shows no frame count. The carousel chip says
`PDF`.

**The tile says what its cover does not** (the author, 2026-12-10: "in the grid it reads as just a
picture"). A chip, top-left on the cover, always shown, not only on hover. It says what the
carousel's chip says of the same file (`chipFor` is the one source), with two differences below:
- `PDF` on every PDF tile: a page, a torn page, a locked one;
- an animation's format, as the carousel's chip names it: `GIF`, `WEBP` (the author chose to add
  GIF in this ticket; the carousel's `Animation` chip is the one source, so an animated WebP says
  `WEBP` too);
- a video's length, `0:32`: the result's length once it is edited, as the carousel reads it. No
  play glyph, unlike the carousel: the tile's play badge already says it plays;
- a burst's or a multi-page file's frame count beside a stack glyph (two pictures, the front one
  filled): a bare `12` on a grid of photographs does not say what it counts, where the carousel's
  bare count sits above the strip it counts;
- the last two the author added the same day ("the length and the bursts would be useful");
- nothing for a photograph, whose format changes nothing about it (in the caption on hover and in
  Info), or a track, whose cover is the music glyph;
- the carousel's `.media-chip` grown for a tile: 18 dp, 10 sp semibold, a 10 dp glyph, 6 dp in,
  the same scrim. Top-left, because the check circle has the top-right and the caption the bottom;
- one place for the format: the glyph in the middle has no label of its own (variant 1 of two the
  author was shown, 2026-12-10);
- the lock in a locked PDF's chip is R111-102's.

**A PDF that cannot be drawn** (a junk file, a missing worker, a disabled file). The decoder throws
and `MediaThumbnails.decoded` turns that into the fallback. The tile shows a torn page:
- a page torn across by a zigzag, its lower half askew, drawn in Phosphor's line (1.5 on a 24 grid,
  round caps) so it sits with Woka's icons; the tear says "this file is damaged" at a glance;
- drawn as the folder glyph is: 64 dp, half opacity, `textPrimary`;
- only once the decode has answered `null`, never while it runs;
- drawn in `#library/documents` as `Scan 2019.pdf` (2026-12-10, at the author's request; the tear
  the same day).

The viewer shows nothing for such a file: the mockup hides the picture for any PDF, and the app's
viewer does the same when there is no picture. A locked PDF also shows the torn page until R111-102
draws its lock.

## Steps

1. **Split `core/data/MediaKind.kt`** (138 lines, about to pass 150): move the extension sets and
   `ALL_SUPPORTED_MEDIA_EXTENSIONS` into `core/data/MediaExtensions.kt`, unchanged. Build.
2. **The kind.**
   - Add `Document` to `MediaKind` and `DOCUMENT_EXTENSIONS = setOf("pdf")`; add it to
     `ALL_SUPPORTED_MEDIA_EXTENSIONS` and `COIL_BLIND_EXTENSIONS`.
   - `File.mediaKind()` answers `Document` for it.
   - `File.isReadOnlyMedia` is also true for any `Document`.
   - Add `data class Document(file)` to `MediaItem` (`LocalMediaRepository.kt`), shaped as
     `Image`; `mediaItemOrNull` maps `Document` to it.
3. **Every branch on the kind** (the compiler lists the exhaustive ones):
   - `getFolderCardSubtitle`: `PDF`. `withFrameCount(subtitle, count, noun = "frames")`, and
     `FolderCardData` counts a `Document`'s pages (`countFrames`) and splices `pages`;
   - `CarouselChip`: `data object Pdf`, its text `PDF`, probed for a `MediaItem.Document`;
   - `FolderCoverChoice`: a `Document` is a cover candidate as an `Image` is;
   - `EditorEngineFactoryImpl.capability`: `Document` → `Unavailable`;
   - `FolderScreen` viewer list: `Image`, `Video` or `Document`;
   - `StillColorProbe`: a `Document` is `Sdr` without the FFmpeg probe;
   - `FrameExportEntry`: hidden for a `Document`.
4. **`core/pdf/PdfDocumentCache.kt`.**
   - `class PdfDocumentCache(engine: PdfEngine, capacity: Int = 8)`.
   - `suspend fun open(file: File, priority: PdfPriority): PdfOpen`, behind a `Mutex`.
   - The key is path, size and modification time. Insertion order is the LRU, and an evicted
     document is closed.
   - Only `Opened` is kept. `NeedsPassword` and `Failed` are answered, not cached.
   - Koin: `single { PdfDocumentCache(get()) }` in `PlatformModule`.
5. **`feature/viewer/image/PdfStillDecoder.kt`.**
   - `internal object PdfStillDecoder : StillDecoder, KoinComponent`, with the cache injected
     lazily, as in `HdrModeAccess`.
   - `frameSet`: N `Sequence` frames.
   - `nativeSize(file, frameIndex)`: the page at 2 px/pt, clamped to 4096.
   - `frame(file, frameIndex)`: renders that page with `Visible`, via `PdfPixels.toImageBitmap()`.
   - `fun preview(file, frameIndex, maxPx): ImageBitmap`: a scale fitting `maxPx`, with `Cover`.
   - Anything but `Opened` or `Drawn` throws `IllegalStateException`, with the `PdfFailure` named.
   - Route `"pdf" -> PdfStillDecoder` in `stillDecoderFor`, and add
     `is PdfStillDecoder -> decoder.preview(file, frameIndex, PREVIEW_MAX_PX)` to
     `StillPreview.decodeSmall`.
6. **A page's own size in the viewer.**
   - `ViewerThumbnails` gains `sourceSize(item, frameIndex)`, defaulting to the file's size, so
     the test fakes need no change; `RealViewerThumbnails` overrides it, and
     `MediaThumbnails.sourceSize` takes `frameIndex = 0`.
   - `StillLoadEffect` passes `state.frameIndex`, so a landscape page in a portrait document is
     sized as itself.
7. **The tile crops from the top, says when it cannot, and names its format.**
   - `drawable/file_torn.svg` (strokes, framed as `folder.svg` is); `Icons.Static.FileTorn`.
   - `StillCoverImage` gains `unreadable: (@Composable () -> Unit)? = null`, drawn only after
     `loadStillCover` answered `null`. `placeholder`, which also shows while decoding, is unchanged.
   - `FolderGlyph` moves to `TileGlyph.kt` as `TileGlyph(icon, tag, modifier)`. The folder keeps
     `FOLDER_GLYPH_TAG`; `FolderCardPreview` passes `TileGlyph(Icons.Static.FileTorn,
     PAGE_GLYPH_TAG)` for a `Document`.
   - The chip: `TileChip(TileChipLabel)` (new, `TILE_CHIP_TAG`); a label is a text and an
     optional glyph. `drawable/frames_stack.svg`, `Icons.Static.FramesStack`.
   - `expect suspend fun tileChipOf(file)` (new, `TileChipProbe.kt`); its `actual` maps the
     carousel's `chipFor` to a label: `Pdf`, `Animation`, `Frames` (with the stack), `Film` (its
     length, nothing when 0); `Music` and `None` to nothing.
   - `FolderCardData` gains `chip`, probed for a file that `mayHoldFrames`, a `Document` or a
     video, before its frames are counted (a video's are not). `FolderCardPreview` gains
     `chip: TileChipLabel? = null`, drawn top-start above the rest dimming; `FolderCardTile` and
     `FolderCardBody` pass `data.chip`.
   - `StillCoverImage` gains `alignment: Alignment = Alignment.Center`.
   - `FolderCardPreview` passes `Alignment.TopCenter` for a `Document`.
   - `CarouselItem`'s `Image` does the same for a `MediaItem.Document` (R111-002: "the tile and
     the carousel crop a page from its top").
8. **Opening.**
   - Add `Triple("application/pdf", "pdf", "PDF Document")` to `mediaAssociations` in
     `desktopApp/build.gradle.kts`.
   - Explorer, the CLI, a single drop and the in-app `.reg` follow `isMedia` and
     `ALL_SUPPORTED_MEDIA_EXTENSIONS` with no change.
   - `docs/launch.md`: "a supported media file" now includes a PDF.

## Files

- `shared/src/commonMain/kotlin/com/woka/`:
  - `core/data/MediaKind.kt` (edit)
  - `core/data/MediaExtensions.kt` (new)
  - `core/data/LocalMediaRepository.kt` (edit)
  - `core/ui/components/FolderCardUtils.kt`, `FolderCardData.kt`, `FolderCoverChoice.kt`,
    `FolderCardPreview.kt`, `FolderCardTile.kt`, `FolderCardBody.kt` and `StillCoverImage.kt`
    (edit), `TileGlyph.kt`, `TileChip.kt` and `TileChipProbe.kt` (new), and `jvmMain`'s
    `TileChipProbe.jvm.kt` (new)
  - `core/ui/icons/Icons.kt` (edit), `composeResources/drawable/file_torn.svg` and
    `frames_stack.svg` (new)
  - `feature/folder/FolderScreen.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/pdf/PdfDocumentCache.kt` (new)
  - `app/di/PlatformModule.kt` (edit)
  - `feature/viewer/image/PdfStillDecoder.kt` (new)
  - `feature/viewer/image/StillDecoders.kt`, `StillPreview.kt` and `StillColorProbe.kt` (edit)
  - `feature/viewer/shell/ViewerThumbnails.kt`, `MediaThumbnails.kt`, `MediaViewerStillLoad.kt`
    `CarouselItem.kt` and `CarouselChip.kt` (edit)
  - `feature/viewer/NativeMediaViewer.kt` (edit)
  - `feature/viewer/shell/frames/FrameExportEntry.kt` (edit)
  - `feature/editor/engine/EditorEngineFactoryImpl.kt` (edit)
- `desktopApp/build.gradle.kts` (edit)
- `docs/launch.md` (edit)
- `docs/mockups/design/woka/pdf.js` (edit): `Scan 2019.pdf`, the torn tile, a PDF's chip
- `docs/mockups/design/woka/library.js` and `library.css` (edit): `tileChip`, `.lib-chip`; `GIF`,
  a video's length, a burst's count
- `tickets/backlog.md` (edit): R111-102 draws the lock in the chip
- Tests below.

**Over §4a's eight files**, as §4 allows: the kind, the tile and the viewer are one thing the author
sees. A cut between them would show a PDF in the grid that does not open, or one that opens and has
no tile.

## Tests

- `unit/MediaKindTest`:
  - `pdf` (any case) is a `Document` and a `MediaItem.Document`;
  - it is media, read-only, drawn by Woka and in `ALL_SUPPORTED_MEDIA_EXTENSIONS`;
  - it is not frame-capable.
- `unit/ReadOnlyMediaEditNoticeTest`: `pdf` shows the notice.
- `integration/StillDecoderRoutingTest`:
  - `pdf` → `PdfStillDecoder`;
  - "every routed extension is listed" accepts `Image` or `Document`.
- `integration/PdfDocumentCacheTest`, against `FakePdfWorker` (`PdfTestEngines`):
  - two opens of one file are one `OPEN`;
  - the ninth file closes the least recently used;
  - an edited file opens again;
  - `NeedsPassword` is not kept.
- `integration/PdfStillDecoderTest`, against the real worker (skipped when it is not built), on
  `PdfFixtures.plain`:
  - two `Sequence` frames with no durations;
  - page 2's native size is 200 × 400;
  - page 1 is black left and white right;
  - a preview fits 400 px;
  - `junk` throws, and `MediaThumbnails.loadPreview` answers `null` for it.
- `integration/PdfDocumentCacheTest` needs `FakePdfWorker` to answer `PASSWORD` on an `open-locked`
  file.
- `ui/PdfTileUiTest`, on `FolderCardPreview` as `FolderCoverUiTest` does:
  - a junk `.pdf` tile shows the torn page (`PAGE_GLYPH_TAG`) once its decode answered;
  - `PdfFixtures.plain` shows none (skipped when the worker is not built).
- `ui/TileChipUiTest`, on `rememberFolderCardData` and `FolderCardPreview` as the grid wires them:
  - a PDF says `PDF`; `anim.gif` says `GIF`; `anim.webp` says `WEBP`;
  - `chapters.mkv` says its length; `burst.heic` says `5`;
  - `still.jpg` has no chip.
- `ui/CarouselBadgesUiTest` unchanged and green: the carousel's chips are the same source.
- `unit/WindowsFileAssociationsTest`: 154 formats, `pdf` among them.
- `ui/PdfViewerUiTest`, on `ViewerHarness`. The harness's thumbnails are fakes, so the strip is
  given as `PdfStillDecoder` reports a two-page file:
  - the strip has two entries;
  - choosing the second sets `frameIndex` 1;
  - `viewerEditAction` on a `Document` (the viewer's Edit, as `MediaViewerScreen` wires it, which
    the harness does not) raises the notice and opens no editor.

## Done when

- A double-click on a PDF in the grid opens it.
  - Its tile is page 1 from the top.
  - The viewer shows page 1 and the strip lists every page; a strip entry shows its page.
  - ←/→ go to the next file.
  - Edit shows the notice.
  - The caption reads `PDF · N pages · size`, and the carousel chip `PDF`.
  - A junk `.pdf` shows the torn page, and no crash.
  - Every PDF, animation, video and burst tile carries its chip, hovered or not; a photograph
    carries none.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The author, on Windows:
  - the MSI offers Woka for `.pdf`;
  - Explorer and a dropped PDF open the viewer;
  - `.ai` is unchanged.
- The pdf-reader status row says **done**, with the date. The author's `already_done.md` (not in
  git) no longer lists PDF as excluded.

## Checked on Windows (2026-12-11)

- Checked by the author against the handoff's list: the grid, the viewer, a drop from Explorer.
  The MSI's `.pdf` association is counted done without a run (the author: the extension goes the
  way the other formats' do).
- **A hang found and fixed** (`e86e272`): `PdfDocumentCache` guarded its map with a coroutine
  `Mutex`. On `ImageBitmapCache.ioDispatcher`'s two threads, `PdfStillDecoder` blocked one in
  `runBlocking` around `open` while the chip's `chipFor` suspended in `isProtected`; the `Mutex` handed
  its lock to a suspended chip with no thread to run on, and every PDF stopped drawing with nothing in
  the log. The map is now guarded by a plain monitor, with nothing suspending inside it.
  `PdfDocumentCacheDispatchTest` reproduced the hang before the fix and passes after it.
