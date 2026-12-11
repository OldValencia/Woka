# woka_pdf — Woka's PDF worker

A small Rust program that opens PDFs with [hayro](https://github.com/LaurenzV/hayro) and draws
regions of their pages on request. Woka starts it on first use and talks to it over its standard
input and output (R111-101, `docs/features/implemented/release-1.1.1/pdf-reader/`). It draws on a pool
of 2 to 4 threads, so the viewer's page and the grid's covers are drawn at once (R111-122).

**Why a process and not a library inside Woka** (the umbrella's "Reading in a worker process"):

- A failure in the engine cannot end Woka. A panic is caught here and answered `PANIC`; an abort, a
  stack overflow or running out of memory end this process only, and Woka starts a new one.
- Memory comes back: hayro's cache is not returned to the system while a document stays open
  (R111-003), and ending the worker returns all of it.
- A slow page is cancelled by ending the worker.
- Nothing native enters the JVM or the GraalVM image.

## Protocol

All integers little-endian. **Protocol 7.** A request may be sent before earlier ones are answered;
each is answered once, in any order, its reply carrying its tag. `HELLO` and `CLOSE` are answered by
the reading thread at once, `OPEN`, `RENDER`, `TEXT`, `LINKS`, `OUTLINE` and `IMAGES` by the first free thread of the pool. The client
sends `RENDER`, `TEXT`, `LINKS`, `OUTLINE` and `IMAGES` for a document only after its `OPEN` has answered, and `CLOSE` only when nothing for
that document is in flight.

**Request:** `u32 length` (of what follows) · `u8 op` · `u32 tag` · body.

| op | name | body |
|---|---|---|
| 0 | `HELLO` | — |
| 1 | `OPEN` | `u32 doc` · `u32 n` + UTF-8 path · `u32 n` + UTF-8 password (`n = 0`: none) |
| 2 | `RENDER` | `u32 doc` · `u32 page` · `f32 scale` · `f32 left` · `f32 top` · `u16 width` · `u16 height` |
| 3 | `CLOSE` | `u32 doc` |
| 4 | `TEXT` | `u32 doc` · `u32 page` |
| 5 | `LINKS` | `u32 doc` · `u32 page` |
| 6 | `OUTLINE` | `u32 doc` |
| 7 | `IMAGES` | `u32 doc` · `u32 page` |

**Reply:** `u32 length` · `u32 tag` (the request's) · `u8 status` · body.

| status | meaning | body when 0 |
|---|---|---|
| 0 `OK` | done | `HELLO`: `u32 protocol` (7) · `u32 threads` · `u32 n` + UTF-8 engine (`hayro 0.10.0`) · `u32 n` + one byte per operation it answers (`0 1 2 3 4 5 6 7`). `OPEN`: `u32 pages` · per page `f32 width` `f32 height`, points, rotation applied · `u32 restrictions`, what the owner restricted: bit 0 printing, bit 1 copying text, bit 2 changes (R111-128). `RENDER`: `u8 format` (0: RGBA8, premultiplied, rows top-down), then `width × height × 4` bytes on white paper. `CLOSE`: empty. `TEXT`: `u32 n` glyphs in drawing order, each `u32 n` + UTF-8 text and `f32 left top right bottom`, its em square's bounds in points, y down, rotation applied; invisible text included, a glyph without Unicode left out (R111-103). `LINKS`: `u32 n` link annotations, each `f32 left top right bottom` in points, y down, rotation applied, then `u8 kind`: 0, a place in the document, `u32 page` · `f32 top` (the height to bring to the top, in that page's points, y down; NaN when the destination gives none); 1, a URI, `u32 n` + UTF-8 (the PDF string's bytes, read lossily). Explicit, named (`/Names` tree or the catalog's `/Dests`) and `/GoTo` destinations are resolved; `/Launch`, `/GoToR`, JavaScript and a page not found are left out (R111-130). `OUTLINE`: `u32 n` entries depth first, each `u8 level` · `u32 n` + UTF-8 title (the PDF text string decoded: UTF-16BE, UTF-8 or PDFDocEncoding) · `u32 page` (`0xFFFFFFFF` for none) · `f32 top` as `LINKS` gives it; a chain back to an entry already seen ends the walk, which also stops at 10,000 entries and below level 32 (R111-131). `IMAGES`: `u32 n` rectangles, each `f32 left top right bottom` in points, y down, rotation applied: where a raster image is drawn, cut by its clip's bounds; a stencil mask is ink and left out; at most 4096 (R111-132) |
| 1 `PASSWORD` | the document needs a password, or this one is wrong | — |
| 2 `INVALID` | not a PDF hayro reads | — |
| 3 `IO` | the path cannot be read | — |
| 4 `BAD_REQUEST` | unknown op, doc or page; a size, scale or frame out of bounds | — |
| 5 `PANIC` | hayro panicked; the thread dropped its cache of that document, which stays open | — |

`doc` is the caller's number; `OPEN` on a `doc` already open replaces it. `RENDER` draws the page at
`scale` pixels per point and returns the `width × height` window whose top-left corner is
(`left`, `top`) in those pixels, so a tile of a deep zoom is the same call as a whole page.

Bounds: a request ≤ 64 KiB; `scale` finite, > 0, ≤ 64; `width × height` ≤ 16 777 216 (a
4096 × 4096 tile, 64 MB), so the caller tiles anything larger. The process exits 0 when its input
ends between frames, 2 on a frame it cannot read (the two sides are out of step), 3 if its thread
could not start. stderr carries one line per panic and nothing else. `WOKA_PDF_THREADS=n` fixes the
pool's size, for a test or a diagnosis.

Each thread keeps its own render cache per document (hayro's cache is not shareable between
threads), paired with the document in a `self_cell`; a thread drops the cache of a closed document
at its next render.

hayro's caches only grow with the pages drawn, so once 50 different pages of a document are drawn
it parses its bytes again (shared, not read again) and puts the new document in place; each thread
drops its cache of the old one at its next render (R111-120). Pages, not renders (R111-123): a deep
zoom draws one page in dozens of tiles, and renewing on those would drop each thread's decoded fonts
and images every two screens. Over the ISO spec's 756 pages at 144 DPI, resident memory stays at
110–113 MB from page 50 on, where without it it climbed from 91 to 140 MB
(`tests/worker.rs`, `long_document_memory`, Linux x64, 2026-12-10).

## Build

| Target | Command | App resource |
|---|---|---|
| Windows x64 (rustup, Visual Studio x64 C++ tools) | `powershell -File natives/pdf/build.ps1` | `windows-x64/woka_pdf.exe` |
| macOS arm64 / x64 (rustup) | `sh natives/pdf/build.sh` | `macos-<arch>/woka_pdf` |
| Linux arm64 / x64 (rustup) | `sh natives/pdf/build.sh` | `linux-<arch>/woka_pdf` |

The compiler is pinned by `rust-toolchain.toml` (1.97.0; hayro needs 1.92 or later) and the crates
by `Cargo.lock`. Windows links the C runtime statically, so the exe needs no Visual C++ runtime.
`cargo test --locked` runs the protocol's unit tests and drives the built binary over its pipes
(`tests/worker.rs`).

**What has been run.** Linux x64: `cargo test`, and the release build driven over the pdf.js corpus
(172 files, the first three pages of each, no failure, `jpx_numcomps.pdf` included) and the
encrypted set of R111-003 (RC4 40/128, AES-128, AES-256 R5/R6 with user, owner, wrong and Cyrillic
passwords) on 2026-12-10. Protocol 2 (R111-122, the same day): 176 pages of that corpus drawn
eight requests in flight, every one answered, in 1.7 s on four threads; the wider 193-file set in
5.0 s on one thread and 2.0 s on four. **The committed `woka_pdf.exe` is a cross build** from that Linux session
(`x86_64-pc-windows-gnu`, imports only Windows system DLLs, GUI subsystem); `build.ps1` replaces it
with the MSVC build, which has not been run yet. macOS has not been built.

## Licences

hayro is MIT OR Apache-2.0. `woka_pdf` is built from 80 crates under MIT, Apache-2.0, BSD-3-Clause,
Zlib and Unicode-3.0, all compatible with Woka's MIT (`self_cell` is Apache-2.0 OR GPL-2.0-only;
Woka takes it under Apache-2.0). `licenses/THIRD-PARTY.txt` holds every crate's
licence texts; `python licenses.py` writes it again after `Cargo.lock` changes.
