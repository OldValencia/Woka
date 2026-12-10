"""Side by side: PDFBox | PDFium | difference (red where any channel differs by > 32), scaled to a width."""
import sys
from PIL import Image, ImageChops
png, out, width = sys.argv[1], sys.argv[2], int(sys.argv[3])
labels = sys.argv[4:]
rows = []
for label in labels:
    a = Image.open(f"{png}/{label}-PDFBox-first.png").convert("RGBA")
    b = Image.open(f"{png}/{label}-PDFium-first.png").convert("RGBA")
    white = lambda im: Image.alpha_composite(Image.new("RGBA", im.size, "white"), im).convert("RGB")
    a, b = white(a), white(b.resize(a.size))
    diff = ImageChops.difference(a, b).point(lambda v: 255 if v > 32 else 0).convert("L")
    red = Image.new("RGB", a.size, "white"); red.paste((220, 0, 0), mask=diff)
    row = Image.new("RGB", (a.width * 3 + 20, a.height), "#888")
    for i, im in enumerate((a, b, red)): row.paste(im, (i * (a.width + 10), 0))
    scale = width / row.width
    rows.append(row.resize((width, max(1, int(row.height * scale)))))
sheet = Image.new("RGB", (width, sum(r.height for r in rows) + 8 * len(rows)), "black")
y = 0
for r in rows: sheet.paste(r, (0, y)); y += r.height + 8
sheet.save(out)
