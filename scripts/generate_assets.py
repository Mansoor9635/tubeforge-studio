"""Generate multi-resolution Windows .ico asset for TubeForge Studio."""

from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw


def build_icon_image(size: int = 256) -> Image.Image:
    """Render TubeForge Studio gradient rounded badge with dark play triangle."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    margin = int(size * 0.06)
    rect_top = int(size * 0.12)
    rect_bottom = size - rect_top
    radius = int(size * 0.22)

    # Create diagonal cyan (#38BDF8) -> indigo (#818CF8) gradient mask
    grad = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    grad_px = grad.load()
    c1 = (56, 189, 248)
    c2 = (129, 140, 248)
    for y in range(size):
        for x in range(size):
            t = (x + y) / (2 * max(1, size - 1))
            r = int(c1[0] + (c2[0] - c1[0]) * t)
            g = int(c1[1] + (c2[1] - c1[1]) * t)
            b = int(c1[2] + (c2[2] - c1[2]) * t)
            grad_px[x, y] = (r, g, b, 255)

    mask = Image.new("L", (size, size), 0)
    mask_draw = ImageDraw.Draw(mask)
    mask_draw.rounded_rectangle(
        [margin, rect_top, size - margin, rect_bottom],
        radius=radius,
        fill=255,
    )
    img.paste(grad, (0, 0), mask)

    # Play triangle in #0B0F19
    draw = ImageDraw.Draw(img)
    p1 = (int(size * 0.40), int(size * 0.34))
    p2 = (int(size * 0.69), int(size * 0.50))
    p3 = (int(size * 0.40), int(size * 0.66))
    draw.polygon([p1, p2, p3], fill=(11, 15, 25, 255))
    return img


def main() -> None:
    root = Path(__file__).resolve().parent.parent
    assets_dir = root / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)
    ico_path = assets_dir / "tubeforge.ico"
    base = build_icon_image(512)
    base.save(
        ico_path,
        format="ICO",
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)],
    )
    print(f"Generated {ico_path}")

    # PWA web app icons
    static_dir = root / "static"
    static_dir.mkdir(parents=True, exist_ok=True)
    for size in (192, 512):
        out = static_dir / f"icon-{size}.png"
        base.resize((size, size), Image.Resampling.LANCZOS).save(out, format="PNG")
        print(f"Generated {out}")

    # Android launcher mipmap icons
    res_dir = root / "android" / "app" / "src" / "main" / "res"
    android_sizes = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    for folder, size in android_sizes.items():
        target_dir = res_dir / folder
        target_dir.mkdir(parents=True, exist_ok=True)
        out = target_dir / "ic_launcher.png"
        base.resize((size, size), Image.Resampling.LANCZOS).save(out, format="PNG")
        print(f"Generated {out}")


if __name__ == "__main__":
    main()
