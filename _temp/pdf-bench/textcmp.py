"""Compares hayro's glyph text with PDFium's text on page 1 of every file (R111-003).
Usage: python3 -I textcmp.py <hayro-probe> <dir>"""
import collections, pathlib, subprocess, sys, unicodedata
import pypdfium2

def chars(text):
    text = unicodedata.normalize("NFKC", text)
    return collections.Counter(c for c in text if not c.isspace() and c != "�")

probe, folder = sys.argv[1], pathlib.Path(sys.argv[2])
rows = []
for pdf in sorted(folder.glob("*.pdf")):
    try:
        doc = pypdfium2.PdfDocument(str(pdf))
        theirs = doc[0].get_textpage().get_text_range()
    except Exception as error:
        print(f"{pdf.name}\tpdfium failed {error}")
        continue
    run = subprocess.run([probe, "text", str(pdf), "0"], capture_output=True, text=True, timeout=60)
    if run.returncode:
        print(f"{pdf.name}\thayro failed {run.returncode}")
        continue
    a, b = chars(run.stdout), chars(theirs)
    total = sum(a.values()) + sum(b.values())
    if total == 0:
        continue
    score = 2 * sum((a & b).values()) / total
    rows.append(score)
    print(f"{pdf.name}\t{sum(a.values())}\t{sum(b.values())}\t{score:.3f}\t{run.stdout.count(chr(0xfffd))}")
rows.sort()
print(f"pages with text {len(rows)}; >=0.99: {sum(r >= 0.99 for r in rows)}; >=0.95: {sum(r >= 0.95 for r in rows)}; median {rows[len(rows)//2]:.3f}")
