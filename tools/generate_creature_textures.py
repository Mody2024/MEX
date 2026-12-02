#!/usr/bin/env python3
"""Generate deterministic per-archetype 64x64 MEX entity textures.

Uses only Python's standard library. Generated files live in src/generated/resources,
which Gradle already includes in the main resource source set.
"""
import os
import random
import re
import struct
import zlib

SOURCE = "src/main/java/dev/almuddaththir/mex/entity/MobArchetypes.java"
OUTPUT = "src/generated/resources/assets/mex/textures/entity"
PATTERN = re.compile(
    r'new MobArchetype\("([^"]+)"(.*?),\s*(0x[0-9a-fA-F]+),'
    r'\s*(0x[0-9a-fA-F]+),\s*"([^"]+)"\)',
    re.DOTALL,
)


def png_chunk(kind, data):
    body = kind + data
    return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xffffffff)


def make_texture(name, primary, accent, shape):
    rng = random.Random(name)
    p = ((primary >> 16) & 255, (primary >> 8) & 255, primary & 255)
    a = ((accent >> 16) & 255, (accent >> 8) & 255, accent & 255)
    rows = []
    for y in range(64):
        row = bytearray([0])
        for x in range(64):
            tile = (x // 4 + (y // 4) * 3 + len(name)) % 9
            grain = rng.randrange(-12, 13)
            vein = (x + (y // 5) * (1 + len(name) % 3)) % (11 + len(name) % 5) == 0
            plate = (x // 8 + y // 8 + len(name)) % 4 == 0
            glow = (shape in ("wraith", "blob", "maw", "manta") and (x + y) % 9 < 2)
            use_accent = tile == 0 or vein or plate or glow or rng.random() < 0.035
            base = a if use_accent else p
            shade = -18 if y % 16 < 2 else (8 if (x // 8) % 2 == 0 else 0)
            for channel in base:
                row.append(max(0, min(255, channel + grain + shade)))
            row.append(255)
        rows.append(bytes(row))
    raw = b"".join(rows)
    header = struct.pack(">IIBBBBB", 64, 64, 8, 6, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + png_chunk(b"IHDR", header)
            + png_chunk(b"IDAT", zlib.compress(raw, 9)) + png_chunk(b"IEND", b""))


def main():
    with open(SOURCE, encoding="utf-8") as source:
        text = source.read()
    entries = PATTERN.findall(text)
    if len(entries) != 40:
        raise SystemExit("Expected 40 registered archetypes; parsed %d" % len(entries))
    os.makedirs(OUTPUT, exist_ok=True)
    for name, _middle, primary, accent, shape in entries:
        data = make_texture(name, int(primary, 16), int(accent, 16), shape)
        with open(os.path.join(OUTPUT, name + ".png"), "wb") as target:
            target.write(data)

    # Fail the build if a generated resource is truncated or not a valid 64x64 PNG.
    signature = b"\\x89PNG\\r\\n\\x1a\\n"
    for name, *_ in entries:
        path = os.path.join(OUTPUT, name + ".png")
        with open(path, "rb") as texture:
            header = texture.read(24)
        if len(header) != 24 or header[:8] != signature:
            raise SystemExit("Invalid PNG texture: " + path)
        if struct.unpack(">II", header[16:24]) != (64, 64):
            raise SystemExit("Unexpected texture dimensions: " + path)
    print("Generated and validated %d individual creature/boss textures in %s" % (len(entries), OUTPUT))


if __name__ == "__main__":
    main()
