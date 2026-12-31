#!/usr/bin/env python3
"""Generate synthetic screenshots for benchmark seeding.

Creates N small JPEGs with receipt / chat / note / code style text
so SnapSort's scan -> OCR -> classify pipeline indexes them across
folders, giving the macrobenchmarks a realistic library.

Usage:
    pip install Pillow
    python3 scripts/generate_screenshots.py --count 5000 --out ./seeded
    adb push ./seeded/. /sdcard/DCIM/Screenshots/

Then open SnapSort, grant photo access, and let the first scan
finish before running :benchmark benchmarks.
"""

import argparse
import random
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFont
except ImportError:
    sys.exit("Pillow is required: pip install Pillow")

WIDTH, HEIGHT = 720, 1280

RECEIPT_LINES = [
    "RECEIPT", "ZEBRA MARKET", "TOTAL ETB {amount}", "Thank you for shopping",
]
CHAT_LINES = [
    "Chat with Alem", "Hi, did you send the file?", "Yes, check your mail",
    "Great, thanks!",
]
NOTE_LINES = [
    "Shopping list", "Coffee", "Teff flour", "Berbere", "Milk",
]
CODE_LINES = [
    "Your code is {code}", "Valid for 10 minutes", "Do not share it",
]
TRANSFER_LINES = [
    "Transfer complete", "Amount ETB {amount}", "To Selam T.", "Ref {code}",
]
TEMPLATES = [RECEIPT_LINES, CHAT_LINES, NOTE_LINES, CODE_LINES, TRANSFER_LINES]
HEADERS = ["#6D28D9", "#2563EB", "#059669", "#D97706", "#DC2626"]


def load_font(size: int):
    for name in ("DejaVuSans-Bold.ttf", "DejaVuSans.ttf", "Arial.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default()


def render(index: int, rng: random.Random, out_dir: Path) -> Path:
    template = rng.choice(TEMPLATES)
    header = rng.choice(HEADERS)
    amount = rng.randint(50, 9999)
    code = "".join(rng.choice("0123456789") for _ in range(6))

    img = Image.new("RGB", (WIDTH, HEIGHT), "white")
    draw = ImageDraw.Draw(img)
    draw.rectangle([0, 0, WIDTH, 140], fill=header)
    draw.rectangle([40, 45, 200, 95], fill="white")

    font = load_font(44)
    y = 240
    for raw in template:
        line = raw.format(amount=amount, code=code)
        draw.text((48, y), line, fill="#111111", font=font)
        y += 84
    # Pseudo body lines so images differ byte-wise beyond the text.
    for i in range(6):
        w = rng.randint(220, 600)
        draw.rectangle([48, y + i * 52, 48 + w, y + i * 52 + 22], fill="#D4D4D8")

    path = out_dir / f"Screenshot_bench_{index:05d}.jpg"
    img.save(path, "JPEG", quality=82)
    return path


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--count", type=int, default=5000)
    parser.add_argument("--out", type=Path, default=Path("./seeded"))
    parser.add_argument("--seed", type=int, default=42)
    args = parser.parse_args()

    args.out.mkdir(parents=True, exist_ok=True)
    rng = random.Random(args.seed)
    for i in range(1, args.count + 1):
        render(i, rng, args.out)
        if i % 500 == 0:
            print(f"  {i}/{args.count}")
    print(f"Wrote {args.count} screenshots to {args.out}")
    print("Push with: adb push " + str(args.out) + "/. /sdcard/DCIM/Screenshots/")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
