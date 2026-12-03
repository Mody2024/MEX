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

# --- Sounds ----------------------------------------------------------------
# Every event in sounds.json must resolve to a real .ogg/.wav file and a subtitle key, and
# every sound file must belong to an event: silent registrations and orphan files are both
# asset bugs that only show up at runtime.
sounds_json = f"{ROOT}/sounds.json"
if os.path.exists(sounds_json):
    events = json.load(open(sounds_json))
    for event, definition in events.items():
        subtitle = definition.get("subtitle")
        if not subtitle:
            errors.append(f"sound event {event} has no subtitle")
        elif subtitle not in lang:
            errors.append(f"sound event {event} subtitle {subtitle} has no lang key")
        entries = definition.get("sounds", [])
        if not entries:
            errors.append(f"sound event {event} lists no files")
        for entry in entries:
            name = entry if isinstance(entry, str) else entry.get("name", "")
            if not name:
                errors.append(f"sound event {event} has an entry with no name")
                continue
            resource = name.split(":")[-1]
            candidates = [f"{ROOT}/sounds/{resource}{ext}" for ext in (".ogg", ".wav")]
            if not any(os.path.exists(c) for c in candidates):
                errors.append(f"sound event {event} -> missing file {candidates[0]}")
    referenced = set()
    for definition in events.values():
        for entry in definition.get("sounds", []):
            name = entry if isinstance(entry, str) else entry.get("name", "")
            referenced.add(os.path.basename(name.split(":")[-1]))
    for path in glob.glob(f"{ROOT}/sounds/*"):
        stem = os.path.splitext(os.path.basename(path))[0]
        if stem not in referenced:
            errors.append(f"sound file {path} is not referenced by any sound event")

# --- Dungeon loot ----------------------------------------------------------
# DungeonTheme names its chest table in source; both the base and _elite variants must exist
# or the chest is placed empty at runtime.
with open("src/main/java/dev/almuddaththir/mex/world/structure/DungeonTheme.java",
          encoding="utf-8") as handle:
    theme_source = handle.read()
for loot_path in set(re.findall(r'"(chests/mex_[a-z_]+)"', theme_source)):
    for variant in (loot_path, loot_path + "_elite"):
        path = f"src/main/resources/data/mex/loot_tables/{variant}.json"
        if not os.path.exists(path):
            errors.append(f"dungeon chest table missing: {path}")

if errors:
    print(f"ASSET CHECK FAILED ({len(errors)} problems)")
    for e in errors[:40]:
        print("  " + e)
    sys.exit(1)

print(f"asset check passed: {len(glob.glob(f'{ROOT}/models/item/*.json'))} item models, "
      f"{len(glob.glob(f'{ROOT}/blockstates/*.json'))} blockstates, {len(lang)} lang keys, "
      f"{len(glob.glob(f'{ENTITY_DIR}/*.png'))} entity skins, "
      f"{len(json.load(open(sounds_json))) if os.path.exists(sounds_json) else 0} sound events")
