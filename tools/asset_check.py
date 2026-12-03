#!/usr/bin/env python3
"""Verifies every MEX item/block model resolves to a real texture, every blockstate
resolves to a real model, and every item with a lang key has a model.

Run in CI so missing assets fail the build instead of showing as purple cubes in game.
"""
import sys, json, glob, os

ROOT = "src/main/resources/assets/mex"
errors = []

lang_path = f"{ROOT}/lang/en_us.json"
lang = json.load(open(lang_path)) if os.path.exists(lang_path) else {}

for f in glob.glob(f"{ROOT}/models/item/*.json"):
    d = json.load(open(f))
    for _, ref in d.get("textures", {}).items():
        if isinstance(ref, str) and ref.startswith("mex:"):
            path = f"{ROOT}/textures/{ref.split(':')[1]}.png"
            if not os.path.exists(path):
                errors.append(f"item model {f} -> missing texture {path}")

for f in glob.glob(f"{ROOT}/models/block/*.json"):
    d = json.load(open(f))
    for _, ref in d.get("textures", {}).items():
        if isinstance(ref, str) and ref.startswith("mex:"):
            path = f"{ROOT}/textures/{ref.split(':')[1]}.png"
            if not os.path.exists(path):
                errors.append(f"block model {f} -> missing texture {path}")

for f in glob.glob(f"{ROOT}/blockstates/*.json"):
    data = json.load(open(f))
    for variant in data.get("variants", {}).values():
        models = variant if isinstance(variant, list) else [variant]
        for entry in models:
            ref = entry.get("model", "")
            if ref.startswith("mex:"):
                path = f"{ROOT}/models/{ref.split(':')[1]}.json"
                if not os.path.exists(path):
                    errors.append(f"blockstate {f} -> missing model {path}")

for key in lang:
    if key.startswith("item.mex."):
        # Skip sub-keys such as item.mex.<name>.desc (tooltips), which have no model.
        name = key[len("item.mex."):]
        if "." in name:
            continue
        if not os.path.exists(f"{ROOT}/models/item/{name}.json"):
            errors.append(f"lang key {key} has no item model")

# --- Entity skins -----------------------------------------------------------
# Every archetype renders via CreatureRenderer, which resolves
# textures/entity/<archetype id>.png. A missing file is a magenta checkerboard in game,
# so fail here instead. Both the creature and boss rosters are parsed from source.
import re
ENTITY_DIR = f"{ROOT}/textures/entity"
archetype_ids = []
for source in ("src/main/java/dev/almuddaththir/mex/entity/MobArchetypes.java",):
    with open(source, encoding="utf-8") as handle:
        archetype_ids += re.findall(r'new MobArchetype\("([a-z_]+)"', handle.read())
with open("src/main/java/dev/almuddaththir/mex/entity/BossArchetypes.java", encoding="utf-8") as handle:
    boss_source = handle.read()
match = re.search(r"BOSS_IDS\s*=\s*Arrays\.asList\((.*?)\)", boss_source, re.DOTALL)
if match:
    archetype_ids += re.findall(r'"([a-z_]+)"', match.group(1))
for archetype_id in sorted(set(archetype_ids)):
    path = f"{ENTITY_DIR}/{archetype_id}.png"
    if not os.path.exists(path):
        errors.append(f"archetype {archetype_id} has no entity skin {path}")
for required in ("creature_base.png", "vaultling.png"):
    if not os.path.exists(f"{ENTITY_DIR}/{required}"):
        errors.append(f"missing renderer fallback skin {ENTITY_DIR}/{required}")

if errors:
    print(f"ASSET CHECK FAILED ({len(errors)} problems)")
    for e in errors[:40]:
        print("  " + e)
    sys.exit(1)

print(f"asset check passed: {len(glob.glob(f'{ROOT}/models/item/*.json'))} item models, "
      f"{len(glob.glob(f'{ROOT}/blockstates/*.json'))} blockstates, {len(lang)} lang keys, "
      f"{len(glob.glob(f'{ENTITY_DIR}/*.png'))} entity skins")
