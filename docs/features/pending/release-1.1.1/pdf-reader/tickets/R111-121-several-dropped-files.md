# R111-121 — Several dropped files show a notice

| | |
|---|---|
| **Order** | After R111-125, before R111-102 |
| **Depends on** | nothing: the window's drop (SIDE-010) and the toast (RD-401) are in the tree |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Dropping more than one file on the window, with no folder among them, opens nothing and
shows the toast drawn in `#library/drop-many`: "Several files were dropped. Woka opens one file at a
time."

**Why now.** Today `WindowDrops.drop` opens the first media file among them and says nothing of the
rest. With PDFs in the grid, dropping three documents opens one, and the user cannot tell why the
other two did not. The decision of 2026-12-10 makes this hold for every kind of file, not only PDF.

## Shape

- **What counts.** Everything the drop carries, media or not, once no folder is among them. Two
  files of which one is a `.txt` are still several files.
- **Folders win, as today.** A drop with a folder links its folders and opens the first; the files
  beside them are ignored, and no notice is shown.
- **One file opens, as today.** One media file opens in the viewer over its folder; one file Woka
  does not read does nothing.
- **The notice is the prototype's `toast(message)`**: the dark pill at the bottom centre, 4.5 s,
  paused while the pointer is on it. It is `core/ui/components/Toast.kt`, with `ToastText` and
  `rememberToastTimer(TOAST_PLAIN_MS)`, placed among `StatusBanners` as every status is. So it is
  seen over the grid, the viewer and the welcome screen alike.
- **A second drop** while the toast is up starts its clock again: each drop is a notice of its own.
- **The screen stays** where it was: the mockup's scene keeps the library under the toast.

## Steps

1. **`WindowDrops.kt`:**
   - `const val SEVERAL_FILES_DROPPED = "Several files were dropped. Woka opens one file at a time."`;
   - `class DropNotice(val message: String)`, compared by identity, so a second drop is a new key;
   - `WindowDrops.notice by mutableStateOf<DropNotice?>(null)`, `private set`, and
     `dismiss(of: DropNotice)`, which clears only that notice;
   - in `drop`, after the folders' branch: `if (files.size > 1)` set
     `notice = DropNotice(SEVERAL_FILES_DROPPED)` and return. The settings and the router are read
     in the branches that use them, so the branch that opens nothing reads neither.
2. **`WindowDrops.kt`:** `@Composable fun DropNoticeBanner()`: the notice, if any, as a `Toast`
   tagged `drop-notice` with `ToastText`, its timer `rememberToastTimer(notice, TOAST_PLAIN_MS)`
   calling `WindowDrops.dismiss(notice)`.
3. **`StatusBanners.kt`:** `DropNoticeBanner()` after `UnlinkUndoBanner()`.

## Files

- `shared/src/commonMain/kotlin/com/woka/app/shell/WindowDrops.kt`, `StatusBanners.kt` (edit)
- Tests: `jvmTest/integration/WindowDropsTest.kt` (new), `jvmTest/ui/StatusBannersUiTest.kt` (edit)

## Tests

- `integration/WindowDropsTest`, through the real `Router` out of Koin, with files written to a
  temporary folder:
  - two pictures dropped: the router's stack is unchanged and the notice says
    `SEVERAL_FILES_DROPPED`;
  - a picture and a text file dropped: the same;
  - one picture dropped: the viewer opens over its folder, as today, and there is no notice;
  - a second drop of several files makes a new notice, not the same one.
- `ui/StatusBannersUiTest`: after a drop of two files the toast shows the sentence; it is gone
  `TOAST_PLAIN_MS` later.

## Done when

- The tests above, `./gradlew :shared:build` green (failures elsewhere checked against a clean copy
  and reported), the anti-FQN check clean, every file under 150 lines.
- The author, on Windows: three PDFs dragged from Explorer show the toast and open nothing; one PDF
  opens; a folder with files beside it is linked.
- The pdf-reader status row says **done**, with the date.

## Checked

On Linux x64, 2026-12-10:

- The new and changed tests, all green: `WindowDropsTest` 4 and `StatusBannersUiTest` 3.
- With the several-files branch disabled, 3 of `WindowDropsTest`'s 4 and the banner's new test
  fail. The one that passes is the single picture, which the branch does not touch.
- `./gradlew :shared:build`: 2117 tests, 19 skipped, 37 failed.
  - 36 failures are in the classes that fail the same way on a clean copy in this container
    (R111-120's Checked).
  - The 37th, `AudioSessionWalkTest` "a track that ends starts the next one with no viewer",
    found `tone.mp3` where it waited for `tone.flac`. It passes when run alone. It is playback's
    timing, not the drop.
- The anti-FQN check is clean. The longest file touched is `WindowDrops.kt` at 125 lines.

Not checked, left for the author's run on Windows: a drag from Explorer itself (several PDFs, one
PDF, a folder with files beside it). No test here drives the AWT drop: `fileDrops` passes the file
list to `WindowDrops.drop` unchanged, and the tests start there.

## Checked on Windows (2026-12-11)

- Checked by the author: a drag from Explorer of several PDFs, one PDF, and a folder.
