# R111-110 — Copy a page

| | |
|---|---|
| **Order** | First of the viewer's extras: 110 → 132 → 133 |
| **Depends on** | R111-129 (the selection, its menu, Ctrl+C on a selection), R111-122 (rendering through the cache) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Copy a PDF's page as a picture: Ctrl+C with nothing selected, or Copy page in a page's
right-click menu, as `#viewer/pdf-page-menu` and `#viewer/pdf-select` draw it.

**Why now.** Today Ctrl+C on a PDF with nothing selected copies the `.pdf` file itself, which
pastes into a chat or a document as an attachment, not as the page the reader is looking at. A
photo in the viewer copies its picture; a page should too (the author, 2026-12-10).

## Shape

The author's answers, 2026-12-11 (`release-1.1.1.md`, Decisions):

- **Ctrl+C with nothing selected** copies the page in the position label (`state.frameIndex`). With
  a selection it copies the text, as now. A locked PDF has no pages yet: Ctrl+C copies the file, as
  now. The grid still copies the file.
- **A right click on a page with no selection on it** opens a menu (`.context-menu`) at the pointer
  with one row, "Copy page", key "Ctrl+C". It copies **the page clicked**, which may not be the one
  in the position label when 2–4 pages are across.
- **The selection's menu** gains a divider and "Copy page" with no key (Ctrl+C there copies the
  text). It copies the page the selection is on.
- **What goes on the clipboard** is what a photo's copy puts there (`ImageOnClipboard`): the picture
  (`imageFlavor`) and a PNG of it (`javaFileListFlavor`), so a chat pastes the picture and Explorer
  pastes a file. The PNG is named `<file name without .pdf> – page <n>.png`, in a
  `ClipboardCopies` folder.
- **Resolution.** 150 DPI, the default of pages → images (Decisions, 2026-12-10): A4 is
  1240 × 1754. A page whose longer side would pass `PdfRegion.MAX_SIDE` is drawn at the scale that
  makes it 4096 px, as `PdfStillDecoder` caps it.
- **Feedback.** None when it works, as for a photo. When it fails, the status banner says "The page
  could not be copied." (`EditorNoticeStatus`, as `copyMedia` reports a photo).

## Steps

1. **`core/utils/ImageClipboard.jvm.kt`:** `ImageOnClipboard` goes from `private` to `internal`,
   so a page is handed over the way a photo is.
2. **`feature/viewer/document/PageCopy.kt`** (new):
   - `const val COPY_DPI = 150`;
   - `internal suspend fun pageOnClipboard(documents: PdfDocumentCache, file: File, page: Int): Transferable?`
     opens the file through the cache (`PdfPriority.Visible`), takes page [page]'s size, renders
     `PdfRegion.whole(page, size, scale)` with `scale = min(COPY_DPI / 72f, (MAX_SIDE - 0.5f) / longer side)`.
     A `PdfFailure.Closed` answer is rendered again once, as `PageBitmaps.bitmap` does. The pixels
     go through `toImageBitmap().toAwtImage()`, and the PNG is written with `ImageIO` into
     `ClipboardCopies.newDirectory()`. Null for a file that does not open or a page that does not
     draw; the folder is deleted then. On `Dispatchers.IO`. It never touches the system clipboard,
     like `drawnImageOf`, so a test can read what it hands over;
   - `internal fun copyPage(documents, file, page)` launches on the viewer's scope: on success it puts
     the `Transferable` on the system clipboard and calls `ClipboardCopies.keep(png)`; on null it
     shows "The page could not be copied.".
3. **`feature/viewer/shell/MediaViewerState.kt`:** `val pageCopy = ViewerEvent()`, raised by
   Ctrl+C with nothing selected on a PDF's pages.
   **`feature/viewer/shell/DocumentKeys.kt`:** `ctrl && event.key == Key.C && selected == null &&
   state.findable -> state.pageCopy.raise()`, after the selection's own Ctrl+C. `findable` is false
   for a locked PDF, so its Ctrl+C still falls through to the viewer's copy of the file.
4. **`feature/viewer/document/DocumentSelection.kt`:**
   - `DocumentSelection` gains `var pageMenu by mutableStateOf<PageMenuAt?>(null)`, with
     `data class PageMenuAt(val page: Int, val at: Offset)`. `clear()` leaves it alone; opening
     either menu closes the other;
   - `PageMarks` gains `val onCopyPage: (Int) -> Unit`.
5. **`feature/viewer/document/SelectText.kt`:** a secondary press on a page whose sheet holds the
   selection opens the selection's menu, as now; on any other page it sets
   `selection.pageMenu = PageMenuAt(page, down.position)` and consumes the press.
6. **`feature/viewer/document/SelectionMenu.kt`:**
   - `SelectionMenu` gains `onCopyPage`: a divider, then `MenuRow("Copy page", key = null)`;
     `MenuRow` takes a nullable key and draws no trailing text for null;
   - `PageMenu(at, onCopyPage, onDismiss)` (new): `ContextMenuPopup` with "Copy page" / "Ctrl+C",
     tag `pdf-page-menu`;
   - `PageMenuOn(page, marks)` (new), drawn by `DocumentRow` beside `SelectionMenuOn`.
7. **`feature/viewer/document/SelectionEffects.kt`:** `rememberPageMarks` takes the
   `PdfDocumentCache` and sets `onCopyPage = { copyPage(documents, file, it) }`. A new
   `LaunchedEffect(marks, state.pageCopy.seq)` (skipping `seq == 0`) calls
   `marks.onCopyPage(state.frameIndex)`. **`DocumentStage.kt`** passes `dependencies.documents`.

## Files

- `shared/src/jvmMain/kotlin/com/woka/`:
  - `core/utils/ImageClipboard.jvm.kt` (edit);
  - `feature/viewer/shell/`: `MediaViewerState.kt`, `DocumentKeys.kt` (edit);
  - `feature/viewer/document/`: `PageCopy.kt` (new); `DocumentSelection.kt`, `SelectText.kt`,
    `SelectionMenu.kt`, `SelectionEffects.kt`, `DocumentRow.kt`, `DocumentStage.kt` (edit)
- Tests: `jvmTest/integration/PdfPageCopyTest.kt` (new), `jvmTest/ui/PdfPageMenuUiTest.kt` (new)

Eleven files, over §4a's eight: the key, the menu and the copy are one behaviour, and each of
them alone puts nothing new on the author's clipboard (§4).

## Tests

- **`integration/PdfPageCopyTest`** (the real worker, skipped where it is not built):
  - `pageOnClipboard` on `PdfFixtures.words` page 0 offers `imageFlavor` and `javaFileListFlavor`;
    the image is the page at 150 DPI (its size from the fixture's points × 150 / 72, rounded up, as `PdfRegion.whole` rounds); the
    PNG reads back with `ImageIO` at the same size and is named `words – page 1.png`;
  - a page of 2000 × 3000 pt comes back 4096 px on its longer side;
  - a protected file (`PdfFixtures.locked`) gives null and leaves no folder behind.
- **`ui/PdfPageMenuUiTest`** (the real worker):
  - a right click on page 1 with nothing selected opens `pdf-page-menu` with "Copy page" and
    "Ctrl+C"; Esc or a click elsewhere closes it;
  - a right click on a selection opens the selection's menu, which now ends with "Copy page";
  - Ctrl+C with nothing selected raises `state.pageCopy` (its `seq` goes up by one); with a
    selection it does not.

## Done when

- The tests above green, and `./gradlew.bat :shared:build` green. The anti-FQN check is clean, and
  every file is under 150 lines.
- Both menus checked by eye against `#viewer/pdf-page-menu` and `#viewer/pdf-select`.
- The author, on Windows: Ctrl+C on a page pasted into a chat and into Explorer; Copy page from the
  menu with two pages across copies the page clicked.
- The pdf-reader status row says **done**, with the date.

## Checked

- **Departures from the steps.**
  - `copyPage` runs on a scope of its own for the app's lifetime, as `copyMedia` does, not on the
    viewer's: a click on Copy page closes the menu first, and a copy started in the menu's scope
    would be cancelled with it.
  - The Ctrl+C rule is `!state.typing && state.findable`, not `selected == null`: `selected` is
    already null while find's field has the keys, and Ctrl+C there must stay the field's.
  - `pageCopy` is followed by an effect that skips the count it starts at, so opening a file does
    not copy its page.
  - The protected-file test checks only the null: nothing is written before the page draws.
- **Tests:** `PdfPageCopyTest` 3, `PdfPageMenuUiTest` 3, and `PdfSelectUiTest`'s 6 unchanged, green
  on Windows through the real worker.

## Checked on Windows (2026-12-11)

- Checked by the author: Ctrl+C on a page pasted into a chat and into Explorer, Copy page from the
  menu with two pages across, Ctrl+C in find's field.
