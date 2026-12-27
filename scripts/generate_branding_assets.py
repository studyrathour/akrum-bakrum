#!/usr/bin/env python3
"""
Generates 100% independent Android 18 Beta 2 PC branding assets:
1. GRUB2 theme (1280x720 background.png, selection pill, theme.txt)
2. Android bootanimation.zip (1280x720 30fps, ZIP_STORED uncompressed PNGs)
"""
import math
import os
import zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

REPO_ROOT = Path(__file__).resolve().parent.parent
GRUB_THEME_DIR = REPO_ROOT / "configs" / "grub_theme"
BOOTANIM_OUT = REPO_ROOT / "prebuilt" / "media" / "bootanimation.zip"


def load_font(size: int, bold: bool = False):
    candidates = [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf" if bold
        else "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf" if bold
        else "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    ]
    for p in candidates:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def make_gradient_bg(w: int, h: int) -> Image.Image:
    # Sleek dark-teal radial gradient inspired by #1C6872 / #B1CBD0 (zero CapivaOS branding)
    small_w, small_h = 320, 180
    img = Image.new("RGB", (small_w, small_h))
    px = img.load()
    for y in range(small_h):
        ny = y / small_h
        for x in range(small_w):
            nx = x / small_w
            # Radial glow upper-left + subtle lower-right teal
            d1 = math.hypot((nx - 0.22) * 1.35, ny - 0.20)
            g1 = max(0.0, 1.0 - d1 * 1.55) ** 2.0
            d2 = math.hypot((nx - 0.80) * 1.25, ny - 0.82)
            g2 = max(0.0, 1.0 - d2 * 1.45) ** 2.2
            r = int(min(255, 8 + g1 * 38 + g2 * 20))
            g = int(min(255, 22 + g1 * 96 + g2 * 64))
            b = int(min(255, 26 + g1 * 108 + g2 * 76))
            px[x, y] = (r, g, b)
    return img.resize((w, h), Image.BICUBIC)


def build_grub_theme():
    GRUB_THEME_DIR.mkdir(parents=True, exist_ok=True)
    w, h = 1280, 720
    bg = make_gradient_bg(w, h)
    draw = ImageDraw.Draw(bg, "RGBA")

    # Frosted dark-teal card frame behind menu area
    card = (170, 140, 1110, 600)
    draw.rounded_rectangle(card, radius=28, fill=(14, 30, 34, 175), outline=(177, 203, 208, 70), width=2)

    # Top title accent pill
    f_title = load_font(34, bold=True)
    f_sub = load_font(16, bold=False)
    f_hint = load_font(14, bold=False)
    draw.ellipse((205, 172, 249, 216), fill=(28, 104, 114, 255), outline=(177, 203, 208, 180), width=2)
    draw.text((227, 194), "18", font=load_font(18, bold=True), fill=(255, 255, 255, 255), anchor="mm")
    draw.text((266, 173), "Android 18 Beta 2 PC", font=f_title, fill=(238, 245, 246, 255))
    draw.text((266, 214), "Independent x86_64 Desktop OS  ·  DP21.261204.009", font=f_sub, fill=(177, 203, 208, 220))
    draw.line((205, 250, 1075, 250), fill=(177, 203, 208, 60), width=1)
    draw.text((640, 646), "Use ↑ / ↓ to select  ·  Enter to boot  ·  E to edit kernel flags",
              font=f_hint, fill=(177, 203, 208, 190), anchor="mm")
    bg.save(GRUB_THEME_DIR / "background.png", "PNG")

    # Selection highlight pill (proper GRUB2 3-piece horizontal slice: w + c + e)
    pill_full = Image.new("RGBA", (32, 42), (0, 0, 0, 0))
    sd = ImageDraw.Draw(pill_full)
    sd.rounded_rectangle((0, 1, 31, 40), radius=11, fill=(28, 104, 114, 235), outline=(177, 203, 208, 165), width=1)
    pill_full.crop((0, 0, 12, 42)).save(GRUB_THEME_DIR / "select_w.png", "PNG")
    pill_full.crop((12, 0, 20, 42)).save(GRUB_THEME_DIR / "select_c.png", "PNG")
    pill_full.crop((20, 0, 32, 42)).save(GRUB_THEME_DIR / "select_e.png", "PNG")

    theme_txt = """title-text: ""
desktop-image: "background.png"
desktop-color: "#0A1A1D"
terminal-font: "Fixed Regular 13"
terminal-left: "0"
terminal-top: "0"
terminal-width: "100%"
terminal-height: "100%"

+ boot_menu {
    left = 210
    top = 272
    width = 860
    height = 285
    item_font = "DejaVu Sans Bold 16"
    item_color = "#DCE9EC"
    selected_item_color = "#FFFFFF"
    item_height = 42
    item_padding = 12
    item_spacing = 6
    selected_item_pixmap_style = "select_*.png"
}

+ label {
    id = "__timeout__"
    left = 210
    top = 564
    width = 860
    height = 22
    align = "center"
    text = "Booting automatically in %d seconds..."
    color = "#B1CBD0"
}
"""
    (GRUB_THEME_DIR / "theme.txt").write_text(theme_txt, encoding="utf-8")
    print(f"Generated GRUB2 theme in {GRUB_THEME_DIR}")


def build_bootanimation():
    BOOTANIM_OUT.parent.mkdir(parents=True, exist_ok=True)
    w, h = 1280, 720
    base_bg = make_gradient_bg(w, h)
    f_logo = load_font(62, bold=True)
    f_sub = load_font(22, bold=False)

    def render_frame(alpha_text: float, arc_deg: float, pulse: float) -> Image.Image:
        img = base_bg.copy().convert("RGBA")
        overlay = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        d = ImageDraw.Draw(overlay)
        cx, cy = w // 2, h // 2 - 22

        # Outer frosted ring
        r_ring = 86
        a_ring = int(95 * alpha_text)
        d.ellipse((cx - r_ring, cy - r_ring, cx + r_ring, cy + r_ring),
                  fill=(18, 44, 50, int(130 * alpha_text)),
                  outline=(177, 203, 208, a_ring), width=5)
        # Spinning teal arc
        arc_box = (cx - r_ring, cy - r_ring, cx + r_ring, cy + r_ring)
        d.arc(arc_box, start=arc_deg, end=arc_deg + 108,
              fill=(177, 203, 208, int(245 * alpha_text)), width=6)
        d.arc(arc_box, start=arc_deg + 180, end=arc_deg + 225,
              fill=(28, 104, 114, int(255 * alpha_text)), width=6)

        # Inner emblem
        glow = int(12 + 10 * pulse)
        d.ellipse((cx - 56, cy - 56, cx + 56, cy + 56),
                  fill=(28, 104, 114, int((195 + glow) * alpha_text)))
        d.text((cx, cy - 1), "18", font=f_logo,
               fill=(255, 255, 255, int(255 * alpha_text)), anchor="mm")

        # Wordmark + subtitle
        d.text((cx, cy + 132), "Android 18 Beta 2 PC",
               font=load_font(34, bold=True),
               fill=(238, 245, 246, int(255 * alpha_text)), anchor="mm")
        d.text((cx, cy + 170), "akrum-bakrum  ·  x86_64 Desktop Edition",
               font=f_sub,
               fill=(177, 203, 208, int(205 * alpha_text)), anchor="mm")

        return Image.alpha_composite(img, overlay).convert("RGB")

    # Build uncompressed ZIP (Android BootAnimation requires ZIP_STORED)
    with zipfile.ZipFile(BOOTANIM_OUT, "w", compression=zipfile.ZIP_STORED) as zf:
        desc = "1280 720 30\np 1 0 part0\np 0 0 part1\n"
        zf.writestr("desc.txt", desc)

        import io
        # part0: smooth fade-in (20 frames)
        for i in range(20):
            t = (i + 1) / 20.0
            im = render_frame(t, i * 8.0, 0.0)
            buf = io.BytesIO()
            im.save(buf, format="PNG", optimize=False)
            zf.writestr(f"part0/{i:05d}.png", buf.getvalue())

        # part1: seamless 360-degree loop (36 frames)
        for i in range(36):
            deg = i * 10.0
            pulse = 0.5 + 0.5 * math.sin(i * 2.0 * math.pi / 36.0)
            im = render_frame(1.0, deg, pulse)
            buf = io.BytesIO()
            im.save(buf, format="PNG", optimize=False)
            zf.writestr(f"part1/{i:05d}.png", buf.getvalue())

    print(f"Generated {BOOTANIM_OUT} ({BOOTANIM_OUT.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    build_grub_theme()
    build_bootanimation()
