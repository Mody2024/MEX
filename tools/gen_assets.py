#!/usr/bin/env python3
"""Generate MEX models and procedural pixel-art textures (no external assets)."""
import json, os, math, random
from PIL import Image

ROOT = "src/main/resources/assets/mex"
os.makedirs(f"{ROOT}/models/item", exist_ok=True)
os.makedirs(f"{ROOT}/models/block", exist_ok=True)
os.makedirs(f"{ROOT}/blockstates", exist_ok=True)
os.makedirs(f"{ROOT}/textures/item", exist_ok=True)
os.makedirs(f"{ROOT}/textures/block", exist_ok=True)
os.makedirs(f"{ROOT}/textures/entity", exist_ok=True)
os.makedirs(f"{ROOT}/textures/gui", exist_ok=True)
os.makedirs(f"{ROOT}/textures/mob_effect", exist_ok=True)

METAL = {
    "copper": (200, 122, 60), "bronze": (176, 134, 66), "iron": (208, 212, 218),
    "gold": (232, 192, 80), "steel": (174, 184, 198), "netherite": (90, 74, 84),
    "tin": (198, 208, 214), "diamond": (98, 216, 208), "aether": (185, 140, 255),
}
OTHER = {
    "wood": (160, 112, 64), "flint": (110, 114, 120), "stone": (138, 138, 138),
    "leather": (120, 84, 52), "coke": (40, 40, 44), "slag": (92, 90, 86),
}
def base_of(mat):
    if mat in METAL: return METAL[mat]
    return OTHER.get(mat, (150, 150, 150))

def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c)

def px(img, x, y, c, a=255):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), (c[0], c[1], c[2], a))

# ---------- 16x16 item textures -------------------------------------------
def tex_ingot(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(5, 12):
        for x in range(2, 14):
            f = 1.12 - (y - 5) * 0.06 - abs(x - 8) * 0.012
            px(img, x, y, shade(c, f))
    for x in range(3, 13):
        px(img, x, 5, shade(c, 1.45))
    for y in range(5, 12):
        px(img, 2, y, shade(c, 0.62)); px(img, 13, y, shade(c, 0.62))
    for x in range(2, 14):
        px(img, x, 11, shade(c, 0.45))
    for x in range(5, 9): px(img, x, 7, shade(c, 1.6))
    return img

def tex_nugget(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    pts = [(8,4),(9,5),(10,6),(10,7),(9,8),(8,9),(7,9),(6,8),(5,7),(5,6),(6,5),(7,4)]
    for i,(x,y) in enumerate(pts):
        px(img, x, y, shade(c, 1.3 if i < 4 else 0.95))
    for x,y in [(8,6),(9,7),(7,7)]:
        px(img, x, y, shade(c, 1.5))
    return img

def tex_dust(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rnd = random.Random(hash(c) & 0xffff)
    for _ in range(70):
        x = rnd.randint(3, 12); y = rnd.randint(3, 12)
        px(img, x, y, shade(c, rnd.uniform(0.7, 1.5)))
    return img

def tex_shard(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for i in range(7):
        px(img, 7 + (i // 3), 13 - i, shade(c, 1.4 - i * 0.1))
        px(img, 8 + (i // 3), 13 - i, shade(c, 0.9))
    for x in range(5, 11):
        px(img, x, 13, shade(c, 0.6))
    return img

def tex_core(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 5.2:
                px(img, x, y, shade(c, 1.25 - d * 0.11))
    for x, y in [(7,7),(8,8),(8,7),(7,8)]:
        px(img, x, y, (240, 255, 255))
    for x, y in [(4,4),(11,11),(4,11),(11,4)]:
        px(img, x, y, shade(c, 1.6))
    return img

# ---------- weapon textures ------------------------------------------------
FAMILY_SHAPE = {
    # (bladeLen, bladeW, crossguard, headAtTip, extra)
    "spear":       (11, 3, 3, True,  0),
    "dagger":      (5,  3, 5, True,  0),
    "rapier":      (11, 2, 5, True,  0),
    "glaive":      (10, 4, 3, False, 1),
    "halberd":     (10, 5, 3, False, 2),
    "war_pick":    (7,  4, 3, False, 3),
    "battleaxe":   (8,  6, 3, False, 4),
    "greatsword":  (10, 4, 7, True,  0),
    "flail":       (8,  5, 2, False, 5),
    "mace":        (8,  5, 2, False, 6),
    "boomerang":   (9,  4, 0, False, 7),
    "javelin":     (11, 3, 4, True,  0),
    "throwing_knife": (6, 3, 5, True, 0),
}

def tex_weapon(mat, fam):
    """Draws a diagonal weapon sprite with a dark outline so it reads at 16px."""
    c = base_of(mat)
    handle = (104, 74, 46)
    dark = shade(c, 0.5)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    blen, bw, guard, head_tip, extra = FAMILY_SHAPE.get(fam, (10, 3, 3, True, 0))

    def cell(x, y, col, thick=1):
        # outline pass then fill, keeps the sprite crisp
        for ox in range(-thick, thick + 1):
            px(img, x + ox, y, dark)
        px(img, x, y, col)

    # Shaft runs bottom-left -> top-right; the last `blen` cells are the blade.
    steps = 14
    for i in range(steps):
        x, y = 1 + i, 14 - i
        if y < 0 or x > 15:
            break
        blade = i >= steps - blen
        if blade:
            for o in range(-1, 2):
                px(img, x, y + o, dark)
            px(img, x, y, shade(c, 1.18))
            px(img, x, y - 1, shade(c, 1.45))
            px(img, x, y + 1, shade(c, 0.82))
        else:
            for o in range(-1, 2):
                px(img, x, y + o, (48, 34, 22, 255))
            px(img, x, y, handle)
            px(img, x, y - 1, shade(handle, 1.25))
            px(img, x, y + 1, shade(handle, 0.8))

    hc = c
    tipx, tipy = 1 + steps - blen, 14 - (steps - blen)
    tx, ty = 1 + steps - 1, 14 - steps + 1
    if ty < 1:
        ty = 1

    # Guard
    gx, gy = tipx, tipy + 1
    for o in range(-2, 3):
        px(img, gx + o, gy, shade(hc if mat in METAL else handle, 1.1))
        px(img, gx + o, gy + 1, (48, 34, 22, 255))

    if extra == 1:      # glaive: long curved blade
        for i in range(6):
            px(img, tx - i, ty, shade(hc, 1.25))
            px(img, tx - i, ty + 1, shade(hc, 0.9))
            px(img, tx - i, ty + 2, shade(hc, 0.62))
    elif extra == 2:    # halberd
        for i in range(5):
            px(img, tx - i, ty - 1, shade(hc, 1.15))
            px(img, tx - i, ty, shade(hc, 1.4))
            px(img, tx - i, ty + 2, shade(hc, 0.78))
        px(img, tx, ty - 2, shade(hc, 1.6))
    elif extra == 3:    # war pick
        for i in range(4):
            px(img, tx - i, ty - i, shade(hc, 1.35))
            px(img, tx - i - 1, ty - i, shade(hc, 0.85))
    elif extra == 4:    # battleaxe
        for dx in range(-3, 3):
            for dy in range(-2, 3):
                if abs(dx) + abs(dy) <= 4:
                    px(img, tx + dx, ty + dy, shade(hc, 1.25 - abs(dx) * 0.09))
        for dy in range(-2, 3):
            px(img, tx - 4, ty + dy, shade(hc, 0.6))
    elif extra == 5:    # flail
        for i in range(4):
            px(img, tx - i, ty + i, (120, 124, 130, 255))
        for dx in range(-3, 4):
            for dy in range(-3, 4):
                d = math.hypot(dx, dy)
                if d <= 2.4:
                    px(img, tx - 4 + dx, ty + 4 + dy, shade(hc, 1.25 - d * 0.12))
    elif extra == 6:    # mace
        for dx in range(-3, 4):
            for dy in range(-3, 4):
                if abs(dx) <= 2 and abs(dy) <= 2:
                    px(img, tx + dx, ty + dy, shade(hc, 1.2 - abs(dx) * 0.07))
        for dx, dy in [(-3, 0), (3, 0), (0, -3), (0, 3)]:
            px(img, tx + dx, ty + dy, shade(hc, 1.5))
    elif extra == 7:    # boomerang
        for i in range(7):
            px(img, 3 + i, 12 - i // 2, shade(hc, 1.3))
            px(img, 3 + i, 13 - i // 2, shade(hc, 0.78))
        for i in range(5):
            px(img, 9, 7 + i, shade(hc, 1.15))
            px(img, 10, 7 + i, shade(hc, 0.7))
    else:
        for dy in range(-1, 2):
            px(img, tx, ty + dy, shade(hc, 1.35 - abs(dy) * 0.2))
        px(img, tx, ty - 2, shade(hc, 1.6))
    return img

# ---------- blocks --------------------------------------------------------
def tex_ore(c, deep=False):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    stone = (108, 108, 112) if deep else (128, 128, 130)
    rnd = random.Random(hash((c, deep)) & 0xffff)
    for y in range(16):
        for x in range(16):
            px(img, x, y, shade(stone, rnd.uniform(0.85, 1.12)))
    for _ in range(9):
        x = rnd.randint(2, 13); y = rnd.randint(2, 13)
        for dx in range(-1, 2):
            for dy in range(-1, 2):
                if abs(dx) + abs(dy) < 2:
                    px(img, x + dx, y + dy, shade(c, rnd.uniform(1.0, 1.55)))
    return img

def tex_metal_block(c):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            f = 1.0
            if x % 8 == 0 or y % 8 == 0: f *= 1.18
            if x % 8 == 7 or y % 8 == 7: f *= 0.82
            px(img, x, y, shade(c, f))
    for x in range(16):
        px(img, x, 0, shade(c, 1.35)); px(img, x, 15, shade(c, 0.6))
    for y in range(16):
        px(img, 0, y, shade(c, 1.3)); px(img, 15, y, shade(c, 0.6))
    return img

MACHINE_TINT = {
    "foundry": (196, 96, 48), "grinder": (150, 158, 170), "assembler": (96, 150, 196),
    "tempering": (208, 128, 48), "salvage": (128, 116, 96), "rune": (140, 96, 200),
    "alloy": (196, 156, 64), "processor": (96, 176, 132), "dummy": (168, 140, 100),
}

def tex_machine(kind):
    tint = MACHINE_TINT.get(kind, (150, 150, 150))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    steel = (126, 132, 140)
    for y in range(16):
        for x in range(16):
            f = 1.0
            if x in (0, 15) or y in (0, 15): f = 1.25
            elif x in (1, 14) or y in (1, 14): f = 0.72
            px(img, x, y, shade(steel, f))
    # corner rivets
    for x, y in [(2,2),(13,2),(2,13),(13,13)]:
        px(img, x, y, shade(steel, 1.6))
    # tinted window / vent
    for y in range(5, 11):
        for x in range(4, 12):
            f = 1.0 + (0.25 if (x + y) % 3 == 0 else 0.0)
            px(img, x, y, shade(tint, f))
    for x in range(4, 12):
        px(img, x, 5, shade(tint, 1.45))
        px(img, x, 10, shade(tint, 0.65))
    # machine-specific emblem
    if kind == "foundry":
        for x in range(6, 10): px(img, x, 7, (255, 190, 90))
    elif kind == "grinder":
        for x in range(5, 11): px(img, x, 8, (230, 230, 235))
    elif kind == "assembler":
        px(img, 7, 6, (240, 250, 255)); px(img, 8, 9, (240, 250, 255))
        for x in range(5, 11): px(img, x, 7, (120, 200, 255))
    elif kind == "tempering":
        for y in range(6, 10): px(img, 7, y, (255, 220, 120)); px(img, 8, y, (255, 160, 60))
    elif kind == "rune":
        px(img, 6, 7, (220, 180, 255)); px(img, 9, 7, (220, 180, 255))
        px(img, 7, 8, (255, 255, 255)); px(img, 8, 8, (255, 255, 255))
    elif kind == "alloy":
        for y in range(6, 10): px(img, 6, y, (255, 220, 120))
        for y in range(6, 10): px(img, 9, y, (200, 200, 210))
    elif kind == "processor":
        for x in range(5, 11): px(img, x, 7, (140, 240, 170))
        px(img, 8, 8, (240, 255, 240))
    elif kind == "dummy":
        for x in range(5, 11): px(img, x, 6, (200, 170, 120))
        for y in range(6, 11): px(img, 7, y, (200, 170, 120)); px(img, 8, y, (170, 140, 96))
    return img

def save(img, path):
    img.save(path)

# ---------- generate ------------------------------------------------------
generated = []

# materials
for mat in ["copper", "bronze", "steel", "tin"]:
    save(tex_ingot(METAL[mat]), f"{ROOT}/textures/item/{mat}_ingot.png"); generated.append(f"{mat}_ingot")
    save(tex_nugget(METAL[mat]), f"{ROOT}/textures/item/{mat}_nugget.png"); generated.append(f"{mat}_nugget")
save(tex_dust(METAL["copper"]), f"{ROOT}/textures/item/raw_copper.png"); generated.append("raw_copper")
save(tex_dust(METAL["tin"]), f"{ROOT}/textures/item/raw_tin.png"); generated.append("raw_tin")
save(tex_shard(OTHER["flint"]), f"{ROOT}/textures/item/flint_shard.png"); generated.append("flint_shard")
save(tex_dust(OTHER["coke"]), f"{ROOT}/textures/item/coke.png"); generated.append("coke")
save(tex_dust(OTHER["slag"]), f"{ROOT}/textures/item/slag.png"); generated.append("slag")
save(tex_dust((140,140,148)), f"{ROOT}/textures/item/steel_blend.png"); generated.append("steel_blend")
save(tex_dust((200,150,90)), f"{ROOT}/textures/item/bronze_blend.png"); generated.append("bronze_blend")
save(tex_core((53, 214, 164)), f"{ROOT}/textures/item/vault_core.png"); generated.append("vault_core")

# weapon parts
parts = {"weapon_head": (168, 172, 180), "weapon_shaft": (150, 106, 62),
         "weapon_grip": (104, 76, 48), "weapon_binding": (188, 152, 96),
         "weapon_weight": (110, 114, 120), "weapon_attachment": (150, 130, 190)}
for p, c in parts.items():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    if p == "weapon_head":
        for i in range(9):
            px(img, 4 + i, 11 - i, shade(c, 1.25)); px(img, 5 + i, 11 - i, shade(c, 0.85))
        for x in range(4, 10): px(img, x, 12, shade(c, 0.7))
    elif p == "weapon_shaft":
        for i in range(12):
            px(img, 2 + i, 13 - i, shade(c, 1.1)); px(img, 3 + i, 13 - i, shade(c, 0.8))
    elif p == "weapon_grip":
        for y in range(4, 13):
            for x in range(6, 10):
                px(img, x, y, shade(c, 1.15 if (y % 2 == 0) else 0.85))
    elif p == "weapon_binding":
        for y in range(3, 13):
            for x in range(6, 10):
                px(img, x, y, shade(c, 1.0 + ((y % 3) * 0.15)))
    elif p == "weapon_weight":
        for y in range(6, 11):
            for x in range(5, 11):
                px(img, x, y, shade(c, 1.2 - abs(x - 8) * 0.06))
    else:
        for y in range(4, 12):
            for x in range(6, 10):
                px(img, x, y, shade(c, 0.9 + ((x + y) % 3) * 0.12))
    save(img, f"{ROOT}/textures/item/{p}.png"); generated.append(p)

# weapons
mats = ["wood", "flint", "stone", "copper", "bronze", "iron", "gold", "steel", "diamond", "netherite"]
fams = list(FAMILY_SHAPE.keys())
for mat in mats:
    for fam in fams:
        name = f"{mat}_{fam}"
        save(tex_weapon(mat, fam), f"{ROOT}/textures/item/{name}.png"); generated.append(name)

# utility items
save(tex_core((120, 200, 240)), f"{ROOT}/textures/item/codex.png"); generated.append("codex")
rig = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for i in range(8):
    px(rig, 3 + i, 12 - i, shade((150, 152, 158), 1.1))
    px(rig, 4 + i, 12 - i, shade((110, 112, 118), 0.9))
for dx, dy in [(2,10),(5,7),(8,4)]:
    for ox in range(-1, 2):
        px(rig, dx + ox, dy, shade((70, 200, 220), 1.2))
save(rig, f"{ROOT}/textures/item/traverse_rig.png"); generated.append("traverse_rig")
egg = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
for y in range(4, 13):
    for x in range(4, 12):
        if math.hypot(x - 7.5, y - 8.5) < 4.2:
            egg.putpixel((x, y), (140, 143, 150) if (x + y) % 4 else (53, 214, 164))
save(egg, f"{ROOT}/textures/item/vaultling_spawn_egg.png"); generated.append("vaultling_spawn_egg")

# blocks
save(tex_ore(METAL["copper"]), f"{ROOT}/textures/block/copper_ore.png")
save(tex_ore(METAL["tin"]), f"{ROOT}/textures/block/tin_ore.png")
save(tex_ore(METAL["copper"], deep=True), f"{ROOT}/textures/block/deepslate_copper_ore.png")
for mat in ["copper", "bronze", "steel", "tin"]:
    save(tex_metal_block(METAL[mat]), f"{ROOT}/textures/block/{mat}_block.png")
for kind in MACHINE_TINT:
    save(tex_machine(kind), f"{ROOT}/textures/block/{kind}.png")

# entity texture: Vaultling 64x64 with 4 quadrant colours so the model reads
ent = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
for y in range(64):
    for x in range(64):
        c = (140, 143, 150)
        if (x // 8 + y // 8) % 2 == 0:
            c = shade(c, 0.88)
        ent.putpixel((x, y), (c[0], c[1], c[2], 255))
for i in range(0, 64, 4):
    for w in range(2):
        ent.putpixel((i + w, 20), (53, 214, 164, 255))
        ent.putpixel((i + w, 21), (53, 214, 164, 255))
ent.save(f"{ROOT}/textures/entity/vaultling.png")
ent.save(f"{ROOT}/textures/gui/vaultling.png")
base_gui = Image.new("RGBA", (176, 190), (27, 39, 51, 255))
for y in range(3, 82):
    for x in range(3, 173):
        base_gui.putpixel((x, y), (35, 55, 74, 255))
base_gui.save(f"{ROOT}/textures/gui/vaultling.png")
machine_gui = Image.new("RGBA", (176, 166), (198, 198, 198, 255))
machine_gui.save(f"{ROOT}/textures/gui/machine_base.png")

# ---------- models --------------------------------------------------------
def item_model(name, texture=None, parent="item/generated"):
    tex = texture or name
    data = {"parent": parent, "textures": {"layer0": f"mex:item/{tex}"}}
    with open(f"{ROOT}/models/item/{name}.json", "w") as f:
        json.dump(data, f, indent=2)

for name in generated:
    if name in ("foundry","grinder","assembler","tempering","salvage","rune","alloy","processor","dummy"):
        continue
    item_model(name)

block_items = ["foundry","grinder","assembler","tempering","salvage","rune","alloy","processor","dummy",
               "copper_ore","tin_ore","deepslate_copper_ore","copper_block","bronze_block",
               "steel_block","tin_block"]
for name in block_items:
    with open(f"{ROOT}/models/item/{name}.json", "w") as f:
        json.dump({"parent": f"mex:block/{name}"}, f, indent=2)
    tex = f"mex:block/{name}"
    # machine blocks use a facing-aware blockstate
    if name in MACHINE_TINT:
        orientations = {}
        for facing, y in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]:
            orientations[facing] = {"model": f"mex:block/{name}", "y": y}
        with open(f"{ROOT}/blockstates/{name}.json", "w") as f:
            json.dump({"variants": {"facing=north": {"model": f"mex:block/{name}", "y": 0},
                                    "facing=east": {"model": f"mex:block/{name}", "y": 90},
                                    "facing=south": {"model": f"mex:block/{name}", "y": 180},
                                    "facing=west": {"model": f"mex:block/{name}", "y": 270}}}, f, indent=2)
    else:
        with open(f"{ROOT}/blockstates/{name}.json", "w") as f:
            json.dump({"variants": {"": {"model": f"mex:block/{name}"}}}, f, indent=2)
    with open(f"{ROOT}/models/block/{name}.json", "w") as f:
        json.dump({"parent": "block/cube_all", "textures": {"all": tex}}, f, indent=2)

print(f"generated {len(generated)} item textures, {len(block_items)} blocks")
