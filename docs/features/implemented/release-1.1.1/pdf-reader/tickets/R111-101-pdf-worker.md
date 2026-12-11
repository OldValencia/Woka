# R111-101 — The PDF worker: hayro in a process of its own

| | |
|---|---|
| **Order** | First in `pdf-reader/`; R111-122 builds Woka's side on it |
| **Depends on** | R111-003's hayro measurements; the author's decision of 2026-12-10 (hayro, in a worker process) |
| **Feature** | [Woka 1.1.1 — the PDF reader](../pdf-reader.md) |

**Goal.** Add `natives/pdf/`, a Rust program `woka_pdf` that opens PDFs with hayro and draws regions
of their pages on request over its standard input and output, and ship its Windows build in
`desktopApp/appResources/windows-x64/`.

**Why now.** Every reader ticket draws pages through it: R111-122 is the client in Woka, R111-119
the grid and the viewer. **This ticket shows nothing in the app**: it is the engine and its own
tests, and the pdf-reader status table says so. It also **stays open after it lands** (the author,
2026-12-10): whether PDFium joins hayro in this worker is decided after R111-003's Windows checks
(items 2, 3 and 6), and this ticket is where that is recorded.

## The protocol

All integers little-endian. One request in, one reply out, in order; the worker handles one request
at a time.

**Request:** `u32 length` (of what follows) · `u8 op` · `u32 tag` · body.

| op | name | body |
|---|---|---|
| 0 | `HELLO` | — |
| 1 | `OPEN` | `u32 doc` · `u32 n` + UTF-8 path · `u32 n` + UTF-8 password (`n = 0`: none) |
| 2 | `RENDER` | `u32 doc` · `u32 page` · `f32 scale` · `f32 left` · `f32 top` · `u16 width` · `u16 height` |
| 3 | `CLOSE` | `u32 doc` |

**Reply:** `u32 length` · `u32 tag` (the request's) · `u8 status` · body.

| status | meaning | body when 0 |
|---|---|---|
| 0 `OK` | done | `HELLO`: `u32 protocol` (1) · `u32 n` + UTF-8 engine name (`hayro 0.10.0`). `OPEN`: `u32 pages` · per page `f32 width` `f32 height`, points, rotation applied. `RENDER`: `width × height × 4` bytes RGBA8, premultiplied, rows top-down, on white paper. `CLOSE`: empty |
| 1 `PASSWORD` | the document needs a password, or this one is wrong | — |
| 2 `INVALID` | not a PDF hayro reads | — |
| 3 `IO` | the path cannot be read | — |
| 4 `BAD_REQUEST` | unknown op, doc or page; a size, scale or frame out of bounds | — |
| 5 `PANIC` | hayro panicked; the worker has closed that document | — |

`doc` is chosen by the caller; `OPEN` on a `doc` already open replaces it. `RENDER` draws the page at
`scale` pixels per point and returns the `width × height` window whose top-left corner is
(`left`, `top`) in those pixels: a tile of a deep zoom is the same call as a whole page.

Bounds: a request frame ≤ 64 KiB; `scale` finite, > 0 and ≤ 64; `width × height` ≤ 16 777 216
(a 4096 × 4096 tile, 64 MB) — the client tiles anything larger. The worker exits 0 when its input
ends at a frame boundary, and 2 on a frame it cannot parse (the two sides are out of step; the client
restarts it).

## Steps

1. **The crate.** `natives/pdf/Cargo.toml`: package and binary `woka_pdf`, edition 2021,
   `hayro = "=0.10.0"`; `[profile.release]` `opt-level = 3`, `lto = true`, `codegen-units = 1`,
   `strip = true`, `panic = "unwind"` (stated: the worker catches panics). `rust-toolchain.toml` pins
   `1.97.0`, the compiler R111-003 measured with (hayro needs 1.92+). `Cargo.lock` committed.
   `.gitignore` gains `natives/pdf/target/`.
2. **`src/wire.rs`.** `enum Request { Hello, Open { doc, path, password }, Render { doc, page,
   scale, left, top, width, height }, Close { doc } }` with its tag;
   `read_request(&mut impl Read) -> io::Result<Option<(u32, Request)>>` — `None` on end of input at a
   frame boundary, `Err` on a short or oversized frame; an unknown op parses to a
   `Request::Unknown` answered `BAD_REQUEST`. `write_reply(&mut impl Write, tag, status, &[u8])`.
   Unit tests: every request round-trips through bytes written by a test encoder; a frame cut short
   is an error, not `None`.
3. **`src/documents.rs`.** `Documents`: a map from `doc` to an open document holding the `Pdf` and
   its `RenderCache` (the R111-003 shim's layout: the cache borrows the `Pdf`, both dropped together,
   cache first). `open(doc, path, password)` reads the file (`IO` on failure),
   `Pdf::new_with_password` (`LoadPdfError::Decryption` → `PASSWORD`, `Invalid` → `INVALID`) and
   returns each page's `render_dimensions()`. `render(...)` checks the bounds above, builds
   `Affine::translate((-left, -top)) * Affine::scale(scale) * page.initial_transform(true)`, draws
   with `render_into` and rasterizes into a `PixmapMut` cleared to white, as the shim does.
   `close(doc)` drops it. Every call runs inside `catch_unwind`; a panic removes that document and
   answers `PANIC`.
4. **`src/main.rs`.** `#![windows_subsystem = "windows"]`, so starting it from Woka opens no console
   window. `main` runs the loop on a thread with a 64 MB stack (hayro recurses over nested content),
   joins it and exits with its code. The loop: buffered stdin and stdout, `read_request` → dispatch to
   `Documents` → `write_reply` → flush. A panic hook writes one line to stderr (`woka_pdf: panic:
   <message>`) and nothing else.
5. **`tests/worker.rs`**, against the built binary (`env!("CARGO_BIN_EXE_woka_pdf")`), with a
   one-page PDF written by the test itself (a 200 × 100 pt page, `0 0 0 rg 0 0 100 50 re f`, xref
   offsets computed): `HELLO` answers protocol 1 and `hayro 0.10.0`; `OPEN` answers one page of
   200 × 100; `RENDER` at scale 1 of the whole page has black at (10, 75) and white at (150, 25); the
   100 × 50 window at (50, 50) equals the same pixels of the whole render; a scale-2 render is
   400 × 200 with black at (20, 150); ten bytes of garbage answer `INVALID`; a missing path `IO`; an
   unknown `doc` and a page past the end `BAD_REQUEST`; a 5000 × 5000 render `BAD_REQUEST`; closing
   the worker's input ends it with code 0 within 2 s. Password answers are R111-122's, on PDFBox-
   encrypted fixtures (hayro's were measured by R111-003).
6. **`build.ps1` and `build.sh`**, after `natives/jxr/`: `cargo build --release --locked`
   (Windows: `--target x86_64-pc-windows-msvc` with `RUSTFLAGS=-C target-feature=+crt-static`, so the
   exe needs no Visual C++ runtime), then copy to `desktopApp/appResources/windows-x64/woka_pdf.exe`,
   or `<os>-<arch>/woka_pdf` with the executable bit, and print its SHA-256 and size.
7. **`licenses.py`** writes `natives/pdf/licenses/THIRD-PARTY.txt`: for every crate in
   `cargo metadata --locked` but `woka_pdf`, its name, version, SPDX expression and the text of each
   `LICENSE*`, `LICENCE*`, `COPYING*` and `NOTICE*` file in its source folder; it fails naming any
   crate with none. Today's tree is 80 crates under MIT, Apache-2.0, BSD-3-Clause, Zlib and
   Unicode-3.0 (R111-003): all compatible with Woka's MIT.
8. **`README.md`**: what the worker is and why a process (the umbrella's "Reading in a worker
   process"), the protocol above, the build table, the licences, and which builds were run. Commit
   `woka_pdf.exe` built by `build.ps1`, as `woka_jxr.dll` is committed, so a fresh clone runs.

## Files

`natives/pdf/Cargo.toml`, `natives/pdf/Cargo.lock`, `natives/pdf/rust-toolchain.toml`,
`natives/pdf/src/main.rs`, `natives/pdf/src/wire.rs`, `natives/pdf/src/documents.rs`,
`natives/pdf/tests/worker.rs`, `natives/pdf/build.ps1`, `natives/pdf/build.sh`,
`natives/pdf/licenses.py`, `natives/pdf/licenses/THIRD-PARTY.txt`, `natives/pdf/README.md` (all
new); `desktopApp/appResources/windows-x64/woka_pdf.exe` (new, binary); `.gitignore` (edit).

Fourteen files against `tickets.md`'s eight: a native module is one unit, as `natives/jxr/` is, and
none of it is Kotlin. Splitting it would leave a worker without its build or its licences.

## Done when

- `cargo test --locked` in `natives/pdf` is green on Linux and on Windows.
- `build.ps1` writes `woka_pdf.exe`; `dumpbin /dependents` lists no `VCRUNTIME*` or `MSVCP*`; started
  by hand with its input closed (`woka_pdf.exe < NUL`), it exits with code 0 and opens no window.
- `licenses.py` runs clean and `THIRD-PARTY.txt` lists every crate in `Cargo.lock` but `woka_pdf`.
- `./gradlew.bat :shared:build` green (nothing in it changes; the rule stands).
- The pdf-reader status table says **landed, open for the PDFium decision**, not done.

## Checked on Windows (2026-12-11)

- `build.ps1` with MSVC (`x86_64-pc-windows-msvc`, toolchain 1.97.0) wrote `woka_pdf.exe`, 6.9 MB,
  committed in place of the cross build (`81b464c`). `dumpbin /dependents`: `api-ms-win-core-synch-l1-2-0`,
  `bcryptprimitives`, `KERNEL32`, `ntdll`; no `VCRUNTIME*`, `MSVCP*` or `msvcrt`. Windows GUI
  subsystem; with its input closed it exits 0.
- `cargo test`: 20 passed; `long_document_memory` and `tiles_stitch_on_a_scan` ignored, as written.
- `:shared:build` green on Windows.
- Driven by hand over the author's own folder: every one of its 20 PDFs opened and drew page 1 in
  milliseconds; the protected one answered `PASSWORD`.
- `licenses.py`: 80 crates written, `THIRD-PARTY.txt` unchanged.
- **PDFium does not join the worker** (the author, 2026-12-11). hayro drew every file tried: the
  author's folder, the ISO spec, the scans, the R6/AES-256 tax form, and `jpx_numcomps.pdf`, which
  kills PDFium. Printing (R111-118) can draw hayro's pages through `PrinterJob`; writing stays
  PDFBox's, which PDFium could not replace (R111-003). A second engine would bring its own build per
  platform and 5–6 MB for none of that. Asked again only if a file turns up that hayro draws wrong.
  **R111-101 is done.**
