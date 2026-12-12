# R111-122 — The PDF engine in Woka: the worker's client

| | |
|---|---|
| **Order** | After R111-101, before R111-119 |
| **Depends on** | R111-101 (`woka_pdf`), R111-003's thread measurements |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Give everything that reads a PDF — the viewer, the grid, the editor, the tools — one engine
in `core/pdf/`: open a source with a password, the pages' sizes, a region of a page drawn at a scale,
close. Requests run in parallel in one multithreaded worker, the most urgent first; a death, a hang
or a broken file costs the request that caused it and never Woka.

**Reopened 2026-12-10.** The first cut (one lock, one request at a time, a `File` in and an
`ImageBitmap` out, under `feature/viewer/pdf/`) was reviewed against the features that build on it
([the review](https://claude.ai/artifact/CGAhYEGWfX1rpmAGVM7wvW), private to the author): six bugs
at its edges and a shape that served one caller. The author decided: rebuild it before R111-119; the
worker is **one process with threads**, not a pool of processes; a PDF becomes `MediaKind.Document`
(which lands with R111-119, the first ticket that shows one). **This ticket shows nothing in the app.**

## Shape

**The API** (`core/pdf/`), with no Compose type in it and nothing about the worker:

- `PdfEngine.open(source, password, priority)` → `Opened(document)` | `NeedsPassword` | `Failed`.
  `PdfSource` is sealed: `OnDisk(file)` now; bytes (a PDF inside an archive, 1.1.4) are a new case
  and a new request then.
- `PdfDocument.pages` (points, rotation applied) and `render(region, priority)` → `Drawn(pixels)` |
  `Failed`. `PdfPixels` is width, height and premultiplied RGBA bytes; `core/ui/image` turns it into
  an `ImageBitmap`, so export, print and compare take the bytes as they are.
- Both are `suspend`. Cancelling the caller removes its request if it has not been sent; a sent one
  finishes and its answer is dropped.
- `PdfPriority`: `Visible` › `Nearby` › `Cover` › `Background`. A page on screen overtakes the grid's
  covers, which overtake a folder search.
- `PdfFailure` in three groups, so a caller decides by the group: **the file** (`Unreadable`,
  `Missing`, `Changed`, `Disabled`), **the engine** (`WorkerDied`, `TimedOut`, `EngineFailed`,
  `Unavailable`), **the call** (`BadRequest`, `Closed`).

**The worker, protocol 2** (`natives/pdf/README.md`): requests are sent without waiting and answered
in any order, matched by tag. A pool of threads (2 to 4, as R111-003 measured 4.1 s → 1.1 s) shares
each document; every thread keeps its own render cache, in a safe owner-and-borrow cell instead of
R111-101's `unsafe`. `HELLO` answers the protocol, the thread count, the engine and the list of
operations the worker knows, so a worker with PDFium in it later announces more. A `RENDER` reply
starts with a pixel-format byte. A panic drops that thread's cache, not the document.

**The client** (`core/pdf/worker/`), one owner for all of its state: a single-threaded scheduler
receives every event — a request, a reply, a deadline, a death — one after another, so no two
threads race over a request. It:

- sends up to as many requests as the worker has threads, the highest priority first;
- gives each request a deadline of its own (`OPEN` longer for a large file); a reply and its deadline
  cannot both win;
- after a death, works out whom to blame: a request that hung, or that was alone in the worker, is
  the cause and counts against its file; several lost together are retried **one at a time**, so the
  file that ends the worker again is the one blamed. A file lost while drawing stays a suspect until
  a drawing succeeds alone: its reopen succeeding proves nothing. A deadline that fires while the
  worker is already ending blames nobody. Two counts disable a file for the session; an edit of the
  file clears them;
- reopens a document after a restart and answers `Changed` if the file is no longer the one opened;
- keeps at most 8 documents open in the worker and closes the least recently used, reopened on
  their next render;
- kills the worker at once on `close()`, before waiting for anything;
- writes the worker's stderr to `woka_pdf.log` in Woka's storage folder, new each session.

## Steps

1. Worker: threads, out-of-order replies, `HELLO` with threads and operations, the format byte, the
   safe cache cell; `cargo test`, clippy, fmt; licences; Linux and Windows builds.
2. `core/pdf/`: `PdfEngine.kt` (engine, document), `PdfValues.kt` (source, region, priority, pixels,
   page size, answers, failures).
3. `core/pdf/worker/`: `PdfWire.kt` (frames; replies read into an exact array; every body checked
   before it is believed), `PdfConnection.kt` (one process: start, reader thread, send, kill),
   `PdfJobs.kt` (what is queued), `PdfScheduler.kt` and its helpers (the owner of the state),
   `PdfDocumentTable.kt` (open documents, reopening, least recently used), `PdfBlame.kt` (counts and
   suspects), `WorkerPdfEngine.kt`, `WorkerPdfDocument.kt`.
4. `core/ui/image/PdfPixelsBitmap.kt`: `PdfPixels.toImageBitmap()`.
5. `PlatformModule`: the engine as a Koin `single`, closed with the container. Remove
   `feature/viewer/pdf/`.
6. `docs/conventions/layout.md`: `core/pdf/` in place of `viewer/pdf/`.

## Files

`natives/pdf/` (`Cargo.toml`, `Cargo.lock`, `src/*.rs`, `tests/worker.rs`, `README.md`,
`licenses/THIRD-PARTY.txt`), `desktopApp/appResources/windows-x64/woka_pdf.exe`;
`shared/src/jvmMain/kotlin/com/woka/core/pdf/**` (new), `core/ui/image/PdfPixelsBitmap.kt` (new),
`app/di/PlatformModule.kt` (edit), `feature/viewer/pdf/*` (removed); `docs/conventions/layout.md`;
tests below.

## Tests

- **Worker** (`cargo test`): the protocol's units; the binary over its pipes, including two renders
  in flight answered by tag, `HELLO`'s fields and the format byte.
- `unit/PdfWireTest`: frames byte for byte; replies read back; a cut reply; a body that lies about
  its page count; a width over 4096 and a path over the request bound refused before they are sent.
- `integration/PdfEngineTest` against the real worker (skipped, saying so, when it is not built):
  sizes; black and white pixels; a region; AES-256 with no, a wrong and the right password; junk;
  a missing file; a page past the end; a closed document; **eight renders in parallel** all correct.
- `integration/PdfWorkerFailureTest` against `support/FakePdfWorker` (dies, hangs, panics or is slow
  on cue by the file's name, on `OPEN` or on `RENDER`; refuses more requests than its threads; logs
  each request): a death alone is blamed; two renders lost together are retried one at a time and
  only the culprit is blamed; two counts disable a file, an edit clears them; a document opened
  before a death is opened again and draws; a document whose file changed answers `Changed`.
- `integration/PdfWorkerHangTest` against the fake: a hang is `TimedOut` and the next request works;
  the neighbour of a hung render is sent again and drawn; a panic costs one request and no restart;
  `close()` during a hung request returns at once; an unstartable worker, or one speaking another
  protocol, is `Unavailable` and blames nothing.
- `integration/PdfSchedulerTest` against the fake: a visible render overtakes queued covers; a
  cancelled request is never sent; no more requests in flight than the worker's threads; a new
  document past the bound closes the least recently used, which then opens again and draws; a
  closed document leaves the worker.

## Done when

- The worker's tests, the five test classes and `./gradlew :shared:build` are green (failures
  elsewhere in the suite are checked against a clean copy of the branch and reported); the anti-FQN
  check is clean; every file is under 150 lines.
- The pdf-reader status table says **built, nothing visible yet**.

## Checked on Windows (2026-12-11)

- Checked by the author with the app: pages, covers and restarts behave on Windows. The hang in
  `PdfDocumentCache` is R111-119's (its Checked on Windows).
