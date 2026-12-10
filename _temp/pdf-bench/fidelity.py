"""Share of page-1 pixels differing by > 32 on any channel, each engine against PDFium, on white."""
import sys, pathlib
from PIL import Image, ImageChops
ref_dir, eng_dir, labels = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3]
def white(p):
    im = Image.open(p).convert("RGBA"); bg = Image.new("RGBA", im.size, "white")
    return Image.alpha_composite(bg, im).convert("RGB")
print("doc\tfile\thayro\tmupdf\tpoppler")
for line in open(labels):
    d, name = line.rstrip("\n").split("\t"); e = "e" + d[1:]
    ref = white(ref_dir / f"{d}-PDFium-first.png"); out = []
    for eng in ("hayro", "mupdf", "poppler"):
        p = eng_dir / f"{e}-{eng}.png"
        if not p.exists(): out.append("missing"); continue
        im = white(p)
        if abs(im.width - ref.width) > 2 or abs(im.height - ref.height) > 2: out.append(f"size {im.size}"); continue
        im = im.resize(ref.size)
        diff = ImageChops.difference(ref, im).convert("L").point(lambda v: 255 if v > 32 else 0)
        out.append("%.2f" % (sum(1 for v in diff.getdata() if v) * 100 / (ref.width * ref.height)))
    print(d, name, *out, sep="\t")
