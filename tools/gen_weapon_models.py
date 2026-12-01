#!/usr/bin/env python3
"""Generate MEX's 3D weapon item models and material part textures.

Design
------
Every weapon family gets a *base model* (``models/item/base/<family>.json``) built
from real cuboid elements - blades, guards, grips, sockets, wrappings, spikes,
chains and gems - rather than a flat 16x16 sprite pretending to be a 3D object.
Geometry is authored along +Y in the 16x16x16 item-model space and then rotated
-45 deg about the Z axis through the model centre, which puts the weapon on the
same diagonal as a vanilla ``item/handheld`` sprite. That is what lets the
handheld display transforms (which are tuned for diagonal sprites) place the
weapon correctly in first person, third person, on the ground and in the GUI.

Each material tier gets its own part textures (head, edge, metal, dark, trim)
so a steel spear and a wooden spear differ in surface, not only in stats, and
each item model is a thin child of the family base model that only swaps the
texture variables. Legendary weapons get their own base model with unique
ornaments and a gem accent.

Only the Python standard library is used (PNGs are written directly), so the
generator runs anywhere without Pillow.
"""
import json
import math
import os
import random
import struct
import zlib

ROOT = "src/main/resources/assets/mex"
ITEM_MODELS = f"{ROOT}/models/item"
BASE_MODELS = f"{ROOT}/models/item/base"
PART_TEXTURES = f"{ROOT}/textures/item/parts"

# --------------------------------------------------------------------------
# PNG writer (stdlib only)
# --------------------------------------------------------------------------

def write_png(path, pixels):
    """pixels: list of rows, each row a list of (r, g, b, a) tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter: none
        for (r, g, b, a) in row:
            raw += bytes((r & 0xFF, g & 0xFF, b & 0xFF, a & 0xFF))

    def chunk(tag, data):
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(
            ">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as handle:
        handle.write(png)


def canvas(size=16):
    return [[(0, 0, 0, 0) for _ in range(size)] for _ in range(size)]


def put(img, x, y, color):
    if 0 <= y < len(img) and 0 <= x < len(img[0]):
        img[y][x] = (color[0], color[1], color[2], color[3] if len(color) > 3 else 255)


def shade(color, factor):
    return tuple(max(0, min(255, int(c * factor))) for c in color[:3]) + (
        color[3] if len(color) > 3 else 255,)


def mix(a, b, t):
    return tuple(int(a[i] * (1 - t) + b[i] * t) for i in range(3))


# --------------------------------------------------------------------------
# Material palettes
# --------------------------------------------------------------------------

# base body colour, cutting-edge highlight, dark/spine colour, trim/accent colour
MATERIALS = {
    "wood":      {"base": (150, 104, 58),  "edge": (196, 156, 100), "dark": (86, 56, 28),
                 "trim": (120, 150, 70),  "style": "organic"},
    "flint":     {"base": (108, 112, 118), "edge": (176, 182, 190), "dark": (54, 57, 62),
                 "trim": (140, 96, 60),   "style": "stone"},
    "stone":     {"base": (140, 140, 138), "edge": (188, 188, 184), "dark": (78, 78, 76),
                 "trim": (110, 90, 66),   "style": "stone"},
    "copper":    {"base": (198, 116, 60),  "edge": (255, 196, 140), "dark": (104, 56, 24),
                 "trim": (86, 168, 132),  "style": "metal"},
    "bronze":    {"base": (178, 132, 62),  "edge": (246, 202, 128), "dark": (96, 66, 26),
                 "trim": (214, 178, 74),  "style": "metal"},
    "iron":      {"base": (206, 210, 216), "edge": (250, 252, 255), "dark": (110, 116, 124),
                 "trim": (150, 168, 190), "style": "metal"},
    "gold":      {"base": (234, 192, 74),  "edge": (255, 240, 176), "dark": (128, 92, 18),
                 "trim": (250, 250, 214), "style": "metal"},
    "steel":     {"base": (172, 182, 196), "edge": (238, 246, 255), "dark": (86, 94, 106),
                 "trim": (96, 130, 160),  "style": "metal"},
    "diamond":   {"base": (94, 214, 206),  "edge": (216, 255, 252), "dark": (30, 112, 108),
                 "trim": (222, 250, 255), "style": "metal"},
    "netherite": {"base": (86, 72, 82),    "edge": (170, 140, 176), "dark": (38, 30, 38),
                 "trim": (150, 74, 190),  "style": "metal"},
    "aether":    {"base": (182, 138, 250), "edge": (240, 224, 255), "dark": (86, 54, 140),
                 "trim": (250, 240, 150), "style": "metal"},
}

# Legendary gems: (gem colour, trim colour, body colour override)
LEGENDARY_GEMS = {
    "stormpiercer":        ((120, 200, 255), (60, 110, 190),  None),
    "emberfang":           ((255, 138, 40),  (150, 50, 20),   None),
    "crimson_needle":      ((255, 60, 90),   (120, 20, 40),   None),
    "reaper_of_the_long_field": ((140, 255, 120), (40, 90, 40), None),
    "kingsguard":          ((255, 214, 90),  (170, 120, 30),  None),
    "orefinder":           ((255, 186, 60),  (150, 90, 20),   None),
    "widowmaker":          ((210, 30, 50),   (60, 20, 26),    None),
    "oathkeeper":          ((255, 250, 220), (200, 170, 90),  None),
    "soulchain":           ((90, 240, 220),  (30, 90, 90),    None),
    "titanfall":           ((255, 176, 60),  (140, 80, 30),   None),
    "returning_echo":      ((120, 230, 210), (30, 100, 90),   None),
    "skyfall":             ((140, 200, 255), (60, 90, 160),   None),
    "whisperwind":         ((200, 240, 190), (80, 120, 80),   None),
}

# --------------------------------------------------------------------------
# Part textures
# --------------------------------------------------------------------------

def tex_head(name, mat):
    """Blade / axe-face surface: bright cutting edge, fuller groove, dark spine."""
    style = mat["style"]
    img = canvas()
    rng = random.Random(name)
    for x in range(16):
        # horizontal profile across the blade width: edge -> face -> spine
        if x <= 2:
            factor = 1.30 - x * 0.06
        elif x <= 4:
            factor = 0.92
        elif x <= 9:
            factor = 1.00 + math.sin((x - 4) / 5.0 * math.pi) * 0.10
        elif x <= 12:
            factor = 0.86
        else:
            factor = 0.66
        for y in range(16):
            noise = 1.0 if style == "organic" else (1.0 + rng.uniform(-0.035, 0.035))
            if style == "organic":
                noise = 1.0 + (0.09 if (y + x // 3) % 4 == 0 else -0.05)
            if style == "stone":
                noise = 1.0 + (0.08 if (x * 3 + y * 5) % 7 < 2 else -0.05)
            base = mix(mat["base"], mat["edge"], max(0.0, (2 - x) / 3.0))
            put(img, x, y, shade(base, factor * noise))
    # spine shadow column
    for y in range(16):
        put(img, 14, y, shade(mat["dark"], 1.0))
        put(img, 15, y, shade(mat["dark"], 0.72))
    # honing scratches / grain
    for i in range(5):
        y = rng.randrange(2, 14)
        x = rng.randrange(3, 11)
        put(img, x, y, shade(mat["base"], 1.18))
        put(img, x + 1, y, shade(mat["base"], 0.9))
    if style == "organic":
        for y in range(16):
            put(img, 5, y, shade(mat["base"], 0.9 if y % 3 else 0.78))
            put(img, 7, y, shade(mat["base"], 0.95 if y % 2 else 0.84))
    return img


def tex_edge(name, mat):
    """Polished cutting edge: near-white on the outer side, base metal inside."""
    img = canvas()
    rng = random.Random(name + "e")
    for x in range(16):
        t = x / 15.0
        base = mix(mat["edge"], mat["base"], t * 0.85)
        factor = 1.14 - t * 0.16 + rng.uniform(-0.02, 0.02)
        for y in range(16):
            put(img, x, y, shade(base, factor))
    return img


def tex_metal(name, mat):
    """Plain worked metal for sockets, ferrules, pommels and chain plates."""
    img = canvas()
    rng = random.Random(name + "m")
    for x in range(16):
        for y in range(16):
            factor = 1.0 + (0.07 if (x + y) % 5 == 0 else 0.0) + rng.uniform(-0.03, 0.03)
            put(img, x, y, shade(mat["base"], factor))
    for i in range(16):
        put(img, i, 0, shade(mat["base"], 1.22))
        put(img, i, 15, shade(mat["base"], 0.74))
    return img


def tex_dark(name, mat):
    """Dark spine / shadow metal used for outlines, backs of blades and hooks."""
    img = canvas()
    rng = random.Random(name + "d")
    for x in range(16):
        for y in range(16):
            factor = 1.0 + rng.uniform(-0.04, 0.04) - (0.08 if x > 12 else 0.0)
            put(img, x, y, shade(mat["dark"], factor))
    return img


def tex_trim(name, mat):
    """Accent band with rivets: the per-material signature colour."""
    img = canvas()
    for x in range(16):
        for y in range(16):
            factor = 1.0 + 0.14 * math.sin(x / 15.0 * math.pi)
            put(img, x, y, shade(mat["trim"], factor))
    for x in (3, 8, 13):
        for y in (3, 11):
            put(img, x, y, shade(mat["trim"], 1.45))
            put(img, x + 1, y, shade(mat["trim"], 0.7))
    return img


def tex_shaft():
    """Haft: vertical wood grain with a lit left edge."""
    img = canvas()
    base = (128, 90, 52)
    rng = random.Random("shaft")
    for x in range(16):
        factor = 1.22 if x < 2 else (0.82 if x > 13 else 1.0)
        for y in range(16):
            grain = 1.0 + (0.06 if (x * 2 + y) % 5 == 0 else 0.0) + rng.uniform(-0.02, 0.02)
            put(img, x, y, shade(base, factor * grain))
    for y in range(16):
        put(img, 6, y, shade(base, 0.9))
        put(img, 10, y, shade(base, 0.86))
    return img


def tex_grip():
    """Leather grip: diagonal wrapping ridges."""
    img = canvas()
    base = (104, 74, 46)
    for x in range(16):
        for y in range(16):
            ridge = ((x + y) % 4)
            factor = 1.28 if ridge == 0 else (0.78 if ridge == 2 else 1.0)
            put(img, x, y, shade(base, factor))
    return img


def tex_cloth():
    """Cloth binding / fletching: striped woven wrap."""
    img = canvas()
    base = (150, 52, 44)
    for x in range(16):
        for y in range(16):
            factor = 1.25 if y % 4 == 0 else (0.8 if y % 4 == 2 else 1.0)
            put(img, x, y, shade(base, factor))
    return img


def tex_chain():
    """Chain links: interleaved ovals."""
    img = canvas()
    base = (120, 124, 130)
    for x in range(16):
        for y in range(16):
            on_link = (x % 8 in (0, 7)) or (y % 8 in (0, 7))
            inner = (x % 8 in (2, 3, 4, 5)) and (y % 8 in (2, 3, 4, 5))
            factor = 1.32 if on_link else (0.62 if inner else 0.92)
            put(img, x, y, shade(base, factor))
    return img


def tex_gem(name, color):
    """Cut gemstone: bright table facet in the middle, darker pavilion edges."""
    img = canvas()
    rng = random.Random(name)
    for y in range(16):
        for x in range(16):
            dx = (x - 7.5) / 7.5
            dy = (y - 7.5) / 7.5
            d = math.sqrt(dx * dx + dy * dy)
            if d > 1.05:
                continue
            factor = 1.45 - d * 0.75
            facet = 1.0 + (0.16 if (x + y) % 4 == 0 else -0.05)
            put(img, x, y, shade(color, factor * facet))
    for i in range(4):
        put(img, 4 + i, 7, shade(color, 1.9))
        put(img, 5 + i, 6, shade(color, 1.7))
    return img


# --------------------------------------------------------------------------
# Model geometry DSL
# --------------------------------------------------------------------------

GLOBAL_ROTATION = {"origin": [8, 8, 8], "axis": "z", "angle": -45}
NO_ROTATION = None


def faces(spec):
    """spec: dict face-name -> texture variable."""
    return {name: {"uv": [0, 0, 16, 16], "texture": tex} for name, tex in spec.items()}


def six(ns, ew, ud):
    return faces({"north": ns, "south": ns, "east": ew, "west": ew,
                  "up": ud, "down": ud})


def box(x0, y0, z0, x1, y1, z1, spec, rotation=GLOBAL_ROTATION):
    element = {"from": [round(x0, 3), round(y0, 3), round(z0, 3)],
               "to": [round(x1, 3), round(y1, 3), round(z1, 3)],
               "faces": spec}
    if rotation:
        element["rotation"] = dict(rotation)
    return element


def col(y0, y1, width, depth, spec, x_offset=0.0, z_offset=0.0, rotation=GLOBAL_ROTATION):
    """A column centred on the weapon axis (x = 8, z = 8)."""
    return box(8 - width / 2 + x_offset, y0, 8 - depth / 2 + z_offset,
               8 + width / 2 + x_offset, y1, 8 + depth / 2 + z_offset, spec, rotation)


def head_faces(materialless=True):
    """Blade faces: patterned head on the flat sides, honed edge, dark spine."""
    return faces({"north": "#head", "south": "#head", "west": "#edge",
                  "east": "#dark", "up": "#metal", "down": "#metal"})


BLADE = head_faces()
METAL = six("#metal", "#dark", "#metal")
DARK = six("#dark", "#dark", "#dark")
TRIM = six("#trim", "#trim", "#trim")
SHAFT = six("#shaft", "#shaft", "#shaft")
GRIP = six("#grip", "#grip", "#grip")
GUARD = faces({"north": "#metal", "south": "#metal", "east": "#edge",
               "west": "#edge", "up": "#trim", "down": "#dark"})
CLOTH = six("#cloth", "#cloth", "#cloth")
CHAIN = six("#chain", "#chain", "#chain")
GEM = faces({"north": "#gem", "south": "#gem", "east": "#gem",
             "west": "#gem", "up": "#gem", "down": "#gem"})


# --------------------------------------------------------------------------
# Weapon family geometry (authored along +Y, rotated to the handheld diagonal)
# --------------------------------------------------------------------------

def build_spear():
    return [
        col(0.0, 0.5, 1.0, 1.0, DARK),                       # butt cap
        col(0.5, 10.6, 0.75, 0.75, SHAFT),                  # haft
        col(1.8, 4.4, 0.95, 0.95, GRIP),                    # leather wrap
        col(1.6, 1.9, 1.0, 1.0, TRIM),                      # binding ring
        col(4.3, 4.6, 1.0, 1.0, TRIM),                      # binding ring
        col(10.6, 11.3, 1.05, 1.05, METAL),                 # socket
        box(7.0, 9.2, 7.62, 7.42, 10.7, 8.38, METAL),       # langet (left)
        box(8.58, 9.2, 7.62, 9.0, 10.7, 8.38, METAL),       # langet (right)
        col(11.3, 13.2, 1.9, 0.35, BLADE),                  # leaf blade (heel)
        col(13.2, 14.6, 1.35, 0.32, BLADE),                 # leaf blade (belly)
        col(14.6, 15.5, 0.8, 0.3, BLADE),                   # leaf blade (taper)
        col(15.5, 16.0, 0.35, 0.28, BLADE),                 # point
    ]


def build_dagger():
    return [
        col(0.0, 0.7, 1.25, 1.25, TRIM),                    # pommel
        col(0.7, 3.3, 0.9, 0.9, GRIP),                      # grip
        col(1.9, 2.2, 0.95, 0.95, TRIM),                    # grip ring
        box(6.3, 3.3, 7.5, 9.7, 3.85, 8.5, GUARD),          # crossguard
        col(3.85, 8.0, 1.45, 0.3, BLADE),                   # blade
        col(8.0, 9.5, 0.95, 0.28, BLADE),                   # blade taper
        col(9.5, 10.7, 0.4, 0.24, BLADE),                   # point
    ]


def build_rapier():
    return [
        col(0.0, 0.8, 1.3, 1.3, TRIM),                      # cup pommel
        col(0.8, 4.0, 0.7, 0.7, GRIP),                      # wire grip
        col(1.7, 2.0, 0.78, 0.78, TRIM),                    # wire ring
        box(6.6, 4.0, 7.35, 9.4, 4.45, 8.65, GUARD),        # guard plate
        box(7.2, 2.9, 8.65, 8.8, 4.15, 9.5, METAL),         # knuckle bow
        box(7.35, 3.2, 6.5, 8.65, 4.0, 7.35, METAL),        # rear quillon
        col(4.45, 12.0, 0.75, 0.26, BLADE),                 # slender blade
        col(12.0, 13.6, 0.55, 0.24, BLADE),                 # blade taper
        col(13.6, 14.6, 0.28, 0.22, BLADE),                 # point
    ]


def build_glaive():
    return [
        col(0.0, 0.5, 0.95, 0.95, DARK),
        col(0.5, 9.2, 0.75, 0.75, SHAFT),
        col(1.7, 4.3, 0.95, 0.95, GRIP),
        col(1.5, 1.8, 1.0, 1.0, TRIM),
        col(4.2, 4.5, 1.0, 1.0, TRIM),
        col(9.2, 9.9, 1.0, 1.0, METAL),                     # socket
        box(7.15, 8.2, 7.65, 7.4, 9.35, 8.35, METAL),       # langet
        box(8.6, 8.2, 7.65, 8.85, 9.35, 8.35, METAL),       # langet
        box(6.6, 8.4, 7.72, 7.95, 10.0, 8.28, DARK),        # rear hook
        box(7.95, 9.9, 7.8, 11.4, 11.4, 8.2, BLADE),        # curved blade (heel)
        box(8.3, 11.4, 7.82, 12.1, 12.9, 8.18, BLADE),      # curved blade (belly)
        box(8.6, 12.9, 7.84, 12.0, 14.0, 8.16, BLADE),      # curved blade (upper)
        box(8.9, 14.0, 7.86, 11.3, 15.0, 8.14, BLADE),      # blade taper
        box(9.1, 15.0, 7.88, 10.2, 15.9, 8.12, BLADE),      # point
    ]


def build_halberd():
    return [
        col(0.0, 0.5, 0.95, 0.95, DARK),
        col(0.5, 8.6, 0.75, 0.75, SHAFT),
        col(1.7, 4.3, 0.95, 0.95, GRIP),
        col(1.5, 1.8, 1.0, 1.0, TRIM),
        col(8.6, 9.4, 1.0, 1.0, METAL),                     # socket
        box(7.15, 7.6, 7.65, 7.4, 8.75, 8.35, METAL),       # langet
        box(8.6, 7.6, 7.65, 8.85, 8.75, 8.35, METAL),       # langet
        box(4.2, 9.4, 7.65, 8.05, 12.8, 8.35,               # axe bit
            faces({"north": "#head", "south": "#head", "west": "#edge",
                   "east": "#dark", "up": "#metal", "down": "#dark"})),
        box(4.8, 8.6, 7.7, 8.05, 9.5, 8.3, DARK),           # bearded lower edge
        box(4.2, 9.8, 7.6, 4.9, 12.4, 8.4, TRIM),           # edge bevel band
        col(12.8, 14.6, 0.6, 0.45, BLADE),                  # top spike
        col(14.6, 16.0, 0.3, 0.35, BLADE),                  # spike point
        box(8.05, 8.2, 7.75, 10.4, 9.4, 8.25, DARK),        # beak
        box(9.6, 7.0, 7.8, 10.4, 8.4, 8.2, DARK),           # downward hook
    ]


def build_war_pick():
    return [
        col(0.0, 0.5, 0.95, 0.95, DARK),
        col(0.5, 7.6, 0.8, 0.8, SHAFT),
        col(1.7, 4.2, 0.98, 0.98, GRIP),
        col(1.5, 1.8, 1.02, 1.02, TRIM),
        col(7.6, 8.4, 1.05, 1.05, METAL),                   # socket
        box(6.9, 8.4, 7.5, 9.1, 10.6, 8.5, METAL),          # head block
        box(9.1, 9.0, 7.65, 11.6, 10.0, 8.35, BLADE),       # pick arm
        box(11.6, 9.25, 7.75, 13.2, 9.75, 8.25, BLADE),     # pick taper
        box(13.2, 9.4, 7.85, 13.9, 9.6, 8.15, BLADE),       # pick point
        box(4.6, 8.9, 7.6, 6.9, 10.1, 8.4, DARK),           # hammer poll
        box(4.1, 9.05, 7.7, 4.7, 9.95, 8.3, TRIM),          # poll face plate
    ]


def build_battleaxe():
    return [
        col(0.0, 0.5, 0.95, 0.95, DARK),
        col(0.5, 8.4, 0.8, 0.8, SHAFT),
        col(1.7, 4.3, 0.98, 0.98, GRIP),
        col(1.5, 1.8, 1.02, 1.02, TRIM),
        col(8.4, 9.2, 1.05, 1.05, METAL),                   # socket
        box(3.2, 9.0, 7.6, 7.35, 13.2, 8.4,                 # left bit
            faces({"north": "#head", "south": "#head", "west": "#edge",
                   "east": "#dark", "up": "#metal", "down": "#dark"})),
        box(3.8, 8.2, 7.7, 7.35, 9.2, 8.3, DARK),           # left beard
        box(8.65, 9.0, 7.6, 12.8, 13.2, 8.4,                # right bit
            faces({"north": "#head", "south": "#head", "east": "#edge",
                   "west": "#dark", "up": "#metal", "down": "#dark"})),
        box(8.65, 8.2, 7.7, 12.2, 9.2, 8.3, DARK),          # right beard
        box(3.2, 9.4, 7.5, 3.9, 12.8, 8.5, TRIM),           # left edge bevel
        box(12.1, 9.4, 7.5, 12.8, 12.8, 8.5, TRIM),         # right edge bevel
        col(13.2, 14.2, 0.7, 0.5, BLADE),                   # top horn
    ]


def build_greatsword():
    return [
        col(0.0, 0.8, 1.4, 1.4, TRIM),                      # pommel
        col(0.8, 4.0, 0.95, 0.95, GRIP),                    # long grip
        col(1.8, 2.1, 1.0, 1.0, TRIM),                      # grip ring
        col(3.2, 3.5, 1.0, 1.0, TRIM),                      # grip ring
        box(4.3, 4.0, 7.3, 11.7, 4.8, 8.7, GUARD),          # wide crossguard
        box(3.7, 3.65, 7.4, 4.7, 5.15, 8.6, DARK),          # guard finial L
        box(11.3, 3.65, 7.4, 12.3, 5.15, 8.6, DARK),        # guard finial R
        col(4.75, 6.2, 1.5, 0.4, METAL),                    # ricasso
        col(6.2, 11.6, 2.6, 0.42, BLADE),                   # blade
        box(7.6, 6.4, 8.23, 8.4, 12.6, 8.31, DARK),         # fuller groove
        col(11.6, 13.9, 2.2, 0.4, BLADE),                   # blade taper
        col(13.9, 15.2, 1.5, 0.36, BLADE),                  # blade taper
        col(15.2, 16.0, 0.7, 0.3, BLADE),                   # point
    ]


def build_flail():
    return [
        col(0.0, 0.5, 1.1, 1.1, DARK),                      # pommel
        col(0.5, 4.2, 0.8, 0.8, SHAFT),                     # handle
        col(0.9, 2.8, 1.0, 1.0, GRIP),                      # grip wrap
        col(4.0, 4.3, 1.0, 1.0, TRIM),                      # collar
        col(4.3, 5.1, 0.45, 0.45, CHAIN),                   # chain links
        col(5.1, 5.9, 0.45, 0.45, CHAIN, x_offset=0.25),
        col(5.9, 6.7, 0.45, 0.45, CHAIN, x_offset=-0.2),
        col(6.7, 7.5, 0.45, 0.45, CHAIN, x_offset=0.15),
        col(7.5, 8.1, 0.45, 0.45, CHAIN, x_offset=-0.1),
        box(7.1, 8.6, 7.1, 9.3, 10.8, 9.3, METAL),          # spiked ball
        col(10.8, 11.8, 0.5, 0.5, BLADE),                   # top spike
        col(7.6, 8.6, 0.5, 0.5, BLADE),                     # bottom spike
        box(9.3, 9.2, 7.7, 10.1, 10.0, 8.3, BLADE),         # right spike
        box(6.3, 9.2, 7.7, 7.1, 10.0, 8.3, BLADE),          # left spike
        box(6.9, 9.4, 6.9, 9.5, 9.8, 9.5, TRIM),            # trim band
    ]


def build_mace():
    return [
        col(0.0, 0.5, 0.95, 0.95, DARK),
        col(0.5, 6.6, 0.8, 0.8, SHAFT),
        col(1.6, 4.0, 1.0, 1.0, GRIP),
        col(1.4, 1.7, 1.04, 1.04, TRIM),
        col(6.6, 7.3, 1.1, 1.1, METAL),                     # neck
        col(7.3, 10.6, 1.5, 1.5, DARK),                     # head core
        box(5.7, 7.9, 7.65, 10.3, 10.0, 8.35, METAL),       # X flange
        box(7.65, 7.9, 5.7, 8.35, 10.0, 10.3, METAL),       # Z flange
        col(10.6, 11.9, 0.55, 0.55, BLADE),                 # crown spike
        col(11.9, 12.6, 0.3, 0.3, BLADE),                   # spike point
        col(7.15, 7.5, 1.75, 1.75, TRIM),                   # collar ring
    ]


def build_boomerang():
    """Bent V silhouette; built with per-element rotations, no global tilt."""
    left = box(2.2, 7.35, 7.6, 7.6, 8.65, 8.4,
               faces({"north": "#head", "south": "#head", "up": "#edge",
                      "down": "#dark", "west": "#dark", "east": "#dark"}),
               rotation={"origin": [8, 8, 8], "axis": "z", "angle": -45})
    right = box(8.4, 7.35, 7.6, 13.8, 8.65, 8.4,
                faces({"north": "#head", "south": "#head", "up": "#edge",
                       "down": "#dark", "east": "#dark", "west": "#dark"}),
                rotation={"origin": [8, 8, 8], "axis": "z", "angle": 45})
    left_edge = box(2.2, 8.4, 7.62, 7.6, 8.65, 8.38,
                    faces({"north": "#edge", "south": "#edge", "up": "#edge"}),
                    rotation={"origin": [8, 8, 8], "axis": "z", "angle": -45})
    right_edge = box(8.4, 8.4, 7.62, 13.8, 8.65, 8.38,
                     faces({"north": "#edge", "south": "#edge", "up": "#edge"}),
                     rotation={"origin": [8, 8, 8], "axis": "z", "angle": 45})
    elbow = box(7.35, 7.55, 7.6, 8.65, 8.6, 8.4, SHAFT, rotation=NO_ROTATION)
    binding = box(7.45, 7.7, 7.5, 8.55, 8.45, 8.5, CLOTH, rotation=NO_ROTATION)
    return [left, right, left_edge, right_edge, elbow, binding]


def build_javelin():
    return [
        col(0.0, 0.5, 0.6, 0.6, DARK),
        col(0.5, 11.2, 0.55, 0.55, SHAFT),
        col(5.6, 7.8, 0.72, 0.72, GRIP),
        col(5.4, 5.7, 0.78, 0.78, TRIM),
        box(7.35, 1.0, 8.75, 8.65, 3.4, 9.5, CLOTH),        # fletching (south)
        box(7.35, 1.0, 6.5, 8.65, 3.4, 7.25, CLOTH),        # fletching (north)
        box(8.75, 1.2, 7.35, 9.5, 3.2, 8.65, CLOTH),        # fletching (east)
        col(11.2, 11.9, 0.72, 0.72, METAL),                 # socket
        col(11.9, 13.8, 1.05, 0.3, BLADE),                  # blade
        col(13.8, 14.9, 0.62, 0.28, BLADE),                 # blade taper
        col(14.9, 15.6, 0.3, 0.26, BLADE),                  # point
    ]


def build_throwing_knife():
    return [
        col(0.0, 0.9, 1.2, 1.2, METAL),                     # ring pommel
        col(0.9, 2.9, 0.8, 0.8, GRIP),
        col(1.6, 1.9, 0.86, 0.86, TRIM),
        box(6.7, 2.9, 7.5, 9.3, 3.35, 8.5, GUARD),          # small guard
        col(3.35, 6.8, 1.4, 0.3, BLADE),                    # blade
        col(6.8, 8.0, 0.8, 0.28, BLADE),                    # blade taper
        col(8.0, 8.8, 0.35, 0.24, BLADE),                   # point
    ]


FAMILIES = {
    "spear": build_spear,
    "dagger": build_dagger,
    "rapier": build_rapier,
    "glaive": build_glaive,
    "halberd": build_halberd,
    "war_pick": build_war_pick,
    "battleaxe": build_battleaxe,
    "greatsword": build_greatsword,
    "flail": build_flail,
    "mace": build_mace,
    "boomerang": build_boomerang,
    "javelin": build_javelin,
    "throwing_knife": build_throwing_knife,
}

# Family-specific display tuning. The transforms mirror vanilla item/handheld
# (which expects a diagonal sprite) because the geometry is authored on that
# same diagonal.
BASE_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5],
                              "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5],
                             "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13],
                              "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13],
                             "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0],
               "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0],
              "scale": [1.0, 1.0, 1.0]},
}

# Polearms are carried lower and further forward; short blades are held closer.
FAMILY_DISPLAY_OVERRIDES = {
    "spear": {"thirdperson_righthand": {"rotation": [0, -90, 50], "translation": [0, 4.4, 0.5],
                                        "scale": [0.9, 0.9, 0.9]},
              "thirdperson_lefthand": {"rotation": [0, 90, -50], "translation": [0, 4.4, 0.5],
                                       "scale": [0.9, 0.9, 0.9]},
              "firstperson_righthand": {"rotation": [0, -90, 12], "translation": [1.13, 3.4, 1.13],
                                        "scale": [0.72, 0.72, 0.72]}},
    "glaive": {"thirdperson_righthand": {"rotation": [0, -90, 45], "translation": [0, 4.4, 0.5],
                                         "scale": [0.9, 0.9, 0.9]},
               "firstperson_righthand": {"rotation": [0, -90, 10], "translation": [1.13, 3.4, 1.13],
                                         "scale": [0.72, 0.72, 0.72]}},
    "halberd": {"thirdperson_righthand": {"rotation": [0, -90, 45], "translation": [0, 4.6, 0.5],
                                          "scale": [0.92, 0.92, 0.92]},
                "firstperson_righthand": {"rotation": [0, -90, 10], "translation": [1.13, 3.4, 1.13],
                                          "scale": [0.72, 0.72, 0.72]}},
    "greatsword": {"thirdperson_righthand": {"rotation": [0, -90, 60], "translation": [0, 4.2, 0.5],
                                             "scale": [0.9, 0.9, 0.9]},
                   "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13],
                                             "scale": [0.72, 0.72, 0.72]},
                   "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0],
                           "scale": [0.92, 0.92, 0.92]}},
    "boomerang": {"thirdperson_righthand": {"rotation": [0, -90, 40], "translation": [0, 3.0, 0.5],
                                            "scale": [0.8, 0.8, 0.8]},
                  "firstperson_righthand": {"rotation": [0, -90, 20], "translation": [1.13, 3.2, 1.13],
                                            "scale": [0.7, 0.7, 0.7]}},
}

TEXTURE_VARIABLES = ["head", "edge", "metal", "dark", "trim", "shaft", "grip",
                     "cloth", "chain", "gem"]

DEFAULT_TEXTURES = {
    "head": "mex:item/parts/steel_head",
    "edge": "mex:item/parts/steel_edge",
    "metal": "mex:item/parts/steel_metal",
    "dark": "mex:item/parts/steel_dark",
    "trim": "mex:item/parts/steel_trim",
    "shaft": "mex:item/parts/shaft_wood",
    "grip": "mex:item/parts/grip_leather",
    "cloth": "mex:item/parts/wrap_cloth",
    "chain": "mex:item/parts/chain_link",
    "gem": "mex:item/parts/gem_clear",
}


def material_textures(material):
    pal = MATERIALS[material]
    return {
        "head": f"mex:item/parts/{material}_head",
        "edge": f"mex:item/parts/{material}_edge",
        "metal": f"mex:item/parts/{material}_metal",
        "dark": f"mex:item/parts/{material}_dark",
        "trim": f"mex:item/parts/{material}_trim",
        "shaft": "mex:item/parts/shaft_wood",
        "grip": "mex:item/parts/grip_leather",
        "cloth": "mex:item/parts/wrap_cloth",
        "chain": "mex:item/parts/chain_link",
        "gem": f"mex:item/parts/gem_{material}",
    }


def display_for(family):
    display = json.loads(json.dumps(BASE_DISPLAY))
    for key, value in FAMILY_DISPLAY_OVERRIDES.get(family, {}).items():
        display[key] = value
    return display


def write_base_model(name, elements, family):
    model = {
        "credit": "Made by Almuddaththir",
        "textures": dict(DEFAULT_TEXTURES),
        "elements": elements,
        "display": display_for(family),
    }
    path = f"{BASE_MODELS}/{name}.json"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as handle:
        json.dump(model, handle, indent=2)
    return path


def write_item_model(item_name, base_name, textures):
    model = {"parent": f"mex:item/base/{base_name}", "textures": textures}
    path = f"{ITEM_MODELS}/{item_name}.json"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as handle:
        json.dump(model, handle, indent=2)
    return path


# --------------------------------------------------------------------------
# Legendary geometry: family silhouette plus unique ornaments and a gem
# --------------------------------------------------------------------------

def legendary_extras(legendary_id):
    """Unique ornaments added on top of the family silhouette."""
    extras = {
        "stormpiercer": [  # forked lightning tip + storm rings
            box(7.6, 15.4, 7.7, 8.4, 16.4, 8.3, BLADE),
            box(6.6, 14.6, 7.75, 7.4, 15.6, 8.25, BLADE),
            box(8.6, 14.6, 7.75, 9.4, 15.6, 8.25, BLADE),
            col(9.8, 10.2, 1.75, 1.75, TRIM),
            col(10.6, 11.0, 1.75, 1.75, TRIM),
            col(5.2, 5.7, 1.6, 1.6, GEM),
        ],
        "emberfang": [  # burning serrations along the spine
            box(6.0, 6.4, 7.6, 6.9, 7.4, 8.4, BLADE),
            box(6.0, 8.2, 7.6, 6.9, 9.2, 8.4, BLADE),
            col(3.9, 4.6, 2.0, 1.4, GEM),
            col(1.6, 2.0, 1.5, 1.5, TRIM),
        ],
        "crimson_needle": [  # needle guard and blood groove
            box(6.9, 3.2, 6.9, 9.1, 4.0, 9.1, METAL),
            box(7.7, 5.0, 8.36, 8.3, 12.6, 8.42, DARK),
            col(0.4, 1.1, 1.7, 1.7, GEM),
        ],
        "reaper_of_the_long_field": [  # hooked reaping beard
            box(6.0, 9.4, 7.65, 8.0, 10.6, 8.35, BLADE),
            box(10.6, 12.4, 7.7, 12.2, 13.4, 8.3, BLADE),
            col(4.6, 5.1, 1.5, 1.5, GEM),
        ],
        "kingsguard": [  # crown spikes and royal banding
            col(12.6, 13.4, 1.0, 0.8, TRIM),
            box(5.0, 12.8, 7.6, 5.8, 13.8, 8.4, TRIM),
            box(10.2, 12.8, 7.6, 11.0, 13.8, 8.4, TRIM),
            col(4.0, 4.6, 1.6, 1.6, GEM),
        ],
        "orefinder": [  # ore-sensing prongs and amber lens
            box(9.1, 10.0, 7.6, 10.6, 10.6, 8.4, TRIM),
            box(5.4, 8.4, 7.6, 6.9, 9.0, 8.4, TRIM),
            box(6.9, 8.6, 6.9, 9.1, 10.4, 9.1, GEM),
        ],
        "widowmaker": [  # notched blackened bits and red gem eyes
            box(3.4, 11.0, 7.4, 4.4, 12.0, 8.6, DARK),
            box(11.6, 11.0, 7.4, 12.6, 12.0, 8.6, DARK),
            box(7.3, 9.4, 6.9, 8.7, 10.4, 9.1, GEM),
        ],
        "oathkeeper": [  # winged guard and oath band
            box(2.6, 5.2, 7.3, 4.0, 6.6, 8.7, METAL),
            box(12.0, 5.2, 7.3, 13.4, 6.6, 8.7, METAL),
            box(1.8, 5.6, 7.4, 2.8, 6.4, 8.6, TRIM),
            box(13.2, 5.6, 7.4, 14.2, 6.4, 8.6, TRIM),
            col(2.4, 3.0, 1.5, 1.5, GEM),
        ],
        "soulchain": [  # extra chain links and soul gem
            col(7.3, 8.1, 0.75, 0.75, CHAIN, x_offset=0.35),
            box(7.2, 11.4, 7.2, 8.8, 12.6, 8.8, GEM),
        ],
        "titanfall": [  # siege collar and titan bands
            box(5.4, 7.4, 7.0, 10.6, 8.0, 9.0, TRIM),
            box(5.6, 10.2, 7.1, 10.4, 10.8, 8.9, TRIM),
            col(8.6, 9.4, 2.2, 2.2, GEM),
        ],
        "returning_echo": [  # twin echo prongs braced against the arms
            box(4.6, 8.9, 7.45, 5.6, 9.9, 8.55, BLADE,
               rotation={"origin": [8, 8, 8], "axis": "z", "angle": -45}),
            box(10.4, 8.9, 7.45, 11.4, 9.9, 8.55, BLADE,
               rotation={"origin": [8, 8, 8], "axis": "z", "angle": 45}),
            box(7.3, 6.9, 6.9, 8.7, 7.6, 9.1, GEM, rotation=NO_ROTATION),
        ],
        "skyfall": [  # sky band and fletched glory
            col(9.4, 9.9, 1.1, 1.1, TRIM),
            box(6.4, 2.4, 7.2, 7.3, 4.4, 8.8, CLOTH),
            box(8.7, 2.4, 7.2, 9.6, 4.4, 8.8, CLOTH),
            col(10.2, 10.7, 1.05, 1.05, GEM),
        ],
        "whisperwind": [  # silent wrap and pale gem
            col(1.4, 2.2, 1.25, 1.25, CLOTH),
            col(2.2, 2.6, 1.2, 1.2, TRIM),
            col(0.2, 0.9, 1.35, 1.35, GEM),
        ],
    }
    return extras.get(legendary_id, [])


# --------------------------------------------------------------------------
# Emission
# --------------------------------------------------------------------------

def main():
    random.seed(20261201)
    os.makedirs(PART_TEXTURES, exist_ok=True)
    os.makedirs(BASE_MODELS, exist_ok=True)
    os.makedirs(ITEM_MODELS, exist_ok=True)

    written_textures = 0
    for material, pal in MATERIALS.items():
        write_png(f"{PART_TEXTURES}/{material}_head.png", tex_head(material, pal))
        write_png(f"{PART_TEXTURES}/{material}_edge.png", tex_edge(material, pal))
        write_png(f"{PART_TEXTURES}/{material}_metal.png", tex_metal(material, pal))
        write_png(f"{PART_TEXTURES}/{material}_dark.png", tex_dark(material, pal))
        write_png(f"{PART_TEXTURES}/{material}_trim.png", tex_trim(material, pal))
        write_png(f"{PART_TEXTURES}/gem_{material}.png",
                  tex_gem(material, pal["trim"]))
        written_textures += 6

    write_png(f"{PART_TEXTURES}/shaft_wood.png", tex_shaft())
    write_png(f"{PART_TEXTURES}/grip_leather.png", tex_grip())
    write_png(f"{PART_TEXTURES}/wrap_cloth.png", tex_cloth())
    write_png(f"{PART_TEXTURES}/chain_link.png", tex_chain())
    write_png(f"{PART_TEXTURES}/gem_clear.png", tex_gem("clear", (226, 240, 255)))
    written_textures += 5

    for legendary_id, (gem, trim, _body) in LEGENDARY_GEMS.items():
        write_png(f"{PART_TEXTURES}/gem_{legendary_id}.png", tex_gem(legendary_id, gem))
        write_png(f"{PART_TEXTURES}/trim_{legendary_id}.png",
                  tex_trim(legendary_id, {"trim": trim}))
        written_textures += 2

    craftable = ["wood", "flint", "stone", "copper", "bronze", "iron", "gold",
                 "steel", "diamond", "netherite"]

    # Family base models (one per family).
    base_models = 0
    for family, builder in FAMILIES.items():
        write_base_model(family, builder(), family)
        base_models += 1

    # Per-material child models.
    item_models = 0
    for family in FAMILIES:
        for material in craftable:
            name = f"{material}_{family}"
            write_item_model(name, family, material_textures(material))
            item_models += 1
            # The old flat sprites are replaced by real 3D models.
            stale = f"{ROOT}/textures/item/{name}.png"
            if os.path.exists(stale):
                os.remove(stale)

    # Legendary weapons: unique base model + gem/trim accent per item.
    legendary_models = 0
    from_legendary_family = {
        "stormpiercer": "spear", "emberfang": "dagger", "crimson_needle": "rapier",
        "reaper_of_the_long_field": "glaive", "kingsguard": "halberd",
        "orefinder": "war_pick", "widowmaker": "battleaxe", "oathkeeper": "greatsword",
        "soulchain": "flail", "titanfall": "mace", "returning_echo": "boomerang",
        "skyfall": "javelin", "whisperwind": "throwing_knife",
    }
    from_legendary_material = {
        "stormpiercer": "steel", "emberfang": "steel", "crimson_needle": "diamond",
        "reaper_of_the_long_field": "netherite", "kingsguard": "steel",
        "orefinder": "diamond", "widowmaker": "netherite", "oathkeeper": "steel",
        "soulchain": "netherite", "titanfall": "netherite", "returning_echo": "bronze",
        "skyfall": "diamond", "whisperwind": "steel",
    }
    for legendary_id, family in from_legendary_family.items():
        base_name = f"legendary_{legendary_id}"
        elements = FAMILIES[family]() + legendary_extras(legendary_id)
        write_base_model(base_name, elements, family)
        base_models += 1
        material = from_legendary_material[legendary_id]
        textures = material_textures(material)
        textures["gem"] = f"mex:item/parts/gem_{legendary_id}"
        textures["trim"] = f"mex:item/parts/trim_{legendary_id}"
        write_item_model(legendary_id, base_name, textures)
        legendary_models += 1

    print(f"weapon models: {base_models} base ({len(FAMILIES)} families + "
          f"{legendary_models} legendary), {item_models} material variants, "
          f"{written_textures} part textures")

    # ---- self validation -------------------------------------------------
    problems = []
    for root, _dirs, files in os.walk(f"{ROOT}/models/item"):
        for file_name in files:
            if not file_name.endswith(".json"):
                continue
            path = os.path.join(root, file_name)
            with open(path) as handle:
                data = json.load(handle)
            parent = data.get("parent")
            if parent and parent.startswith("mex:"):
                parent_path = f"{ROOT}/models/{parent.split(':')[1]}.json"
                if not os.path.exists(parent_path):
                    problems.append(f"{path}: missing parent {parent}")
            for variable, reference in data.get("textures", {}).items():
                if not isinstance(reference, str) or not reference.startswith("mex:"):
                    continue
                texture_path = f"{ROOT}/textures/{reference.split(':')[1]}.png"
                if not os.path.exists(texture_path):
                    problems.append(f"{path}: missing texture {reference}")
            for element in data.get("elements", []):
                if "rotation" in element and element["rotation"]["angle"] not in (
                        0, 22.5, -22.5, 45, -45):
                    problems.append(f"{path}: unsupported rotation angle")
                for face_name, face in element.get("faces", {}).items():
                    uv = face.get("uv")
                    if not uv or len(uv) != 4:
                        problems.append(f"{path}: face {face_name} without uv")
                    for value in (element["from"] + element["to"]):
                        if value < -16 or value > 32:
                            problems.append(f"{path}: element outside model space")
    if problems:
        print(f"WEAPON MODEL VALIDATION FAILED ({len(problems)} problems)")
        for problem in problems[:30]:
            print("  " + problem)
        raise SystemExit(1)
    print("weapon model validation passed")


if __name__ == "__main__":
    main()
