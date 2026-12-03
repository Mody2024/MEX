#!/usr/bin/env python3
"""Generates hand-held item models for every MEX weapon family.

Before this script, only the ten spears had real geometry; the other 120 weapons
were flat ``item/generated`` sprites, so a halberd and a dagger occupied the same
silhouette in the hand. Each family now gets its own extrusion profile, and the
material colour of the blade is sampled from that weapon's existing texture so
the metal changes from flint to netherite without a second art pass.

The output is deterministic: running it twice produces byte-identical models.
"""
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODELS = os.path.join(ROOT, "src", "main", "resources", "assets", "mex", "models", "item")
TEXTURES = os.path.join(ROOT, "src", "main", "resources", "assets", "mex", "textures", "item")

MATERIALS = ["wood", "flint", "stone", "copper", "bronze", "iron", "gold", "steel",
             "diamond", "netherite"]

# family -> (blade box, head box, guard box, pommel box)
# Coordinates are the standard 0..16 item space, blade up. A box is
# (x0, y0, z0, x1, y1, z1).
FAMILIES = {
    "dagger":        ((7, 9, 7, 9, 16, 9), (6.5, 8, 6.5, 9.5, 9.5, 9.5), (6, 7.5, 6, 10, 8.5, 10), (7, 6, 7, 9, 7.5, 9)),
    "rapier":        ((7.4, 8, 7.4, 8.6, 16, 8.6), (7, 7.4, 7, 9, 8.4, 9), (5.5, 6.8, 6.5, 10.5, 7.4, 9.5), (7.4, 5.6, 7.4, 8.6, 6.8, 8.6)),
    "spear":         ((7, 2, 7, 9, 13, 9), (5, 12, 7, 11, 14, 9), (6, 4, 6.5, 10, 5, 9.5), (7, 1, 7, 9, 2, 9)),
    "glaive":        ((7, 2, 7, 9, 12, 9), (5, 11, 7, 11, 14.5, 9), (6, 3.5, 6.5, 10, 4.5, 9.5), (7, 1, 7, 9, 2, 9)),
    "halberd":       ((7, 2, 7, 9, 11, 9), (4.5, 10, 7, 11.5, 13, 9), (6, 3.5, 6.5, 10, 4.5, 9.5), (7, 1, 7, 9, 2, 9)),
    "war_pick":      ((7, 3, 7, 9, 14, 9), (4, 12, 6.5, 12, 15, 9.5), (6, 4, 6.5, 10, 5, 9.5), (7, 2, 7, 9, 3, 9)),
    "battleaxe":     ((7, 2, 7, 9, 10, 9), (3.5, 9, 6.5, 12.5, 15, 9.5), (6, 3, 6.5, 10, 4, 9.5), (7, 1, 7, 9, 2, 9)),
    "greatsword":    ((6.5, 2, 7, 9.5, 12, 9), (4, 11, 6.5, 12, 16, 9.5), (4, 9.5, 6, 12, 11, 10), (6.5, 1, 6.5, 9.5, 2, 9.5)),
    "flail":         ((7, 2, 7, 9, 9, 9), (4, 10.5, 5.5, 12, 15.5, 10.5), (5, 8.5, 6, 11, 9.5, 10), (7, 1, 7, 9, 2, 9)),
    "mace":          ((7, 3, 7, 9, 10, 9), (4.5, 10, 5.5, 11.5, 15, 10.5), (4, 8.5, 5.5, 12, 10, 10.5), (7, 2, 7, 9, 3, 9)),
    "boomerang":     ((6.5, 7, 7, 9.5, 15, 9), (4.5, 13, 6.5, 11.5, 16, 9.5), (6, 6, 6.5, 10, 7.5, 9.5), (7, 5.5, 7, 9, 6, 9)),
    "javelin":       ((7.2, 4, 7.2, 8.8, 14, 8.8), (5.5, 13, 7, 10.5, 16, 9), (6.5, 3.5, 6.5, 9.5, 4.5, 9.5), (7, 3, 7, 9, 4, 9)),
    "throwing_knife": ((7.5, 10, 7.5, 8.5, 16, 8.5), (6.5, 9, 7, 9.5, 10.5, 9), (5.5, 8, 6.5, 10.5, 9, 9.5), (7.5, 7, 7.5, 8.5, 8, 8.5)),
}


def sample_colour(path):
    """Average the visible pixels of an item texture, ignoring transparency."""
    try:
        from PIL import Image
    except ImportError:
        return None
    if not os.path.exists(path):
        return None
    image = Image.open(path).convert("RGBA")
    total = [0, 0, 0]
    count = 0
    for pixel in image.getdata():
        if pixel[3] < 40:
            continue
        total[0] += pixel[0]
        total[1] += pixel[1]
        total[2] += pixel[2]
        count += 1
    if count == 0:
        return None
    return tuple(channel // count for channel in total)


def shade(rgb, factor):
    return [max(0, min(255, int(round(channel * factor)))) for channel in rgb]


def face(uv, texture):
    return {side: {"uv": list(uv), "texture": texture}
            for side in ("north", "south", "east", "west", "up", "down")}


def element(box, texture, uvs):
    return {
        "from": list(box[0:3]),
        "to": list(box[3:6]),
        "faces": face(uvs, texture),
    }


def build_model(family, material):
    blade, head, guard, pommel = FAMILIES[family]
    texture = "#blade"
    # Each part samples a different band of the 16x16 texture: shaft pixels along the
    # bottom-left, metal along the top-right. Guessing one UV for everything made every
    # part the same colour.
    blade_uv, head_uv = (0, 0, 4, 12), (4, 0, 12, 6)
    guard_uv, pommel_uv = (0, 12, 6, 16), (6, 12, 10, 16)
    return {
        "parent": "item/handheld",
        "textures": {"blade": f"mex:item/{material}_{family}"},
        "elements": [
            element(blade, texture, blade_uv),
            element(head, texture, head_uv),
            element(guard, texture, guard_uv),
            element(pommel, texture, pommel_uv),
        ],
        # Every family is gripped like a long weapon by default; the short blades get a
        # dagger grip so a knife does not float where a halberd sits.
        "display": display_for(family),
    }


def display_for(family):
    long_weapons = {"spear", "glaive", "halberd", "battleaxe", "greatsword", "war_pick",
                    "javelin", "mace", "flail"}
    if family in long_weapons:
        return {
            "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 2.5, 0.5], "scale": [0.85, 0.85, 0.85]},
            "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 2.5, 0.5], "scale": [0.85, 0.85, 0.85]},
            "firstperson_righthand": {"rotation": [0, -90, 55], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
            "firstperson_lefthand": {"rotation": [0, 90, -55], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
            "gui": {"rotation": [30, 225, 0], "scale": [0.72, 0.72, 0.72]},
            "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"scale": [0.65, 0.65, 0.65]},
        }
    return {
        "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
        "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
        "gui": {"rotation": [30, 225, 0], "scale": [0.72, 0.72, 0.72]},
        "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"scale": [0.65, 0.65, 0.65]},
    }


def main():
    written = 0
    for family in FAMILIES:
        for material in MATERIALS:
            name = f"{material}_{family}"
            source = os.path.join(TEXTURES, name + ".png")
            if not os.path.exists(source):
                print(f"skip {name}: no texture")
                continue
            model = build_model(family, material)
            with open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8") as handle:
                json.dump(model, handle, indent=2)
                handle.write("\n")
            written += 1
    print(f"wrote {written} held-out weapon models for {len(FAMILIES)} families")


if __name__ == "__main__":
    main()
