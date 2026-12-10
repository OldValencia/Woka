"""PDFium | hayro | MuPDF | Poppler page 1 side by side, one row per document."""
import sys, pathlib
from PIL import Image
ref_dir, eng_dir, out, width = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3], int(sys.argv[4])
def white(p):
    im = Image.open(p).convert("RGBA"); bg = Image.new("RGBA", im.size, "white")
    return Image.alpha_composite(bg, im).convert("RGB")
rows = []
for d in sys.argv[5:]:
    e = "e" + d[1:]
    ims = [white(ref_dir / f"{d}-PDFium-first.png")] + [white(eng_dir / f"{e}-{x}.png") for x in ("hayro", "mupdf", "poppler")]
    w, h = ims[0].size
    row = Image.new("RGB", (w * 4 + 30, h), "#888")
    for i, im in enumerate(ims): row.paste(im.resize((w, h)), (i * (w + 10), 0))
    rows.append(row.resize((width, int(h * width / row.width))))
sheet = Image.new("RGB", (width, sum(r.height + 8 for r in rows)), "black"); y = 0
for r in rows: sheet.paste(r, (0, y)); y += r.height + 8
sheet.save(out)
