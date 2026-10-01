"""Simplified ServiceScout launcher mark: beaver head in a hard hat, drawn on the 108dp adaptive-icon grid.

Usage:  python launcher_mark.py <path to apps/android/app/src/main/res>   (writes all mipmap PNGs)
        python launcher_mark.py --preview out.png
"""
import sys
from PIL import Image, ImageDraw

U = 16                      # master pixels per dp -> 1728px canvas
N = 108 * U
K = 0.98                    # scale of the mark around its centre
CX, CY_SRC, CY_DST = 54, 50, 54

TEAL = (14, 94, 99, 255)    # ss_primary
INK = (31, 42, 42, 255)


def P(x, y):
    """Design coords (dp) -> master pixels, scaled and re-centred."""
    return ((CX + (x - CX) * K) * U, (CY_DST + (y - CY_SRC) * K) * U)


def box(x0, y0, x1, y1):
    a, b = P(x0, y0), P(x1, y1)
    return [a[0], a[1], b[0], b[1]]


def vgrad(size, top, bottom):
    g = Image.new("RGBA", (1, 256))
    for i in range(256):
        t = i / 255
        g.putpixel((0, i), tuple(int(top[c] + (bottom[c] - top[c]) * t) for c in range(4)))
    return g.resize(size)


def fill_grad(canvas, shape_fn, top, bottom):
    """Draw a shape mask with shape_fn(draw) and fill it with a vertical gradient over its bounding box."""
    mask = Image.new("L", canvas.size, 0)
    shape_fn(ImageDraw.Draw(mask))
    bb = mask.getbbox()
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    layer.paste(vgrad((bb[2] - bb[0], bb[3] - bb[1]), top, bottom), bb[:2])
    canvas.paste(layer, (0, 0), mask)


def mark():
    im = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    s = K * U  # stroke scale

    # Ears (behind head)
    for ex in (36.5, 71.5):
        d.ellipse(box(ex - 5.5, 46.5, ex + 5.5, 57.5), fill=(122, 74, 39, 255))
        d.ellipse(box(ex - 3, 49, ex + 3, 55), fill=(92, 53, 25, 255))

    # Head
    fill_grad(im, lambda m: m.ellipse(box(35, 40, 73, 76), fill=255), (171, 110, 62, 255), (138, 84, 46, 255))
    d = ImageDraw.Draw(im)

    # Cheeks
    for cx in (42.5, 65.5):
        blush = Image.new("RGBA", im.size, (0, 0, 0, 0))
        ImageDraw.Draw(blush).ellipse(box(cx - 3.2, 59, cx + 3.2, 63), fill=(222, 120, 90, 120))
        im.alpha_composite(blush)
    d = ImageDraw.Draw(im)

    # Muzzle
    d.ellipse(box(44, 58.5, 64, 73), fill=(206, 148, 99, 255))

    # Eyes + catchlights
    for ex in (47, 61):
        d.ellipse(box(ex - 2.4, 50.6, ex + 2.4, 55.4), fill=INK)
        d.ellipse(box(ex - 0.2, 51.2, ex + 1.2, 52.6), fill=(255, 255, 255, 255))

    # Nose
    d.rounded_rectangle(box(50.2, 59.2, 57.8, 64.4), radius=2.6 * s, fill=INK)
    d.ellipse(box(51.8, 60, 53.8, 61.2), fill=(255, 255, 255, 110))

    # Smile + teeth
    d.arc(box(48.5, 61.5, 59.5, 67.5), start=20, end=160, fill=INK, width=int(1.1 * s))
    d.rounded_rectangle(box(51.3, 66.2, 53.85, 71.2), radius=0.7 * s, fill=(255, 255, 255, 255))
    d.rounded_rectangle(box(54.15, 66.2, 56.7, 71.2), radius=0.7 * s, fill=(255, 255, 255, 255))

    # Hard hat: dome, ridge, highlight, brim
    fill_grad(im, lambda m: m.chord(box(35.5, 23.5, 72.5, 56.5), start=180, end=360, fill=255),
              (252, 196, 82, 255), (245, 166, 35, 255))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle(box(53, 24, 55, 40.5), radius=1 * s, fill=(226, 146, 18, 255))
    hl = Image.new("RGBA", im.size, (0, 0, 0, 0))
    ImageDraw.Draw(hl).arc(box(39.5, 27.5, 66, 50), start=200, end=245, fill=(255, 255, 255, 170), width=int(1.8 * s))
    im.alpha_composite(hl)
    d = ImageDraw.Draw(im)
    d.rounded_rectangle(box(31, 38.5, 77, 44), radius=2.75 * s, fill=(224, 142, 11, 255))
    return im


def shape_mask(size, kind):
    m = Image.new("L", (size, size), 0)
    md = ImageDraw.Draw(m)
    if kind == "circle":
        md.ellipse([0, 0, size - 1, size - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, size - 1, size - 1], radius=size * 0.22, fill=255)
    return m


def legacy(fg_master, kind, size):
    """Pre-26 icon = the adaptive icon's visible 72dp centre, masked."""
    full = Image.new("RGBA", (N, N), TEAL)
    full.alpha_composite(fg_master)
    crop = full.crop((18 * U, 18 * U, 90 * U, 90 * U)).resize((size, size), Image.LANCZOS)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    big = shape_mask(size * 4, kind).resize((size, size), Image.LANCZOS)
    out.paste(crop, (0, 0), big)
    return out


if __name__ == "__main__":
    res = sys.argv[1]
    fg = mark()
    dens = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    if res == "--preview":
        out = sys.argv[2]
        sheet = Image.new("RGBA", (1100, 560), (241, 243, 241, 255))
        x = 20
        for sz in (48, 72, 96, 192):
            sheet.alpha_composite(legacy(fg, "circle", sz), (x, 20))
            sheet.alpha_composite(legacy(fg, "squircle", sz), (x, 240))
            x += sz + 40
        dark = Image.new("RGBA", (300, 300), (30, 30, 30, 255))
        dark.alpha_composite(legacy(fg, "squircle", 48), (20, 20))
        dark.alpha_composite(legacy(fg, "circle", 192), (90, 90))
        sheet.alpha_composite(dark, (780, 20))
        full = Image.new("RGBA", (N, N), TEAL); full.alpha_composite(fg)
        sheet.alpha_composite(full.resize((216, 216), Image.LANCZOS), (780, 330))
        sheet.save(out)
    else:
        for name, f in dens.items():
            folder = f"{res}/mipmap-{name}"
            fg.resize((int(108 * f), int(108 * f)), Image.LANCZOS).save(f"{folder}/ic_launcher_foreground.png", optimize=True)
            legacy(fg, "squircle", int(48 * f)).save(f"{folder}/ic_launcher.png", optimize=True)
            legacy(fg, "circle", int(48 * f)).save(f"{folder}/ic_launcher_round.png", optimize=True)
        print("written")
