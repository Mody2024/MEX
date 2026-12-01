#!/usr/bin/env python3
"""Generate a dedicated texture for every MEX creature and boss.

Each archetype gets a 64x64 texture laid out as a 2x2 atlas of 32x32 tiles:

    primary (0,0)   accent (32,0)
    dark   (0,32)   glow   (32,32)

The rig in ``CreatureRenderer`` picks a tile per part through the model texture
offset, so a creature's palette and surface detail are baked into its own
texture instead of being a runtime tint of one shared sheet. The pattern inside
each tile is chosen from the creature's body shape (hide, fur, plates, scales,
chitin, cloth, membrane), which is what makes a crypt archers's cloth read
differently from a forge sentinel's plating even when their palettes are close.

Archetype ids, colours and shapes are read straight out of ``MobArchetypes.java``
so the textures cannot drift from the roster. Standard library only.
"""
import os
import random
import re
import struct
import sys
import zlib

ROOT = "src/main/resources/assets/mex"
ENTITY_TEXTURES = f"{ROOT}/textures/entity"
ARCHETYPES = "src/main/java/dev/almuddaththir/mex/entity/MobArchetypes.java"
TILE = 32

# Pattern style per body shape, matching the rigs in CreatureRenderer.
SHAPE_PATTERN = {
    "humanoid": "cloth",
    "quad": "fur",
    "blob": "slime",
    "wraith": "tatter",
    "brute": "plate",
    "maw": "scales",
    "manta": "membrane",
    "tall": "chitin",
    "beast": "hide",
}


def write_png(path, width, height, pixels):
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            raw += bytes(pixels[y][x])
    def chunk(tag, body):
        payload = tag + body
        return struct.pack(">I", len(body)) + payload + struct.pack(
            ">I", zlib.crc32(payload) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(b"\x89PNG\r\n\x1a\n")
        handle.write(chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)))
        handle.write(chunk(b"IDAT", zlib.compress(bytes(raw), 9)))
        handle.write(chunk(b"IEND", b""))


def clamp(value):
    return max(0, min(255, int(value)))


def shade(color, factor):
    return (clamp(color[0] * factor), clamp(color[1] * factor), clamp(color[2] * factor))


def pattern(style, x, y, rng):
    """Returns a brightness multiplier for one texel of a 32x32 tile."""
    if style == "cloth":
        return 1.0 + (0.10 if (x + y) % 4 == 0 else (-0.08 if (x - y) % 4 == 0 else 0.0)) \
            + rng.uniform(-0.02, 0.02)
    if style == "fur":
        return 1.0 + (0.13 if x % 3 == 0 else (-0.10 if x % 3 == 2 else 0.0)) \
            + rng.uniform(-0.03, 0.03)
    if style == "slime":
        dx, dy = (x % 8) - 3.5, (y % 8) - 3.5
        return 1.0 + (0.16 if dx * dx + dy * dy < 4 else -0.06) + rng.uniform(-0.02, 0.02)
    if style == "tatter":
        return 1.0 + (0.12 if x % 5 == 0 else 0.0) - (y / TILE) * 0.22 + rng.uniform(-0.03, 0.03)
    if style == "plate":
        edge = x % 8 in (0, 7) or y % 8 in (0, 7)
        return (0.74 if edge else 1.0 + 0.06 * ((x // 8 + y // 8) % 2)) + rng.uniform(-0.02, 0.02)
    if style == "scales":
        row = y // 4
        offset = 2 if row % 2 else 0
        return 1.0 + (0.14 if (x + offset) % 4 == 0 else -0.07) + rng.uniform(-0.02, 0.02)
    if style == "membrane":
        return 1.0 + 0.10 * ((x + y) % 6 == 0) - 0.05 * (y % 3 == 0) + rng.uniform(-0.02, 0.02)
    if style == "chitin":
        band = (x // 4 + y // 8) % 2
        return (1.10 if band else 0.92) + rng.uniform(-0.03, 0.03)
    # hide
    return 1.0 + (0.09 if (x * 7 + y * 3) % 11 < 3 else -0.05) + rng.uniform(-0.03, 0.03)


def tile(style, color, rng, brightness=1.0, vignette=True):
    pixels = []
    for y in range(TILE):
        row = []
        for x in range(TILE):
            factor = pattern(style, x, y, rng) * brightness
            if vignette:
                edge = min(x, y, TILE - 1 - x, TILE - 1 - y)
                factor *= 0.90 + 0.10 * min(1.0, edge / 4.0)
            row.append(shade(color, factor) + (255,))
        pixels.append(row)
    return pixels


def build_texture(primary, accent, shape, seed):
    style = SHAPE_PATTERN.get(shape, "hide")
    rng = random.Random(seed)
    dark = shade(primary, 0.52)
    glow = shade(accent, 1.25)
    tiles = {
        (0, 0): tile(style, primary, rng),
        (1, 0): tile(style, accent, rng, 1.05),
        (0, 1): tile(style, dark, rng, 1.0),
        (1, 1): tile(style, glow, rng, 1.35),
    }
    size = TILE * 2
    pixels = [[(0, 0, 0, 0)] * size for _ in range(size)]
    for (tx, ty), data in tiles.items():
        for y in range(TILE):
            for x in range(TILE):
                pixels[ty * TILE + y][tx * TILE + x] = data[y][x]
    # A bright core in the glow tile so eyes and crowns read as light sources.
    for y in range(TILE // 2 - 3, TILE // 2 + 3):
        for x in range(TILE // 2 - 3, TILE // 2 + 3):
            if (x - TILE // 2) ** 2 + (y - TILE // 2) ** 2 <= 9:
                base = pixels[TILE + y][TILE + x]
                pixels[TILE + y][TILE + x] = (
                    clamp(base[0] + 90), clamp(base[1] + 90), clamp(base[2] + 90), 255)
    return pixels


def parse_archetypes(path):
    source = open(path, encoding="utf-8").read()
    pattern = re.compile(
        r'add\(new\s+MobArchetype\(\s*"([a-z_]+)"(.*?),\s*(0x[0-9A-Fa-f]{6})\s*,\s*'
        r'(0x[0-9A-Fa-f]{6})\s*,\s*"([a-z]+)"\s*\)\s*\)',
        re.DOTALL)
    found = []
    for match in pattern.finditer(source):
        found.append((match.group(1), int(match.group(3), 16), int(match.group(4), 16),
                      match.group(5)))
    return found


def main():
    archetypes = parse_archetypes(ARCHETYPES)
    if not archetypes:
        print("no archetypes parsed from MobArchetypes.java", file=sys.stderr)
        raise SystemExit(1)
    for index, (archetype_id, primary, accent, shape) in enumerate(archetypes):
        primary_rgb = ((primary >> 16) & 0xFF, (primary >> 8) & 0xFF, primary & 0xFF)
        accent_rgb = ((accent >> 16) & 0xFF, (accent >> 8) & 0xFF, accent & 0xFF)
        pixels = build_texture(primary_rgb, accent_rgb, shape, seed=index)
        write_png(f"{ENTITY_TEXTURES}/{archetype_id}.png", TILE * 2, TILE * 2, pixels)
    print(f"entity textures: {len(archetypes)} archetypes "
          f"({len(set(a[3] for a in archetypes))} body shapes)")


if __name__ == "__main__":
    main()
