"""Builds docs/showcase.png: three app screenshots in phone frames on a brand background.

Usage (from the Gradle root): python -I tools/make_showcase.py
Also writes docs/social-preview.png (1280x640).
With --themes it only builds docs/themes.png: dark and light rows of Home, History, Ticket and Settings
from docs/screenshots/themes/{dark,light}-<screen>.png.
Inputs: docs/screenshots/03-home.png, 04-measure.png, 06-ticket.png (emulator captures, 1080x2400).
Fonts: Bahnschrift / Segoe UI from Windows, falling back to Pillow's default font.
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "docs" / "screenshots"
OUT = ROOT / "docs" / "showcase.png"

W, H = 2400, 1350
GRAPHITE = (16, 18, 20)
GRAPHITE_2 = (24, 27, 30)
LIME = (198, 255, 61)
TEXT = (242, 244, 245)
TEXT_2 = (154, 163, 171)


def font(names, size):
    for name in names:
        for folder in (Path("C:/Windows/Fonts"), Path("/usr/share/fonts/truetype/dejavu")):
            p = folder / name
            if p.exists():
                return ImageFont.truetype(str(p), size)
    return ImageFont.load_default(size)


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius=radius, fill=255)
    return mask


def phone(shot: Image.Image, height: int) -> Image.Image:
    """Screenshot inside a dark bezel with rounded corners and a soft shadow."""
    ratio = shot.width / shot.height
    screen_h = height - 36
    screen_w = int(screen_h * ratio)
    screen = shot.convert("RGB").resize((screen_w, screen_h), Image.LANCZOS)
    bezel = 18
    body_w, body_h = screen_w + 2 * bezel, screen_h + 2 * bezel
    pad = 60
    canvas = Image.new("RGBA", (body_w + 2 * pad, body_h + 2 * pad), (0, 0, 0, 0))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([pad, pad + 24, pad + body_w, pad + body_h + 24], radius=78, fill=(0, 0, 0, 170))
    canvas = Image.alpha_composite(canvas, shadow.filter(ImageFilter.GaussianBlur(34)))
    body = Image.new("RGBA", (body_w, body_h), (8, 9, 10, 255))
    ImageDraw.Draw(body).rounded_rectangle([0, 0, body_w - 1, body_h - 1], radius=78, outline=(58, 62, 66, 255), width=3)
    body.putalpha(rounded_mask((body_w, body_h), 78))
    body.paste(screen, (bezel, bezel), rounded_mask((screen_w, screen_h), 62))
    canvas.alpha_composite(body, (pad, pad))
    return canvas


def background() -> Image.Image:
    bg = Image.new("RGBA", (W, H), GRAPHITE + (255,))
    grid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(grid)
    for x in range(0, W, 60):  # faint blueprint grid (composited, ImageDraw does not blend alpha)
        d.line([(x, 0), (x, H)], fill=(255, 255, 255, 10))
    for y in range(0, H, 60):
        d.line([(0, y), (W, y)], fill=(255, 255, 255, 10))
    bg = Image.alpha_composite(bg, grid)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse([1300, 200, 2300, 1200], fill=LIME + (45,))
    bg = Image.alpha_composite(bg, glow.filter(ImageFilter.GaussianBlur(220)))
    return bg


def main():
    bg = background()
    d = ImageDraw.Draw(bg)
    title = font(["bahnschrift.ttf", "segoeuib.ttf", "DejaVuSans-Bold.ttf"], 92)
    body = font(["segoeui.ttf", "DejaVuSans.ttf"], 34)
    small = font(["segoeuib.ttf", "DejaVuSans-Bold.ttf"], 26)

    x0 = 120
    d.text((x0, 150), "VOLUMETRA", font=small, fill=LIME)
    d.text((x0, 205), "Measure parcels", font=title, fill=TEXT)
    d.text((x0, 310), "in seconds.", font=title, fill=TEXT)
    lines = [
        "L × W × H, volume and volumetric weight",
        "from the phone camera. On-device 3D with",
        "ARCore Depth + IMU, LiteRT NPU → GPU → CPU,",
        "and a pipeline that adapts to temperature.",
    ]
    for i, line in enumerate(lines):
        d.text((x0, 450 + i * 50), line, font=body, fill=TEXT_2)

    chips = ["Kotlin · Compose", "ARCore Raw Depth", "LiteRT NPU", "No network permission"]
    cx, cy = x0, 690
    for chip in chips:
        w = d.textlength(chip, font=small) + 44
        if cx + w > 960:
            cx, cy = x0, cy + 72
        d.rounded_rectangle([cx, cy, cx + w, cy + 56], radius=28, outline=(70, 76, 82), width=2)
        d.text((cx + 22, cy + 12), chip, font=small, fill=TEXT)
        cx += w + 16

    d.text((x0, 1180), "Built for couriers, warehouses and online shops.", font=small, fill=TEXT_2)

    shots = [("03-home.png", 940), ("04-measure.png", 1160), ("06-ticket.png", 940)]
    frames = [phone(Image.open(SHOTS / name), h) for name, h in shots]
    # Centre phone larger and in front.
    positions = [(960, 240), (1400, 60), (1830, 240)]
    for idx in (0, 2, 1):
        f = frames[idx]
        bg.alpha_composite(f, positions[idx])
    OUT.parent.mkdir(parents=True, exist_ok=True)
    bg.convert("RGB").save(OUT, optimize=True)
    print(f"Saved {OUT} ({W}x{H})")




def social_preview():
    """docs/social-preview.png (1280x640) for the GitHub repository card: crop of the showcase."""
    src = Image.open(OUT)
    top = 55
    card = src.crop((0, top, W, top + W // 2)).resize((1280, 640), Image.LANCZOS)
    path = OUT.parent / "social-preview.png"
    card.save(path, optimize=True)
    print(f"Saved {path} (1280x640)")


THEME_SCREENS = [("home", "Home"), ("history", "History"), ("ticket", "Ticket"), ("settings", "Settings")]


def themes(width: int = 1800):
    """docs/themes.png: one row per theme (dark, light) with the same four screens side by side."""
    shots_dir = SHOTS / "themes"
    phone_h = 900
    rows = [("dark", "Dark"), ("light", "Light")]
    frames = {
        (theme, screen): phone(Image.open(shots_dir / f"{theme}-{screen}.png"), phone_h)
        for theme, _ in rows
        for screen, _ in THEME_SCREENS
    }
    fw, fh = next(iter(frames.values())).size
    label_w, top, gap = 230, 170, 10
    cw = label_w + len(THEME_SCREENS) * (fw + gap) + 40
    ch = top + len(rows) * fh + 40
    bg = Image.new("RGBA", (cw, ch), GRAPHITE + (255,))
    d = ImageDraw.Draw(bg)
    title = font(["bahnschrift.ttf", "segoeuib.ttf", "DejaVuSans-Bold.ttf"], 64)
    small = font(["segoeuib.ttf", "DejaVuSans-Bold.ttf"], 30)
    d.text((60, 50), "Volumetra 0.2.0 · light and dark themes", font=title, fill=TEXT)
    for c, (_, name) in enumerate(THEME_SCREENS):
        x = label_w + c * (fw + gap)
        d.text((x + fw / 2 - d.textlength(name, font=small) / 2, top - 10), name, font=small, fill=TEXT_2)
    for r, (theme, name) in enumerate(rows):
        y = top + r * fh
        d.text((60, y + fh / 2 - 20), name.upper(), font=small, fill=LIME)
        for c, (screen, _) in enumerate(THEME_SCREENS):
            bg.alpha_composite(frames[(theme, screen)], (label_w + c * (fw + gap), y))
    out = bg.convert("RGB")
    out = out.resize((width, round(out.height * width / out.width)), Image.LANCZOS)
    path = ROOT / "docs" / "themes.png"
    out.save(path, optimize=True)
    print(f"Saved {path} ({out.width}x{out.height})")


if __name__ == "__main__":
    if "--themes" in sys.argv:
        themes()
    else:
        main()
        social_preview()
