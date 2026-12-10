"""Runs PDFium, hayro, MuPDF and Poppler over a corpus: wall time, in-process page times, crashes, page-1 PNGs."""
import os, re, subprocess, sys, time, pathlib, statistics
corpus, out, max_pages = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3]
png = out / "png"; png.mkdir(parents=True, exist_ok=True)
T = "/home/user/pdf-work/tools"
HAYRO = "/home/user/pdf-work/hayro-bench/target/release/hayro-bench"
def engines(f, label, n):
    last = str(n)
    return {
        "pdfium": [f"{T}/pdfium_bench", f, last],
        "hayro": [HAYRO, f, last],
        "mupdf": ["mutool", "draw", "-q", "-r", "144", "-s", "t", "-o", "/dev/shm/bench-%d.ppm", f, f"1-{n}"],
        "poppler": ["pdftoppm", "-r", "144", "-f", "1", "-l", last, f, "/dev/shm/bench-pop"],
    }
def pages_of(f):
    r = subprocess.run(["qpdf", "--show-npages", f], capture_output=True, text=True)
    try: return int(r.stdout.strip())
    except ValueError: return None
files = sorted([p for p in corpus.iterdir() if p.suffix.lower() == ".pdf"], key=lambda p: p.name.lower())
rows = ["doc\tfile\tengine\tpages_rendered\trc\twall_ms\tpage_ms_mean\tnote"]
for i, path in enumerate(files):
    label = "e%02d" % (i + 1)
    count = pages_of(str(path)) or int(max_pages)
    n = max(1, min(int(max_pages), count))
    for name, cmd in engines(str(path), label, n).items():
        best, rc, out_text = None, 0, ""
        for _ in range(2):
            t = time.monotonic()
            try:
                r = subprocess.run(cmd, capture_output=True, text=True, timeout=300)
                rc, out_text = r.returncode, r.stdout + r.stderr
            except subprocess.TimeoutExpired:
                rc, out_text = "timeout", ""
            ms = (time.monotonic() - t) * 1e3
            best = ms if best is None else min(best, ms)
            if rc != 0: break
        times = [float(x) for x in re.findall(r"^page\t\d+\t([\d.]+)", out_text, re.M)]
        if name == "mupdf":
            times = [float(x) for x in re.findall(r"^page \S+ \d+ (\d+)ms", out_text, re.M)]
        mean = "%.1f" % statistics.mean(times) if times else ""
        note = ""
        if isinstance(rc, int) and rc < 0: note = "signal %d" % -rc
        elif rc == 133 or rc == 134 or rc == 139: note = "crash"
        elif rc not in (0,): note = str(rc)
        errs = [l for l in out_text.splitlines() if re.search(r"error|warning", l, re.I) and "ICC support is not available" not in l]
        if errs and not note: note = "%d warnings/errors" % len(errs)
        rows.append(f"{label}\t{path.name}\t{name}\t{n}\t{rc}\t{best:.0f}\t{mean}\t{note}")
    # page 1 PNGs, outside the timed runs
    subprocess.run([HAYRO, str(path), "1", str(png / f"{label}-hayro.png")], capture_output=True, timeout=300)
    subprocess.run(["mutool", "draw", "-q", "-r", "144", "-o", str(png / f"{label}-mupdf.png"), str(path), "1"], capture_output=True, timeout=300)
    subprocess.run(["pdftoppm", "-r", "144", "-f", "1", "-l", "1", "-png", "-singlefile", str(path), str(png / f"{label}-poppler")], capture_output=True, timeout=300)
    print(label, path.name, flush=True)
(out / "engines.tsv").write_text("\n".join(rows) + "\n")
