import argparse
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT_DIR = Path(__file__).resolve().parent.parent
SOURCE_ICON = ROOT_DIR / "docs" / "assets" / "nuevo-icono.webp"
RES_DIR = ROOT_DIR / "app" / "src" / "main" / "res"

ADAPTIVE_DENSITIES = {
    "mipmap-mdpi": 108,
    "mipmap-hdpi": 162,
    "mipmap-xhdpi": 216,
    "mipmap-xxhdpi": 324,
    "mipmap-xxxhdpi": 432,
}

BG_INNER_RGB = (35, 96, 118)   # #236076
BG_OUTER_RGB = (23, 70, 88)    # #174658


def extract_ball_rgba(source_path: Path) -> Image.Image:
    src = Image.open(source_path).convert("RGB")
    w, h = src.size
    pixels = src.load()

    margin = int(min(w, h) * 0.08)
    min_x, min_y = w, h
    max_x, max_y = 0, 0

    for y in range(margin, h - margin):
        for x in range(margin, w - margin):
            r, g, b = pixels[x, y]
            if (r + g + b) < 90 or (r > 200 and g > 200 and b > 200):
                if x < min_x:
                    min_x = x
                if x > max_x:
                    max_x = x
                if y < min_y:
                    min_y = y
                if y > max_y:
                    max_y = y

    if max_x <= min_x or max_y <= min_y:
        raise RuntimeError(f"No se pudo detectar el balón en {source_path}")

    cx = (min_x + max_x) / 2.0
    cy = (min_y + max_y) / 2.0
    radius = ((max_x - min_x) + (max_y - min_y)) / 4.0

    # Supermuestreo 4x en máscara circular para recortar sin halo azulado
    crop_half = int(math.ceil(radius)) + 2
    box = (
        int(round(cx)) - crop_half,
        int(round(cy)) - crop_half,
        int(round(cx)) + crop_half,
        int(round(cy)) + crop_half,
    )
    cropped = src.crop(box).convert("RGBA")
    cw, ch = cropped.size

    scale = 4
    mask_hi = Image.new("L", (cw * scale, ch * scale), 0)
    draw = ImageDraw.Draw(mask_hi)
    local_cx = (cx - box[0]) * scale
    local_cy = (cy - box[1]) * scale
    mask_r = (radius - 1.5) * scale
    draw.ellipse(
        (local_cx - mask_r, local_cy - mask_r, local_cx + mask_r, local_cy + mask_r),
        fill=255,
    )
    mask = mask_hi.filter(ImageFilter.GaussianBlur(radius=1.5)).resize(
        (cw, ch), Image.Resampling.LANCZOS
    )
    cropped.putalpha(mask)
    return cropped


def make_radial_gradient(width: int, height: int, center_x_ratio: float, center_y_ratio: float) -> Image.Image:
    base_w = max(64, width // 4)
    base_h = max(36, height // 4)
    cx = base_w * center_x_ratio
    cy = base_h * center_y_ratio
    max_dist = math.hypot(max(cx, base_w - cx), max(cy, base_h - cy)) * 0.92

    buf = bytearray(base_w * base_h * 4)
    idx = 0
    for y in range(base_h):
        dy = y - cy
        for x in range(base_w):
            t = min(1.0, math.hypot(x - cx, dy) / max_dist)
            # Curva suave para transicionar hacia el borde azul petróleo oscuro
            t_smooth = t * t * (3.0 - 2.0 * t)
            buf[idx] = int(round(BG_INNER_RGB[0] + (BG_OUTER_RGB[0] - BG_INNER_RGB[0]) * t_smooth))
            buf[idx + 1] = int(round(BG_INNER_RGB[1] + (BG_OUTER_RGB[1] - BG_INNER_RGB[1]) * t_smooth))
            buf[idx + 2] = int(round(BG_INNER_RGB[2] + (BG_OUTER_RGB[2] - BG_INNER_RGB[2]) * t_smooth))
            buf[idx + 3] = 255
            idx += 4

    small = Image.frombytes("RGBA", (base_w, base_h), bytes(buf))
    return small.resize((width, height), Image.Resampling.BICUBIC)


def generate_adaptive_foregrounds(ball_rgba: Image.Image) -> None:
    for folder, canvas_px in ADAPTIVE_DENSITIES.items():
        out_dir = RES_DIR / folder
        out_dir.mkdir(parents=True, exist_ok=True)
        canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
        ball_size = int(round(canvas_px * 0.56))
        resized_ball = ball_rgba.resize((ball_size, ball_size), Image.Resampling.LANCZOS)
        offset = (canvas_px - ball_size) // 2
        canvas.alpha_composite(resized_ball, dest=(offset, offset))
        canvas.save(out_dir / "ic_launcher_foreground.webp", format="WEBP", lossless=True, method=6)


def load_bold_font(size: int) -> ImageFont.FreeTypeFont:
    candidates = [
        Path("C:/Windows/Fonts/segoeuib.ttf"),
        Path("C:/Windows/Fonts/arialbd.ttf"),
    ]
    for path in candidates:
        if path.exists():
            return ImageFont.truetype(str(path), size=size)
    return ImageFont.load_default()


def generate_tv_banner(ball_rgba: Image.Image) -> None:
    # Render a 4x (1280x720) para máxima nitidez al reducir a 320x180
    w, h = 1280, 720
    canvas = make_radial_gradient(w, h, center_x_ratio=0.30, center_y_ratio=0.50)

    ball_size = 400
    ball_x = 124
    ball_y = (h - ball_size) // 2

    shadow = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    shadow_draw = ImageDraw.Draw(shadow)
    shadow_draw.ellipse(
        (ball_x + 6, ball_y + 18, ball_x + ball_size + 6, ball_y + ball_size + 18),
        fill=(0, 0, 0, 95),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(radius=18))
    canvas.alpha_composite(shadow)

    resized_ball = ball_rgba.resize((ball_size, ball_size), Image.Resampling.LANCZOS)
    canvas.alpha_composite(resized_ball, dest=(ball_x, ball_y))

    font = load_bold_font(150)
    draw = ImageDraw.Draw(canvas)
    line1 = "Fútbol"
    line2 = "en Casa"

    b1 = draw.textbbox((0, 0), line1, font=font)
    b2 = draw.textbbox((0, 0), line2, font=font)
    h1 = b1[3] - b1[1]
    h2 = b2[3] - b2[1]
    gap = 42
    total_text_h = h1 + gap + h2
    top_y = (h - total_text_h) // 2 - b1[1]
    text_x = 588
    line2_y = top_y + b1[1] + h1 + gap - b2[1]

    shadow_color = (0, 0, 0, 110)
    draw.text((text_x + 4, top_y + 6), line1, font=font, fill=shadow_color)
    draw.text((text_x + 4, line2_y + 6), line2, font=font, fill=shadow_color)
    draw.text((text_x, top_y), line1, font=font, fill=(255, 255, 255, 255))
    draw.text((text_x, line2_y), line2, font=font, fill=(255, 255, 255, 255))

    banner = canvas.resize((320, 180), Image.Resampling.LANCZOS)
    out_dir = RES_DIR / "drawable-xhdpi"
    out_dir.mkdir(parents=True, exist_ok=True)
    banner.save(out_dir / "banner.png", format="PNG", optimize=True)


def generate_preview(ball_rgba: Image.Image, preview_path: Path) -> None:
    size = 320
    pad = 32
    sheet = Image.new("RGBA", (size * 2 + pad * 3, size + pad * 2), (24, 24, 24, 255))

    bg_full = make_radial_gradient(432, 432, 0.5, 0.5)
    fg = Image.open(RES_DIR / "mipmap-xxxhdpi" / "ic_launcher_foreground.webp").convert("RGBA")
    composed = Image.alpha_composite(bg_full, fg)

    # Zona visible del adaptive icon (72 / 108 dp centrales)
    crop_margin = int(round(432 * (18 / 108)))
    visible = composed.crop((crop_margin, crop_margin, 432 - crop_margin, 432 - crop_margin)).resize(
        (size, size), Image.Resampling.LANCZOS
    )

    sq_mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(sq_mask).rounded_rectangle((0, 0, size - 1, size - 1), radius=52, fill=255)
    sq_icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    sq_icon.paste(visible, (0, 0), sq_mask)

    circ_mask = Image.new("L", (size, size), 0)
    ImageDraw.Draw(circ_mask).ellipse((0, 0, size - 1, size - 1), fill=255)
    circ_icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    circ_icon.paste(visible, (0, 0), circ_mask)

    sheet.alpha_composite(sq_icon, dest=(pad, pad))
    sheet.alpha_composite(circ_icon, dest=(pad * 2 + size, pad))
    preview_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(preview_path, format="PNG")


def main() -> None:
    parser = argparse.ArgumentParser(description="Genera icono adaptativo y banner TV para Fútbol en Casa.")
    parser.add_argument("--preview", type=Path, default=None, help="Ruta opcional para imagen de vista previa.")
    args = parser.parse_args()

    ball_rgba = extract_ball_rgba(SOURCE_ICON)
    generate_adaptive_foregrounds(ball_rgba)
    generate_tv_banner(ball_rgba)
    if args.preview is not None:
        generate_preview(ball_rgba, args.preview)
    print("Activos generados correctamente.")


if __name__ == "__main__":
    main()
