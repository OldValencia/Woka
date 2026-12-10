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

**A PDF that cannot be drawn.** A junk file, a missing worker or a disabled file: the decoder
throws, and `MediaThumbnails.decoded` turns that into the fallback. The tile stays the bare tile
any undecodable still shows today, and the viewer shows nothing for it. A locked PDF looks the same
until R111-102 draws its lock.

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
   - `FolderCardUtils` subtitle "Document";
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
   - `ViewerThumbnails.sourceSize(item, frameIndex = 0)`, `MediaThumbnails.sourceSize` and
     `RealViewerThumbnails` take the frame.
   - `StillLoadEffect` passes `state.frameIndex`, so a landscape page in a portrait document is
     sized as itself.
7. **The tile crops from the top.**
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
  - `core/ui/components/FolderCardUtils.kt`, `FolderCoverChoice.kt`, `FolderCardPreview.kt` and
    `StillCoverImage.kt` (edit)
  - `feature/folder/FolderScreen.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/pdf/PdfDocumentCache.kt` (new)
  - `app/di/PlatformModule.kt` (edit)
  - `feature/viewer/image/PdfStillDecoder.kt` (new)
  - `feature/viewer/image/StillDecoders.kt`, `StillPreview.kt` and `StillColorProbe.kt` (edit)
  - `feature/viewer/shell/ViewerThumbnails.kt`, `MediaThumbnails.kt`, `MediaViewerStillLoad.kt`
    and `CarouselItem.kt` (edit)
  - `feature/viewer/NativeMediaViewer.kt` (edit)
  - `feature/viewer/shell/frames/FrameExportEntry.kt` (edit)
  - `feature/editor/engine/EditorEngineFactoryImpl.kt` (edit)
- `desktopApp/build.gradle.kts` (edit)
- `docs/launch.md` (edit)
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
- `ui/` on `ViewerHarness`: opening `PdfFixtures.plain` shows the frame strip with two entries;
  choosing the second sets `frameIndex` 1; Edit shows the editor notice.

## Done when

- A double-click on a PDF in the grid opens it.
  - Its tile is page 1 from the top.
  - The viewer shows page 1 and the strip lists every page; a strip entry shows its page.
  - ←/→ go to the next file.
  - Edit shows the notice.
  - A junk `.pdf` is a bare tile and no crash.
- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The author, on Windows:
  - the MSI offers Woka for `.pdf`;
  - Explorer and a dropped PDF open the viewer;
  - `.ai` is unchanged.
- The pdf-reader status row says **done**, with the date. The author's `already_done.md` (not in
  git) no longer lists PDF as excluded.
