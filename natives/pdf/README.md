# woka_pdf — Woka's PDF worker

A small Rust program that opens PDFs with [hayro](https://github.com/LaurenzV/hayro) and draws
regions of their pages on request. Woka starts it on first use and talks to it over its standard
input and output (R111-101, `docs/features/pending/release-1.1.1/pdf-reader/`).

**Why a process and not a library inside Woka** (the umbrella's "Reading in a worker process"):

- A failure in the engine cannot end Woka. A panic is caught here and answered `PANIC`; an abort, a
  stack overflow or running out of memory end this process only, and Woka starts a new one.
- Memory comes back: hayro's cache is not returned to the system while a document stays open
  (R111-003), and ending the worker returns all of it.
- A slow page is cancelled by ending the worker.
- Nothing native enters the JVM or the GraalVM image.

## Protocol

All integers little-endian. One request in, one reply out, in order; one request at a time.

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
| 0 `OK` | done | `HELLO`: `u32 protocol` (1) · `u32 n` + UTF-8 engine (`hayro 0.10.0`). `OPEN`: `u32 pages` · per page `f32 width` `f32 height`, points, rotation applied. `RENDER`: `width × height × 4` bytes RGBA8, premultiplied, rows top-down, on white paper. `CLOSE`: empty |
| 1 `PASSWORD` | the document needs a password, or this one is wrong | — |
| 2 `INVALID` | not a PDF hayro reads | — |
| 3 `IO` | the path cannot be read | — |
| 4 `BAD_REQUEST` | unknown op, doc or page; a size, scale or frame out of bounds | — |
| 5 `PANIC` | hayro panicked; the worker has closed that document | — |

`doc` is the caller's number; `OPEN` on a `doc` already open replaces it. `RENDER` draws the page at
`scale` pixels per point and returns the `width × height` window whose top-left corner is
(`left`, `top`) in those pixels, so a tile of a deep zoom is the same call as a whole page.

Bounds: a request ≤ 64 KiB; `scale` finite, > 0, ≤ 64; `width × height` ≤ 16 777 216 (a
4096 × 4096 tile, 64 MB), so the caller tiles anything larger. The process exits 0 when its input
ends between frames, 2 on a frame it cannot read (the two sides are out of step), 3 if its thread
could not start. stderr carries one line per panic and nothing else.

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
passwords) on 2026-12-10. **The committed `woka_pdf.exe` is a cross build** from that Linux session
(`x86_64-pc-windows-gnu`, imports only Windows system DLLs, GUI subsystem); `build.ps1` replaces it
with the MSVC build, which has not been run yet. macOS has not been built.

## Licences

hayro is MIT OR Apache-2.0. `woka_pdf` is built from 79 crates under MIT, Apache-2.0, BSD-3-Clause,
Zlib and Unicode-3.0, all compatible with Woka's MIT. `licenses/THIRD-PARTY.txt` holds every crate's
licence texts; `python licenses.py` writes it again after `Cargo.lock` changes.
