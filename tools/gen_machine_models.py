#!/usr/bin/env python3
"""Generate detailed 3D block models, textures and blockstates for the nine MEX machines.

Every machine used to be a `block/cube_all` cube with one 16x16 texture, so all nine
looked identical apart from tint. Each machine now gets its own silhouette built from
cuboid elements - firebox doors, chimneys, hoppers, grinding wheels, gantry frames,
cooling fins, quench troughs, press columns, rune rings, cauldron legs, training-dummy
posts - plus a per-machine 16x16 texture atlas (plating / tinted panel / sooty interior /
accent trim).

Machines also animate for real, not decoratively: `MexMachineBlock` carries a `lit`
blockstate property that the tile entity sets while it is processing (and the testing
dummy sets for a moment after each hit). The lit variant swaps the glow faces to an
animated texture strip (fire flicker, spinning wheel, rune pulse, energy sweep, hit
flash) and the block emits light, so a machine's state is visible without opening it.

Front of every model is the north (-Z) face, matching `HorizontalBlock.FACING` and the
facing-aware blockstates. Standard library only.
"""
import json
import math
import os
import random
import struct
import zlib

ROOT = "src/main/resources/assets/mex"
MODELS = f"{ROOT}/models/block"
TEXTURES = f"{ROOT}/textures/block"
BLOCKSTATES = f"{ROOT}/blockstates"

# Atlas quadrants of each machine's 16x16 texture.
QUADRANT = {
    "steel": (0, 0, 8, 8),
    "panel": (8, 0, 16, 8),
    "dark": (0, 8, 8, 16),
    "trim": (8, 8, 16, 16),
}

FACES = ("north", "south", "west", "east", "up", "down")

TINT = {
    "foundry": (206, 96, 44), "grinder": (150, 160, 176), "assembler": (86, 148, 200),
    "tempering": (216, 132, 44), "salvage": (132, 118, 92), "rune": (146, 96, 208),
    "alloy": (204, 160, 62), "processor": (86, 178, 132), "dummy": (176, 146, 100),
}

GLOW_STYLE = {
    "foundry": "fire", "tempering": "fire", "alloy": "fire", "salvage": "fire",
    "grinder": "spin", "rune": "pulse", "assembler": "energy", "processor": "energy",
    "dummy": "flash",
}


# ---------------------------------------------------------------- PNG helpers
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


# ------------------------------------------------------------------ textures
def tex_atlas(name, tint):
    """16x16 atlas: plating / tinted panel / sooty interior / accent trim."""
    steel = (126, 132, 142)
    rng = random.Random(name)
    img = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if x < 8 and y < 8:            # riveted steel plating
                factor = 1.0
                if x in (0, 7) or y in (0, 7):
                    factor = 1.22
                elif x in (1, 6) or y in (1, 6):
                    factor = 0.78
                img[y][x] = shade(steel, factor) + (255,)
            elif x >= 8 and y < 8:         # tinted control panel with vent slits
                base = tint
                factor = 1.0 + rng.uniform(-0.04, 0.04)
                if y % 3 == 0:
                    factor *= 0.72
                if x in (8, 15) or y in (0, 7):
                    factor *= 1.18
                img[y][x] = shade(base, factor) + (255,)
            elif x < 8:                     # sooty interior
                factor = 0.86 + rng.uniform(-0.08, 0.08)
                if (x + y) % 5 == 0:
                    factor *= 0.7
                img[y][x] = shade((58, 56, 60), factor) + (255,)
            else:                           # accent trim band
                factor = 1.0 + 0.18 * math.sin((x - 8) / 7.0 * math.pi)
                if y in (8, 15):
                    factor *= 0.8
                img[y][x] = shade(tint, factor * 0.9) + (255,)
    # rivets on the plating quadrant
    for rx, ry in ((2, 2), (5, 2), (2, 5), (5, 5)):
        img[ry][rx] = shade(steel, 1.7) + (255,)
        img[ry + 1][rx] = shade(steel, 0.6) + (255,)
    return img


def glow_frames(name, tint, frames=8):
    """Animated glow strip: list of 16x16 frames, stacked vertically."""
    style = GLOW_STYLE.get(name, "fire")
    out = []
    for frame in range(frames):
        img = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
        phase = frame / float(frames)
        for y in range(16):
            for x in range(16):
                if style == "fire":
                    flicker = (math.sin(phase * 2 * math.pi + y * 0.55)
                               + math.sin(phase * 4 * math.pi + x * 0.7)) * 0.5
                    intensity = max(0.0, 1.0 - abs(y - 8) / 9.0 + flicker * 0.35)
                    base = (255, 140, 40) if intensity > 0.55 else tint
                    img[y][x] = shade(base, 0.35 + intensity * 0.95) + (255,)
                elif style == "spin":
                    angle = phase * 2 * math.pi
                    dx, dy = x - 7.5, y - 7.5
                    radius = math.hypot(dx, dy)
                    if radius > 7.2:
                        continue
                    spoke = math.sin(math.atan2(dy, dx) * 4 + angle)
                    factor = 1.5 if spoke > 0.55 else (0.55 if spoke < -0.55 else 0.95)
                    if radius < 2.0:
                        factor = 1.7
                    img[y][x] = shade(tint, factor) + (255,)
                elif style == "pulse":
                    wave = 0.5 + 0.5 * math.sin(phase * 2 * math.pi)
                    dx, dy = x - 7.5, y - 7.5
                    radius = math.hypot(dx, dy)
                    if radius > 7.4:
                        continue
                    factor = 0.4 + wave * 1.2 - radius * 0.06
                    img[y][x] = shade(tint, max(0.2, factor)) + (255,)
                elif style == "energy":
                    sweep = int(phase * 16) % 16
                    distance = min(abs(y - sweep), 16 - abs(y - sweep))
                    factor = 1.6 - distance * 0.16
                    img[y][x] = shade(tint, max(0.25, factor)) + (255,)
                else:  # flash
                    factor = 1.9 if frame < 2 else max(0.3, 1.4 - frame * 0.2)
                    img[y][x] = shade(tint, factor) + (255,)
        out.append(img)
    return out


def tex_glow_off(name, tint):
    img = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            img[y][x] = shade(tint, 0.22) + (255,)
    return img


# -------------------------------------------------------------------- models
def element(x0, y0, z0, x1, y1, z1, role, front=None):
    faces = {}
    for face in FACES:
        face_role = role
        if face == "north" and front:
            face_role = front
        u0, v0, u1, v1 = QUADRANT[face_role]
        faces[face] = {"uv": [u0, v0, u1, v1], "texture": f"#{face_role}"}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def glow_element(x0, y0, z0, x1, y1, z1, faces=None):
    faces = faces or FACES
    return {"from": [x0, y0, z0], "to": [x1, y1, z1],
            "faces": {face: {"uv": [0, 0, 16, 16], "texture": "#glow"} for face in faces}}


# Part lists: (from, to, role, front_role or None)
def parts_foundry():
    return [
        ((2, 0, 2), (14, 10, 14), "steel", None),
        ((1, 0, 1), (15, 1, 15), "dark", None),
        ((1, 10, 1), (15, 12, 15), "trim", None),
        ((5, 12, 5), (11, 16, 11), "dark", None),
        ((4, 2, 1), (12, 8, 2), "dark", "glow"),
        ((3, 1, 1), (4, 9, 2), "trim", None),
        ((12, 1, 1), (13, 9, 2), "trim", None),
        ((3, 8, 1), (13, 9, 2), "trim", None),
        ((1, 3, 5), (2, 7, 7), "dark", None),
        ((14, 3, 5), (15, 7, 7), "dark", None),
        ((1, 3, 9), (2, 7, 11), "dark", None),
        ((14, 3, 9), (15, 7, 11), "dark", None),
        ((4, 10, 4), (12, 11, 12), "panel", None),
    ]


def parts_grinder():
    return [
        ((2, 0, 3), (14, 10, 14), "steel", None),
        ((1, 0, 2), (15, 1, 15), "dark", None),
        ((4, 2, 1), (12, 9, 3), "dark", "glow"),
        ((3, 1, 1), (4, 10, 3), "trim", None),
        ((12, 1, 1), (13, 10, 3), "trim", None),
        ((4, 10, 4), (12, 12, 12), "panel", None),
        ((6, 12, 6), (10, 14, 10), "dark", None),
        ((6, 0, 0), (10, 2, 3), "trim", None),
        ((1, 4, 6), (2, 6, 8), "trim", None),
        ((14, 4, 6), (15, 6, 8), "trim", None),
        ((2, 4, 14), (14, 8, 15), "panel", None),
    ]


def parts_assembler():
    return [
        ((1, 0, 1), (15, 2, 15), "dark", None),
        ((2, 2, 2), (4, 13, 4), "steel", None),
        ((12, 2, 2), (14, 13, 4), "steel", None),
        ((2, 2, 12), (4, 13, 14), "steel", None),
        ((12, 2, 12), (14, 13, 14), "steel", None),
        ((2, 13, 2), (14, 14, 4), "trim", None),
        ((2, 13, 12), (14, 14, 14), "trim", None),
        ((2, 13, 4), (4, 14, 12), "trim", None),
        ((12, 13, 4), (14, 14, 12), "trim", None),
        ((6, 2, 6), (10, 5, 10), "panel", None),
        ((7, 5, 7), (9, 10, 9), "trim", "glow"),
        ((0, 8, 6), (2, 9, 10), "steel", None),
        ((14, 8, 6), (16, 9, 10), "steel", None),
        ((2, 7, 7), (3, 10, 9), "panel", None),
        ((13, 7, 7), (14, 10, 9), "panel", None),
    ]


def parts_tempering():
    return [
        ((1, 0, 2), (15, 8, 14), "steel", None),
        ((1, 0, 1), (15, 1, 15), "dark", None),
        ((4, 1, 1), (12, 7, 2), "dark", "glow"),
        ((3, 1, 1), (4, 8, 2), "trim", None),
        ((12, 1, 1), (13, 8, 2), "trim", None),
        ((2, 8, 3), (3, 11, 13), "dark", None),
        ((5, 8, 3), (6, 11, 13), "dark", None),
        ((10, 8, 3), (11, 11, 13), "dark", None),
        ((13, 8, 3), (14, 11, 13), "dark", None),
        ((3, 11, 3), (13, 13, 13), "panel", None),
        ((2, 13, 2), (14, 14, 14), "trim", None),
        ((4, 11, 4), (12, 12, 12), "dark", None),
        ((2, 2, 14), (14, 6, 15), "panel", None),
    ]


def parts_salvage():
    return [
        ((2, 0, 3), (14, 9, 14), "steel", None),
        ((1, 0, 2), (15, 1, 15), "dark", None),
        ((3, 9, 3), (13, 11, 13), "panel", None),
        ((5, 11, 5), (11, 13, 11), "dark", None),
        ((6, 3, 0), (10, 6, 2), "trim", None),
        ((5, 2, 0), (11, 7, 1), "steel", "glow"),
        ((1, 2, 4), (2, 8, 6), "trim", None),
        ((14, 2, 4), (15, 8, 6), "trim", None),
        ((2, 2, 14), (14, 5, 15), "panel", None),
        ((4, 5, 0), (12, 6, 1), "trim", None),
    ]


def parts_rune():
    return [
        ((2, 0, 2), (14, 3, 14), "dark", None),
        ((5, 3, 5), (11, 12, 11), "steel", None),
        ((3, 8, 3), (13, 10, 5), "trim", None),
        ((3, 8, 11), (13, 10, 13), "trim", None),
        ((3, 8, 5), (5, 10, 11), "trim", None),
        ((11, 8, 5), (13, 10, 11), "trim", None),
        ((6, 5, 4), (10, 9, 5), "panel", "glow"),
        ((6, 12, 6), (10, 13, 10), "trim", None),
        ((7, 13, 7), (9, 15, 9), "panel", "glow"),
        ((2, 3, 2), (5, 8, 5), "panel", None),
        ((11, 3, 2), (14, 8, 5), "panel", None),
    ]


def parts_dummy():
    return [
        ((3, 0, 3), (13, 1, 13), "dark", None),
        ((7, 1, 7), (9, 10, 9), "trim", None),
        ((3, 7, 7), (13, 8, 9), "steel", None),
        ((5, 3, 5), (11, 8, 11), "panel", None),
        ((6, 8, 6), (10, 12, 10), "panel", None),
        ((6, 4, 4), (10, 7, 5), "trim", "glow"),
        ((2, 9, 6), (4, 10, 10), "panel", None),
        ((12, 9, 6), (14, 10, 10), "panel", None),
    ]


def parts_alloy():
    return [
        ((2, 0, 2), (4, 3, 4), "dark", None),
        ((12, 0, 2), (14, 3, 4), "dark", None),
        ((2, 0, 12), (4, 3, 14), "dark", None),
        ((12, 0, 12), (14, 3, 14), "dark", None),
        ((3, 3, 3), (13, 11, 13), "steel", None),
        ((2, 11, 2), (14, 12, 14), "trim", None),
        ((5, 12, 5), (11, 14, 11), "dark", None),
        ((7, 14, 7), (9, 15, 9), "trim", None),
        ((1, 12, 5), (4, 15, 8), "panel", None),
        ((12, 12, 5), (15, 15, 8), "panel", None),
        ((3, 5, 2), (13, 7, 3), "panel", "glow"),
        ((2, 5, 5), (3, 7, 11), "panel", "glow"),
        ((13, 5, 5), (14, 7, 11), "panel", "glow"),
    ]


def parts_processor():
    return [
        ((1, 0, 1), (15, 3, 15), "dark", None),
        ((2, 3, 2), (4, 14, 4), "steel", None),
        ((12, 3, 2), (14, 14, 4), "steel", None),
        ((2, 3, 12), (14, 14, 14), "steel", None),
        ((2, 14, 2), (14, 15, 14), "trim", None),
        ((5, 9, 5), (11, 12, 11), "panel", "glow"),
        ((7, 12, 7), (9, 14, 9), "trim", None),
        ((4, 3, 0), (12, 7, 3), "dark", "glow"),
        ((3, 3, 0), (4, 7, 3), "trim", None),
        ((12, 3, 0), (13, 7, 3), "trim", None),
        ((5, 3, 5), (11, 8, 11), "steel", None),
        ((2, 5, 14), (14, 9, 15), "panel", None),
    ]


MACHINES = {
    "foundry": parts_foundry,
    "grinder": parts_grinder,
    "assembler": parts_assembler,
    "tempering": parts_tempering,
    "salvage": parts_salvage,
    "rune": parts_rune,
    "dummy": parts_dummy,
    "alloy": parts_alloy,
    "processor": parts_processor,
}


def build_model(name, active):
    elements = []
    for (frm, to, role, front) in MACHINES[name]():
        if front == "glow" and active:
            # The lit variant draws the glow faces from the animated strip.
            faces = {}
            for face in FACES:
                if face == "north":
                    faces[face] = {"uv": [0, 0, 16, 16], "texture": "#glow"}
                else:
                    u0, v0, u1, v1 = QUADRANT[role]
                    faces[face] = {"uv": [u0, v0, u1, v1], "texture": f"#{role}"}
            elements.append({"from": list(frm), "to": list(to), "faces": faces})
        else:
            elements.append(element(frm[0], frm[1], frm[2], to[0], to[1], to[2],
                                    role, front if front != "glow" else "dark"))
    # Pure glow parts (crystal, seams) use the animated strip when lit.
    glow_only = [part for part in GLOW_PARTS.get(name, [])]
    for (frm, to) in glow_only:
        elements.append(glow_element(frm[0], frm[1], frm[2], to[0], to[1], to[2]))
    textures = {
        "steel": f"mex:block/{name}",
        "panel": f"mex:block/{name}",
        "dark": f"mex:block/{name}",
        "trim": f"mex:block/{name}",
        "glow": f"mex:block/{name}_glow" if active else f"mex:block/{name}_glow_off",
        "particle": f"mex:block/{name}",
    }
    return {"credit": "Made by Almuddaththir", "textures": textures, "elements": elements}


GLOW_PARTS = {
    "rune": [((7, 13, 7), (9, 15, 9))],
}


def main():
    os.makedirs(MODELS, exist_ok=True)
    os.makedirs(TEXTURES, exist_ok=True)
    os.makedirs(BLOCKSTATES, exist_ok=True)

    for name in MACHINES:
        tint = TINT[name]
        write_png(f"{TEXTURES}/{name}.png", 16, 16, tex_atlas(name, tint))
        write_png(f"{TEXTURES}/{name}_glow_off.png", 16, 16, tex_glow_off(name, tint))
        frames = glow_frames(name, tint)
        strip = []
        for frame in frames:
            strip.extend(frame)
        write_png(f"{TEXTURES}/{name}_glow.png", 16, 16 * len(frames), strip)
        with open(f"{TEXTURES}/{name}_glow.png.mcmeta", "w") as handle:
            json.dump({"animation": {"frametime": 2, "interpolate": False}}, handle)

        with open(f"{MODELS}/{name}.json", "w") as handle:
            json.dump(build_model(name, active=False), handle, indent=2)
        with open(f"{MODELS}/{name}_active.json", "w") as handle:
            json.dump(build_model(name, active=True), handle, indent=2)

        variants = {}
        for facing, rotation in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            variants[f"facing={facing},lit=false"] = {
                "model": f"mex:block/{name}", "y": rotation}
            variants[f"facing={facing},lit=true"] = {
                "model": f"mex:block/{name}_active", "y": rotation}
        with open(f"{BLOCKSTATES}/{name}.json", "w") as handle:
            json.dump({"variants": variants}, handle, indent=2)

        with open(f"{ROOT}/models/item/{name}.json", "w") as handle:
            json.dump({"parent": f"mex:block/{name}"}, handle, indent=2)

    print(f"machine models: {len(MACHINES)} machines, idle + lit variants, "
          f"animated glow strips, facing/lit blockstates")


if __name__ == "__main__":
    main()
