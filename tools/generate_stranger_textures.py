#!/usr/bin/env python3
"""Generate The Stranger's exact 64x64 RGBA base and emissive textures.

Requires Pillow: python -m pip install Pillow
Run from the repository root: python tools/generate_stranger_textures.py
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "src/main/resources/assets/arcanevault/textures/entity"
SIZE = 64
BASE = (0x0B, 0x10, 0x18, 255)
EDGE = (0x16, 0x22, 0x35, 255)
WHITE = (255, 255, 255, 255)


def cuboid_faces(u: int, v: int, width: int, height: int, depth: int):
    return (
        (u + depth, v, width, depth),
        (u + depth + width, v, width, depth),
        (u, v + depth, depth, height),
        (u + depth, v + depth, width, height),
        (u + depth + width, v + depth, depth, height),
        (u + 2 * depth + width, v + depth, width, height),
    )


def paint_box(image: Image.Image, rect, fill, border=None):
    x, y, width, height = rect
    if x < 0 or y < 0 or x + width > SIZE or y + height > SIZE:
        raise ValueError(f"UV rectangle outside 64x64 texture: {rect}")
    pixels = image.load()
    for py in range(y, y + height):
        for px in range(x, x + width):
            is_edge = border is not None and (
                px == x or py == y or px == x + width - 1 or py == y + height - 1
            )
            pixels[px, py] = border if is_edge else fill


def main():
    TEXTURE_DIR.mkdir(parents=True, exist_ok=True)
    parts = (
        (0, 0, 8, 8, 8), (16, 16, 8, 12, 4),
        (40, 16, 4, 12, 4), (32, 48, 4, 12, 4),
        (0, 16, 4, 12, 4), (16, 48, 4, 12, 4),
    )
    orbit_origins = ((0, 32), (8, 32), (16, 32))
    base = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    emissive = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    for u, v, width, height, depth in parts:
        for rect in cuboid_faces(u, v, width, height, depth):
            paint_box(base, rect, BASE, EDGE)

    for u, v in orbit_origins:
        for rect in cuboid_faces(u, v, 2, 2, 2):
            paint_box(base, rect, BASE, EDGE)
            paint_box(emissive, rect, WHITE)

    glow = emissive.load()
    for y in range(16):
        for x in (11, 12):
            glow[x, y] = WHITE

    base_path = TEXTURE_DIR / "the_stranger.png"
    emissive_path = TEXTURE_DIR / "the_stranger_emissive.png"
    base.save(base_path, optimize=True)
    emissive.save(emissive_path, optimize=True)

    for path in (base_path, emissive_path):
        with Image.open(path) as image:
            if image.mode != "RGBA" or image.size != (SIZE, SIZE):
                raise RuntimeError(f"Invalid texture: {path}")
    if base.getpixel((63, 63))[3] != 0 or emissive.getpixel((63, 63))[3] != 0:
        raise RuntimeError("Unused texture area must remain transparent")
    print(f"Generated {base_path} and {emissive_path}")


if __name__ == "__main__":
    main()
