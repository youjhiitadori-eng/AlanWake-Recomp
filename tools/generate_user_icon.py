#!/usr/bin/env python3
"""Generate a WakeDroid adaptive launcher foreground from user-owned artwork."""
from pathlib import Path
import sys

root = Path(__file__).resolve().parents[1]
source = root / "app/src/main/assets/alanwake/character_alan.png"
out_dir = root / "app/src/main/res/drawable-nodpi"
out = out_dir / "aw_icon_character.png"
if not source.is_file():
    print("character_alan.png absent; keeping the built-in AW placeholder")
    raise SystemExit(0)

try:
    from PIL import Image, ImageDraw, ImageFilter
except ImportError:
    print("Pillow is required: python3 -m pip install Pillow", file=sys.stderr)
    raise SystemExit(2)

size = 432
photo = Image.open(source).convert("RGB")
side = min(photo.size)
left = (photo.width - side) // 2
top = (photo.height - side) // 2
photo = photo.crop((left, top, left + side, top + side)).resize((size, size), Image.Resampling.LANCZOS)
mask = Image.new("L", (size, size), 0)
ImageDraw.Draw(mask).ellipse((30, 30, size - 30, size - 30), fill=255)
canvas = Image.new("RGBA", (size, size), (5, 6, 7, 255))
portrait = photo.convert("RGBA")
portrait.putalpha(mask)
canvas.alpha_composite(portrait)
glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
gd = ImageDraw.Draw(glow)
gd.ellipse((22, 22, size - 22, size - 22), outline=(255, 211, 106, 170), width=18)
glow = glow.filter(ImageFilter.GaussianBlur(12))
canvas.alpha_composite(glow)
draw = ImageDraw.Draw(canvas)
draw.ellipse((30, 30, size - 30, size - 30), outline=(255, 211, 106, 255), width=9)
draw.ellipse((42, 42, size - 42, size - 42), outline=(123, 23, 27, 255), width=3)
out_dir.mkdir(parents=True, exist_ok=True)
canvas.save(out, "PNG")
for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
    xml = root / "app/src/main/res/mipmap-anydpi-v26" / name
    data = xml.read_text(encoding="utf-8")
    data = data.replace('@drawable/aw_icon_foreground', '@drawable/aw_icon_character')
    xml.write_text(data, encoding="utf-8")
print(f"Generated circular character icon: {out}")
