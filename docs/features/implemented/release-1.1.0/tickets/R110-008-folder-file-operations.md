# R110-008 — Folder file operations: confirm, progress, failures

| | |
|---|---|
| **Order** | Phases 0–6 in order |
| **Feature** | [Woka 1.1.0](../release-1.1.0.md) |
| **Approved** | The author, 2026-12-05, queue included |
| **State** | Done 2026-12-05; checked by hand by the author |

**Why.** Three reports from one sitting (2026-12-05):
- Delete in the folder acts at once, with no question.
- Two Duplicates of a 7 GB `mkv` in a row threw `FileAlreadyExistsException … copy.mkv.woka-tmp`.
- A long copy gives no sign that it is running.

The throw has two causes in the code:
- **Name race.** `copyNameBeside` checks only the final name. The second Duplicate picked
  the same `… copy.mkv` while the first was still writing `… copy.mkv.woka-tmp`, then
  `copyTo(temp, overwrite = true)` could not delete the open temp.
- **A dead folder.** `FolderViewModel.scope` is `CoroutineScope(Dispatchers.Main)`, a plain `Job`.
  One uncaught throw cancels it. Listing, refresh and every file op in that folder then do nothing
  until the folder is opened again.

**Out of scope.**
- Rename and Create folder: they do not throw (`renameTo`, `mkdirs`).
- Undo of a delete: the Trash is the undo.

## Phase 0: Room in `FolderViewModel.kt` ✅

- `FolderViewModel.kt` is at 150 lines and Phase 2 adds to it. Move `pinFolder` out to
  `FolderFileOperations.kt` as `FolderViewModel.pinFolder`, an extension like its neighbours.

**Files:** `FolderViewModel.kt`, `FolderFileOperations.kt`

## Phase 1: Names are reserved, not checked ✅

- Add `reserveName(dir, file, names: Sequence<String>): File` to `WholeCopy.kt`.
  - **A file.** Create `<name>.woka-tmp` with `createNewFile()`, then check that `<name>` does
    not exist; if it does, delete the temp and try the next name.
  - **A folder.** `mkdir()` the target.
  - Both calls are atomic in the filesystem, so two copies cannot pick one name, in one Woka or two.
  - Why this order is enough: a copy in flight always holds its temp or its final name, because
    the rename is atomic.
- `copyNameBeside` and `targetFor` return through `reserveName`. `copyWhole` takes the reserved
  temp as it is: `copyTo(overwrite = true)` overwrites only our own empty file.
- **Rejected: a unique temp name (UUID + time).** Both copies would still pick `copy.mkv`. On
  Windows the second `ATOMIC_MOVE` replaces the first copy, so the error becomes a silent
  overwrite. The temp named after the target *is* the lock on that name.

- **Found while building (2026-12-05): Move overwrote a file holding its name.**
  - The trigger: a file with the same name in the target folder.
  - What happened: `renameTo` failed on the taken name, and the fallback copied the file.
  - Its `ATOMIC_MOVE` then replaced the other file — checked on JDK 25, Windows: it replaces.
  - Then the source was deleted.
  - The fix: `moveFiles` reserves through `targetFor` like Copy, keeping both — the moved one
    becomes `… copy`.
- The naming moved out of `FolderActions.kt` into `FreeNames.kt` (`targetFor`, `copyNameBeside`,
  `releaseName`).

**Files:** `FreeNames.kt` (new), `WholeCopy.kt`, `FolderActions.kt`

## Phase 2: Operations survive a failure and say so ✅

- New `FileOperations` object, `feature/folder/FileOperations.kt`:
  - **Its own scope.** A `SupervisorJob` on `Dispatchers.IO`, so an operation outlives the folder
    screen that started it, as `EditorSaveStatus.scope` outlives the editor.
  - **One operation at a time, in order** (a `Mutex`), so two copies do not split the disk's
    throughput.
  - **Its state.** `running: FileOperationRun?` holds the verb, the item names, the bytes done
    and total, the `Job` and the queued count. `message: String?` holds the last outcome.
- `FolderViewModel.scope` becomes `CoroutineScope(SupervisorJob() + Dispatchers.Main)`.
- `copyFiles`, `moveFiles`, `duplicateFiles` and `deleteFiles` in `FolderFileOperations.kt` submit
  to `FileOperations` and catch everything except `CancellationException`.
  - **On failure:** `“Couldn't duplicate “<name>”: <reason>”`. `<reason>` is
    `FileSystemException.reason` (`java.nio.file` or `kotlin.io`) when it has one; otherwise the
    line ends at the name. The stack trace goes to stderr.
  - **Rejected: reasons parsed out of `message`.** Its shape varies by source, and a guessed
    reason is worse than none.
  - **Every outcome:** the folder refreshes. The directory watch (SIDE-007) covers a folder left
    meanwhile.

- **Two things the tests caught (2026-12-05):**
  - Order: started on the whole IO pool, operations reached the lock in thread order, not
    submit order. They now start on a one-thread view of IO, `Dispatchers.IO.limitedParallelism(1)`.
  - The refresh: a queued operation cancelled before its dispatch never entered its body, so a
    `finally` could not refresh its folder. The refresh runs from `invokeOnCompletion`.

**Files:** `FileOperations.kt` (new), `FolderFileOperations.kt`, `FolderViewModel.kt`

## Phase 3: Progress pill with Cancel ✅

- `copyWhole` copies in 1 MiB chunks (replacing `copyTo`) and reports the bytes written. It calls
  `ensureActive()` per chunk, so Cancel stops within one chunk.
- Before copying, the total is the sum of the source sizes, folders walked.
- New `FileOperationBanner` in `feature/folder`, wired into `app/shell/StatusBanners.kt` under
  `FrameExportBanner`. It uses `UnlinkUndoBanner`'s shape: `floatingPanel()`, 13 sp text, an
  `AccessoryPill("Cancel", isSmall = true)`.
  - **Running:** `Duplicating “Yanni Live the Concert.mkv” — 42 %` / `Copying 3 items — 42 %` /
    `Moving …`, plus ` · 1 queued` when there is a queue. The percentage updates when its integer
    changes.
  - **Done:** `Duplicated “…”` / `Copied 3 items` / `Moved 3 items`. Cancelled: `Copy cancelled`.
    Failure: the Phase 2 line. Outcomes settle after `STATUS_SETTLE_MS`, like `FrameExportBanner`.
  - **When the pill shows:** only for operations that copy bytes. A move within one volume is a
    rename, and a Delete shows only its failure.
- **What Cancel leaves.** The running file's temp is deleted. Files already finished stay, since
  each is whole. A folder the operation reserved in Phase 1 is deleted with what was copied into
  it. A move's source is deleted per item — a file or a whole folder — only after its copy is
  whole, so a cancelled move keeps that item at the source. Cancel also drops the queued operations.

**Files:** `WholeCopy.kt`, `FileOperations.kt`, `FileOperationBanner.kt` (new), `StatusBanners.kt`

## Phase 4: Delete asks first ✅

- Add `pendingDelete: PendingDelete?` (paths, and whether a yes ends select mode) to `FolderOverlayState`.
- All three entry points set it instead of deleting:
  - `FolderItemContextMenu` Delete;
  - `FolderKeys` `Key.Delete`;
  - `FolderSelectionBar` Delete.
- Select mode ends only on confirm, so Cancel keeps the selection.
- New `DeleteFilesDialog` in `FolderDeleteDialog.kt`, on `ConfirmationDialog` (width 340.dp), shown
  from `FolderOverlays`:
  - **Trash available** (`Desktop.isSupported(MOVE_TO_TRASH)`):
    - title `Move to Trash?`;
    - body `“<name>” will be moved to the Trash. You can restore it from there.` For several
      items: `<n> items will be moved to the Trash. You can restore them from there.`;
    - buttons `Cancel` / `Move to Trash` (danger).
  - **Trash unavailable:** title `Delete permanently?`; body `… will be deleted for good. This
    can't be undone.`; buttons `Cancel` / `Delete`.
  - Asked every time (the author, 2026-12-05). Enter confirms; Esc and a click outside cancel.
- Copy and Move need no confirmation: their folder picker already is one (the author).

**Files:** `FolderOverlayState.kt`, `FolderOverlays.kt`, `FolderDeleteDialog.kt` (new),
`FolderItemContextMenu.kt`, `FolderKeys.kt`, `FolderSelectionBar.kt`

## Phase 5: Sweep orphaned temps ✅

- On folder open (`FolderViewModel` init, through `FileOperations`, on IO), delete `*.woka-tmp`
  in that folder that have not been written for more than 60 s.
- A temp still being written survives: Windows refuses to delete a file open for writing. A temp
  `replaceAtomically` has just closed is younger than 60 s.
- A temp can only be left behind by a crash or a kill mid-copy or mid-save: every failure inside
  the process already deletes its own.
- **Rejected: a timed background job.** A slow 7 GB copy is still running when any timer fires.

**Files:** `FileOperations.kt`, `FolderViewModel.kt`

## Phase 6: Prototype and tests ✅

- `woka.html`: add a `Move to Trash?` scene under Dialogs, and a running copy pill with Cancel
  under Library. Both are drawn before the Phase 3–4 UI is built (`feature-docs.md` §6).
- Prototype scenes: `#dialogs/trash` (Move to Trash?), `#library/copying` (Duplicating — a
  percent and Cancel, no bar, as the app's pill). Delete in the menu, the selection bar and the
  `Delete` key opens the question; Duplicate shows the pill (`woka/library-files.js`).
- `integration/FolderWholeCopyTest`: two Duplicates at once take `copy` and `copy 1`, both
  whole; a name whose temp is held is skipped and the temp untouched.
- `integration/FolderCopyCancelTest`:
  - a cancelled Duplicate leaves no temp and no copy;
  - a cancelled folder copy takes back the folder it made;
  - a cancelled move that had to copy keeps the source (held open, so `renameTo` fails as it does
    across volumes);
  - a file and a folder moved onto a taken name keep both.
- `integration/FolderTempSweepTest`:
  - an old unheld temp goes;
  - a fresh one, one open for writing, media and subfolders stay.
- `unit/FileOperationsTest`:
  - a failure is told and the next operation runs;
  - one at a time, in order;
  - Cancel drops the queued ones;
  - the reason comes only from the exception's field;
  - the dialog body says where the files go.
- `ui/FolderDeleteConfirmUiTest`:
  - the `Delete` key opens the question;
  - Cancel keeps the files and the selection;
  - the yes removes them and ends select mode.
  - `FolderActions.moveToTrash` is a plain delete there, so a run leaves the user's Trash alone.

## Decisions

| Date | Question | Choice | Why |
|---|---|---|---|
| 2026-12-05 | Confirm before delete? | Always, no "don't ask again" | The author: Copy and Move confirm through their picker, Delete has none |
| 2026-12-05 | Dialog wording | `Move to Trash?` | The author's choice over `Recycle Bin` |
| 2026-12-05 | How a failed operation is told | Status pill at the bottom | The author; the folder stays alive and refreshes |
| 2026-12-05 | Progress for which operations | Duplicate, Copy, Move | The author; all three copy bytes through `copyWhole` |
| 2026-12-05 | Cancel on the progress pill | Yes | The author |
| 2026-12-05 | Orphaned temps | Swept on folder open, > 60 s old | The author; a timer cannot tell a slow copy from a dead one |
| 2026-12-05 | Unique temp names | Rejected | The temp named after the target is the lock on that name |
| 2026-12-05 | A move onto a taken name | Keep both, as Copy does | Found while building: it overwrote the other file and deleted the source |

## After the check (2026-12-05)
Five full test runs for R110-006 failed two of this ticket's tests every time. Both tests held
a file open with a plain stream and expected Windows to refuse deleting or renaming it.

| Runtime | Delete a file open for writing | Rename a file open for reading |
|---|---|---|
| JetBrains Runtime 25 (tests, `:desktopApp:run`) | allowed | allowed |
| GraalVM 25 (the native image) | refused | refused |

JetBrains Runtime opens `java.io` streams through NIO, which shares delete. On it, the temp sweep
could delete a copy's temp in flight once the write had stalled for over a minute.

- `openTemp` (`WholeCopy.kt`) now asks for `NOSHARE_DELETE` on Windows, so the temp cannot
  be deleted or renamed while it is open on either runtime.
- The tests hold their files the same way.
