"""Puts phone screenshots into 1080 x 1920 Google Play frames with a caption (Play allows at most 2:1; phones are taller).
   python3 distribution/screenshots/frame.py <folder with the raw screenshots>"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
FONT = str(ROOT / "designsystem/src/commonMain/composeResources/font/manrope.ttf")
OUT = Path(__file__).resolve().parent
# raw file (time in its name), caption, in the order the store shows them
SHOTS = [
    ("160326", "See what's left to spend"),
    ("160354", "Know where you stand, every day"),
    ("160222", "Add an expense in seconds"),
    ("160442", "See where the money went"),
    ("160541", "Budgets for the month and each category"),
    ("160606", "All your money in one place"),
    ("160511", "Your month and your year, at a glance"),
]
W, H, TOP = 1080, 1920, 330
teal, cream, amber = (14, 90, 94), (250, 246, 236), (242, 190, 92)

def font(size, weight):
    f = ImageFont.truetype(FONT, size)
    try: f.set_variation_by_axes([weight])
    except Exception: pass
    return f

def wrap(draw, text, f, width):
    lines, line = [], ""
    for word in text.split():
        test = f"{line} {word}".strip()
        if draw.textlength(test, font=f) <= width: line = test
        else: lines.append(line); line = word
    return lines + [line]

raw = Path(sys.argv[1])
for n, (stamp, caption) in enumerate(SHOTS, 1):
    shot = Image.open(next(raw.glob(f"*{stamp}*.png"))).convert("RGB")
    page = Image.new("RGB", (W, H), teal)
    draw = ImageDraw.Draw(page)
    f = font(62, 800)
    lines = wrap(draw, caption, f, W - 160)
    if len(lines) == 2:  # two even lines, not one long and one word
        words = caption.split()
        lines = min(([" ".join(words[:i]), " ".join(words[i:])] for i in range(1, len(words))),
                    key=lambda pair: max(draw.textlength(part, font=f) for part in pair))
    y = (TOP - len(lines) * 76) // 2 + 20
    for line in lines:
        draw.text(((W - draw.textlength(line, font=f)) / 2, y), line, font=f, fill=cream); y += 76
    h = H - TOP - 40; w = round(shot.width * h / shot.height)
    shot = shot.resize((w, h), Image.LANCZOS)
    mask = Image.new("L", (w, h), 0); ImageDraw.Draw(mask).rounded_rectangle((0, 0, w - 1, h - 1), 44, fill=255)
    x = (W - w) // 2
    ImageDraw.Draw(page).rounded_rectangle((x - 8, TOP - 8, x + w + 7, TOP + h + 7), 52, fill=(10, 66, 69))
    page.paste(shot, (x, TOP), mask)
    page.save(OUT / f"phone-{n}.png", optimize=True)
    print(f"phone-{n}.png  {caption}")
