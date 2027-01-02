#!/usr/bin/env python3
"""Generate The Stranger's 64x64 base and emissive RGBA textures.

Requires Pillow: python -m pip install Pillow
Run from the repository root:
    python tools/generate_stranger_textures.py
"""
from pathlib import Path
import random
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TEXTURE_DIR = ROOT / "src/main/resources/assets/arcanevault/textures/entity"
SIZE = 64
BASE_RGB = (0x1A, 0x1D, 0x21)
SEED = 0x57A6E2


def cuboid_faces(u: int, v: int, width: int, height: int, depth: int):
    """Return UV rectangles for top, bottom, right, front, left and back."""
    return (
        (u + depth, v, width, depth),
        (u + depth + width, v, width, depth),
        (u, v + depth, depth, height),
        (u + depth, v + depth, width, height),
        (u + depth + width, v + depth, depth, height),
        (u + 2 * depth + width, v + depth, width, height),
    )


def add_cuboid(occupied: set[tuple[int, int]], u: int, v: int,
               width: int, height: int, depth: int) -> None:
    for x, y, face_width, face_height in cuboid_faces(u, v, width, height, depth):
        if x < 0 or y < 0 or x + face_width > SIZE or y + face_height > SIZE:
            raise ValueError(f"UV island outside 64x64 texture: {(x, y, face_width, face_height)}")
        for py in range(y, y + face_height):
            for px in range(x, x + face_width):
                occupied.add((px, py))


def main() -> None:
    TEXTURE_DIR.mkdir(parents=True, exist_ok=True)

    # Approved humanoid UV origins and dimensions.
    parts = (
        (0, 0, 8, 8, 8),       # head
        (16, 16, 8, 12, 4),    # body
        (40, 16, 4, 12, 4),    # right arm
        (32, 48, 4, 12, 4),    # left arm
        (0, 16, 4, 12, 4),     # right leg
        (16, 48, 4, 12, 4),    # left leg
    )
    orbit_origins = ((0, 32), (8, 32), (16, 32))

    occupied: set[tuple[int, int]] = set()
    for u, v, width, height, depth in parts:
        add_cuboid(occupied, u, v, width, height, depth)
    for u, v in orbit_origins:
        add_cuboid(occupied, u, v, 2, 2, 2)

    rng = random.Random(SEED)
    base = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    pixels = base.load()
    for x, y in occupied:
        noise = tuple(rng.randint(-3, 3) for _ in range(3))
        color = tuple(max(0, min(255, BASE_RGB[i] + noise[i])) for i in range(3))
        pixels[x, y] = (*color, 255)

    emissive = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    glow = emissive.load()

    # Thin white seam on the head's front and top UV faces.
    for y in range(8, 16):
        for x in (11, 12):
            glow[x, y] = (255, 255, 255, 255)
    for y in range(0, 8):
        for x in (11, 12):
            glow[x, y] = (255, 255, 255, 255)

    # Every face of all three orbiting 2x2x2 cubes is emissive.
    for u, v in orbit_origins:
        for x, y, width, height in cuboid_faces(u, v, 2, 2, 2):
            for py in range(y, y + height):
                for px in range(x, x + width):
                    glow[px, py] = (255, 255, 255, 255)

    base_path = TEXTURE_DIR / "the_stranger.png"
    emissive_path = TEXTURE_DIR / "the_stranger_emissive.png"
    base.save(base_path, optimize=True)
    emissive.save(emissive_path, optimize=True)

    # Guard the dimensions, alpha, and intentionally transparent unused pixels.
    for path in (base_path, emissive_path):
        with Image.open(path) as image:
            if image.mode != "RGBA" or image.size != (SIZE, SIZE):
                raise RuntimeError(f"Invalid generated texture: {path}")
    if base.getpixel((63, 63))[3] != 0 or emissive.getpixel((63, 63))[3] != 0:
        raise RuntimeError("Unused texture area must remain transparent")

    print(f"Generated {base_path}")
    print(f"Generated {emissive_path}")
    print(f"Base UV pixels: {len(occupied)}")


if __name__ == "__main__":
    main()
