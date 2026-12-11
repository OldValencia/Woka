# R111-102 — A protected PDF asks for its password

| | |
|---|---|
| **Order** | After R111-121, before R111-127 |
| **Depends on** | R111-122 (`PdfOpen.NeedsPassword`, the password in `OPEN`), R111-120 (the document stage) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** A PDF that needs a password shows the form drawn in `#viewer/tax` in the viewer's place.
The right password opens it, and a wrong one says so, as in `#viewer/pdf-wrong`.

**Why now.** Today a protected PDF never opens. Its poster never decodes, so the viewer shows a
spinner forever, and nothing asks for the password. The engine already takes one (R111-122); only
the viewer is missing.

**Re-cut from the backlog block** (2026-12-11, `tickets.md` §4a). The block "Passwords and owner
restrictions" held three things the author sees separately, and together they are about twenty
files:
- the password in the viewer: this ticket;
- the lock on a protected PDF's tile and chip: R111-127;
- the notice of owner restrictions, which needs the worker to read the permission bits that hayro
  keeps private (R111-003): R111-128.

Each is complete on its own. Until R111-127 lands, a protected PDF's tile shows the torn page.

## Shape

**The form** (`pdf-viewer.js` `lockHtml`, `pdf.css` `.pdf-lock`), centred on the stage:
- a card 340 dp wide, radius 14, `surfaceElevated` with a 1 dp `border`;
- a 48 dp `accentSoft` circle with a 24 dp lock in `accent`;
- the title `“<name>” is protected` (15 sp, semibold), then "Enter its password to open it."
  (13 sp, `textSecondary`);
- a password field 36 dp high, radius 8, on `background`, its placeholder "Password";
- **Open**, the primary button, disabled while the field is empty.

The field has focus when the form appears, and Enter opens the document as Open does. While the field
has focus, the viewer's own keys do not act, so typing a password moves nothing.

**A wrong password** draws the field's border in `danger` and shows "Incorrect password. Try again."
under it (12 sp, `danger`). The typed text stays, so it can be corrected. The next change to
the field clears the error.

**While the form is up** the pill shows no size control and no Pages across: there is nothing to
size, as in the mockup (`.size-part` hidden). The strip shows no pages. The toolbar, the carousel and
the close button stay, so the user can go to another file.

**A PDF does not wait for its poster.** The viewer holds back its stage until the still's poster
decodes, and a protected PDF's never does. A document gets a blank poster at once, and its stage
draws its own states:
- pages while opening: nothing, as today;
- a protected file: the form;
- a file that does not open at all: nothing. It is no longer a spinner that never ends.

**The password is kept until Woka closes,** in memory only, per file: path, size and modification
time, as `PdfDocumentCache` keys a document.
- The file opens again without asking: from the carousel, after another file, after the viewer is
  closed.
- An edited or replaced file asks again.
- The password is never written: not to the settings, the log or the disk.

**Nothing drawn from a protected file is written to disk.** The previews of its pages (the poster,
the strip, the carousel) go through `StillPreview`, which writes a 400 px copy to the disk cache.
For a file opened by a password it keeps the copy in memory and does not write it. Otherwise the
pages of a protected file would stay readable in the cache folder after Woka closed. The page
bitmaps of the stage are in memory already.

**Once opened**, the file reads as any PDF does: the stage, the strip, the reading position (the
page and pages across, as R111-120 stores them; no content). The poster and the strip decode again
because the file is invalidated (`MediaInvalidation`), as a save makes them.

## Steps

1. **`core/pdf/PdfDocumentCache.kt`:**
   - a `passwords: ConcurrentHashMap<Key, String>`;
   - `open(file, priority)` passes the file's kept password to `engine.open`;
   - `suspend fun unlock(file: File, password: String): PdfOpen`. It calls
     `engine.open(source, password)`. On `Opened` it keeps the password, keeps the document as an
     entry, and returns it. Otherwise it keeps nothing;
   - `fun unlocked(file: File): Boolean`, whether a password is kept for the file as it is now.
2. **`feature/viewer/image/PdfStillDecoder.kt`:** `fun unlocked(file)` asks the cache.
   **`StillPreview.kt`:** `build` writes the disk copy only when the file is not a PDF opened by a
   password (`decoder !is PdfStillDecoder || !decoder.unlocked(file)`).
3. **`feature/viewer/document/PageBitmaps.kt`:**
   - `suspend fun opening(file): DocumentOpening`, a sealed answer: `Pages(sizes)`, `Locked` or
     `Unreadable`. `pages(file)` stays, built on it;
   - `suspend fun unlock(file, password): Boolean`.
4. **`feature/viewer/shell/MediaViewerState.kt`:** `var documentLocked by mutableStateOf(false)`.
   **`MediaViewerScreen.kt`:** `showSizeControl` is false and `pagesAcross` is null while
   `state.documentLocked`.
5. **`feature/viewer/shell/ViewerMedia.kt`:** `rememberViewerMedia` takes `document: Boolean`. With
   no poster, a document is `ViewerMedia.Still(NO_COVER)`, not null. **`MediaViewerScreen.kt`**
   passes `activeItem is MediaItem.Document`.
6. **`core/ui/icons/Icons.kt`**, `composeResources/drawable/lock.svg` (new): `Icons.Static.Lock`, a
   padlock in Phosphor's line as `file_torn.svg` is. R111-127 draws it on the tile too.
7. **`feature/viewer/document/DocumentLock.kt`** (new): `DocumentLock(name, wrong, onOpen,
   onEdit)`, the form above, tagged `pdf-lock`, `pdf-password`, `pdf-open` and `pdf-lock-error`.
8. **`feature/viewer/document/DocumentStage.kt`:**
   - the stage reads `opening(file)`, keyed on the file and an unlock count;
   - on `Locked` it sets `state.documentLocked` and draws `DocumentLock`;
   - on Open it calls `unlock`. A wrong password sets `wrong`. The right one clears
     `documentLocked`, invalidates the file, and bumps the count, so the stage reads the opening
     again and draws its pages;
   - `documentLocked` is cleared when the stage leaves a file.

## Files

- `shared/src/jvmMain/kotlin/com/woka/core/pdf/PdfDocumentCache.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/image/`: `PdfStillDecoder.kt`,
  `StillPreview.kt` (edit)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/document/`: `PageBitmaps.kt`,
  `DocumentStage.kt` (edit), `DocumentLock.kt` (new)
- `shared/src/jvmMain/kotlin/com/woka/feature/viewer/shell/`: `MediaViewerState.kt`,
  `MediaViewerScreen.kt`, `ViewerMedia.kt` (edit)
- `shared/src/commonMain/kotlin/com/woka/core/ui/icons/Icons.kt` (edit),
  `shared/src/commonMain/composeResources/drawable/lock.svg` (new)
- Tests: `jvmTest/integration/PdfDocumentCacheTest.kt` (edit), `jvmTest/ui/PdfPasswordUiTest.kt`
  (new)

Twelve files, past §4a's eight. The smallest slice the author can see is the form that opens the
file. It needs the stage to show without a poster, the password kept, and the disk kept clean. Cut
any of these and the result is a form that does not open, a file that asks on every return, or
pages left in the cache folder.

## Tests

- `integration/PdfDocumentCacheTest`, with `FakePdfWorker` as today:
  - a wrong password answers `NeedsPassword`, keeps nothing, and `unlocked` stays false;
  - the right one answers `Opened` and is kept: a plain `open` of the same file opens it, and
    `unlocked` is true;
  - the same path with another modification time is not unlocked.
- `ui/PdfPasswordUiTest`, with the real worker (skipped when it is not built), over
  `PdfFixtures.locked` (password `PDF_FIXTURE_PASSWORD`):
  - the form shows `“locked.pdf” is protected`, the pill has no size control, and Open is disabled
    while the field is empty;
  - a wrong password shows the error and no page;
  - the right one, typed and confirmed with Enter, draws page 1's sheet and hides the form;
  - after it, no disk preview exists for the file (`WokaStorage.thumbnailFile(file, 0)`);
  - going to another file and back draws the pages without the form.
- `ui/PdfViewerUiTest`, `ui/PdfScrollUiTest`, `integration/PageBitmapsTest` unchanged and green.

## Done when

- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The form and its error checked by eye against `#viewer/tax` and `#viewer/pdf-wrong`.
- The author, on Windows:
  - a protected PDF of their own asks, refuses a wrong password, and opens with the right one;
  - the protected tax form of R111-003 (d05, AES-256 R6, a password of digits) opens;
  - the cache folder has no preview of it afterwards;
  - after a restart it asks again.
- The pdf-reader status row says **done**, with the date.

## Checked

On Linux x64, 2026-12-11:

- The new and changed tests, all green: `PdfPasswordUiTest` 4 and `PdfDocumentCacheTest` 6.
- Two mutations, each caught:
  - previews written to disk regardless: `PdfPasswordUiTest`'s disk test fails;
  - the password never kept: `PdfDocumentCacheTest`'s "kept until the file changes" fails, and so
    does the disk test.
- The UI test of coming back to the file passes with the password not kept as well. The opened
  document stays in the cache, so the file reopens without it. The kept password matters once the
  document is evicted (past 8 open documents), which the cache test covers.
- By eye, the form and its error beside `#viewer/tax` and `#viewer/pdf-wrong`, at 340 dp: the lock,
  title, field, error and a full-width Open match. The title wraps to two lines where the mockup's
  font keeps it on one, because the app's font is wider.
- `./gradlew :shared:build`: 2123 tests, 19 skipped, 36 failed. All 36 are in the classes that fail
  the same way on a clean copy in this container (R111-120's Checked).
- The anti-FQN check is clean. `MediaViewerScreen.kt` stays at 150 lines; its two changes are in
  lines that were already there.

**Different from the steps:**
- The stand-in poster is `documentStandIn(item)` in `ViewerMedia.kt`, used where the screen passes
  `media` on, not a parameter of `rememberViewerMedia`. A parameter would have taken
  `MediaViewerScreen.kt` past 150 lines.
- The form is split in two files, `DocumentLock.kt` and `DocumentLockParts.kt` (the field and
  Open). One file was 174 lines.
- The viewer's window-wide keys stand aside while a field on the stage has focus
  (`MediaViewerState.typing`, read in `MediaViewerShortcutEffect.kt`). The steps did not name the
  file.
- Pages across is hidden through `pagesAcrossFor` in `PagesAcrossButton.kt`, not in
  `MediaViewerScreen.kt`.

Not checked, left for the author's run on Windows: typing a password in the real window, where the
viewer's window-wide keys are registered. The test harness does not register them. Also a protected
PDF of their own, the tax form, the cache folder, and a restart.

## Checked on Windows (2026-12-11)

- Checked by the author: their own protected PDF and the tax form; nothing of it in the cache
  folder; a restart asks again.
- **Fixed** (`7816f92`): the carousel's preview of a protected file printed a stack trace for
  "needs a password". It is now `PdfLockedException`, which `MediaThumbnails.decoded` answers quietly.
- **Changed** (`7816f92`): the wrong-password text reads "Incorrect password. Try again." (the
  author: the old one did not sound right).
