# TEMPORARY — R111-003 measurement tools

Native programs and scripts behind the "Linux cloud session" results in
[R111-003](../../docs/features/pending/release-1.1.1/tickets/R111-003-pdf-engine-recheck.md). They
are not part of Woka and never ship; they go when `_temp/` is deleted.

| file | what it does |
|---|---|
| `pdfium_bench.c` | PDFium: open, render the first N pages at 144 DPI with forms, print times as TSV |
| `crashstep.c` | PDFium: print each step before it runs, to find where a file kills the process |
| `hayro-bench/` | hayro 0.10: the same as `pdfium_bench`, in Rust; `cargo build --release` |
| `engines.py` | runs PDFium, hayro, `mutool draw` and `pdftoppm` over a folder; `engines.tsv` and page-1 PNGs |
| `fidelity.py` | share of page-1 pixels differing from PDFium's (the probe's `*-PDFium-first.png`) |
| `montage.py`, `montage4.py` | side-by-side sheets for checking by eye |

Build on Linux, against `_temp/pdf-corpus/pdfium/pdfium-linux-x64.tgz` unpacked to `$P`:

    gcc -O2 -I$P/include pdfium_bench.c -L$P/lib -lpdfium -Wl,-rpath,$P/lib -o pdfium_bench
    (cd hayro-bench && cargo build --release)
    python3 engines.py <corpus folder> <out folder> 20

On Windows, `pdfium_bench.c` builds with MSVC against `pdfium.dll.lib` (`cl /O2 /I<include>
pdfium_bench.c pdfium.dll.lib`); `clock_gettime` needs replacing with `QueryPerformanceCounter`.
`engines.py` has the Linux paths of the cloud session at its top; change them.
