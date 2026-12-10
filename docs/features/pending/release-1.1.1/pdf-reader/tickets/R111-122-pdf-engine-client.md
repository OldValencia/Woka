# R111-122 — The PDF engine in Woka: the worker's client

| | |
|---|---|
| **Order** | After R111-101, before R111-119 |
| **Depends on** | R111-101 (`woka_pdf` and its protocol, `natives/pdf/README.md`) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Give Woka one interface for reading a PDF — open with a password, the pages' sizes, a region
of a page drawn at a scale, close — implemented over R111-101's worker, which it starts, stops past a
deadline and restarts after a death.

**Why now.** R111-119 puts a PDF in the grid and the viewer through it. **This ticket shows nothing
in the app either**: the interface and its tests; the status table says so.

## Shape

- `PdfEngine.open(file, password)` answers `PdfOpen`: `Opened(document)`, `NeedsPassword`, or
  `Failed(reason)`. A `PdfDocument` has its pages' sizes in points and
  `render(page, scale, left, top, width, height)` answering `PdfRender`: `Drawn(bitmap)` or
  `Failed(reason)`. Failures are values (`engine.md`, Errors): `Unreadable`, `Missing`, `Disabled`,
  `WorkerDied`, `TimedOut`, `EngineFailed`, `Unavailable`, `BadRequest`.
- **One request at a time.** The worker answers in order; the client holds a lock for a request and
  its reply. Callers are on IO threads; nothing here touches Compose state.
- **A deadline per request**, 20 s: past it the worker is ended, the request answers `TimedOut`.
  hayro draws a page in milliseconds (R111-003); 20 s is a stuck page, not a slow one.
- **A death is survived.** The next request starts a new worker; a document opened in an earlier
  worker is opened again in the new one before it is drawn, so a holder never sees the restart.
- **A file that ends the worker twice is `Disabled`** for the session (keyed by path, size and
  modification time): a folder holding one cannot crash-loop the grid. A worker that cannot start at
  all is `Unavailable` and counts against no file.
- The worker's path comes from the bundled resources folder (`BundledNatives`), as the DLLs' do.
- Built by Koin as a `single`, closed with the container.

## Steps

1. `BundledNatives.executable(name)`: the file `name` (`.exe` on Windows) in the resources folder,
   checked to exist.
2. `feature/viewer/pdf/PdfEngine.kt`: `PdfEngine`, `PdfDocument`, `PdfPageSize`, `PdfOpen`,
   `PdfRender`, `PdfFailure`.
3. `feature/viewer/pdf/PdfWire.kt`: request frames (`hello`, `open`, `render`, `close`), `readReply`
   from a stream (`null` at a clean end, an exception on a cut frame), `pageSizes(body)`, the status
   codes.
4. `feature/viewer/pdf/PdfWorkerProcess.kt`: the process — started on first call, one call at a time
   under a lock, a watchdog that ends it at the deadline, a `generation` that counts starts;
   `PdfWorkerGone(Died | TimedOut | NotStarted)` thrown when it cannot answer; `close()`.
5. `feature/viewer/pdf/WorkerPdfEngine.kt` and `WorkerPdfDocument.kt`: the documents' numbers, reopening
   after a restart, the deaths per file and `Disabled`, the replies mapped to values;
   `PdfPixels.kt`: RGBA bytes to an `ImageBitmap` (`installPixels`, as `AmbientSampler`).
6. `PlatformModule`: `single<PdfEngine> { WorkerPdfEngine(PdfWorkerProcess { … }) } onClose { … }`.
7. `docs/conventions/layout.md`: `viewer/pdf/`.

## Files

`shared/src/jvmMain/kotlin/com/woka/core/system/BundledNatives.kt` (edit),
`shared/src/jvmMain/kotlin/com/woka/feature/viewer/pdf/PdfEngine.kt`, `PdfWire.kt`,
`PdfWorkerProcess.kt`, `WorkerPdfEngine.kt`, `WorkerPdfDocument.kt`, `PdfPixels.kt` (new),
`shared/src/jvmMain/kotlin/com/woka/app/di/PlatformModule.kt` (edit),
`docs/conventions/layout.md` (edit); tests below, with their helpers
`jvmTest/support/FakePdfWorker.kt` and `jvmTest/support/PdfFixtures.kt` (new).

## Tests

- `jvmTest/unit/PdfWireTest` — frames byte for byte; a reply read back; a cut reply is an error; page
  sizes decoded.
- `jvmTest/integration/PdfEngineTest` — against the real `woka_pdf` (skipped, saying so, when the
  resources folder lacks it): a PDFBox fixture of two pages opens with their sizes; a drawn page has
  black where the fixture filled and white elsewhere, a region only its part; an AES-256 fixture answers `NeedsPassword`
  without and with a wrong password and opens with the right one; junk is `Unreadable`, a missing
  path `Missing`; a page past the end or a closed document is `BadRequest`.
- `jvmTest/integration/PdfWorkerFailureTest` — against `support/FakePdfWorker`, a JVM program that
  speaks the protocol and dies on a path holding `crash`, hangs on one holding `hang`: a death
  answers `WorkerDied` and the next request works; a document opened before a death draws after it;
  a hang answers `TimedOut` past a short deadline; the second death on one file disables it, other
  files still open, and an edit of the file gives it a fresh chance; a worker that cannot start is `Unavailable`.

## Done when

- The three test classes green; `./gradlew :shared:build` green; the anti-FQN check clean on every
  edited `.kt`; each new file under 150 lines.
- The pdf-reader status table says **built, nothing visible yet**.
