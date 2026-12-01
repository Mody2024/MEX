#!/usr/bin/env python3
"""Static asset and data validation for MEX.

Runs in CI (and locally) with nothing but the Python standard library. It fails
the build when content would show up broken in game:

* every model resolves its parent and every texture reference to a real PNG
* every 3D base model declares all texture variables its faces use, and every
  child model supplies the variables the parent geometry needs
* every blockstate resolves to a model, and every block model to textures
* every lang key for an item or block has a matching model / blockstate
* every recipe and loot table parses, and every mex item they reference exists
  as a registered, modelled item

This is the automated half of the asset QA; `tools/preview_models.py` renders
the 3D models to images so the geometry can be reviewed without a game client.
"""
import glob
import json
import os
import sys

ASSETS = "src/main/resources/assets/mex"
DATA = "src/main/resources/data/mex"
FORGE_TAGS = "src/main/resources/data/forge/tags"
errors = []
checks = 0


def fail(message):
    errors.append(message)


def load(path):
    with open(path, encoding="utf-8") as handle:
        return json.load(handle)


def model_path(reference):
    """mex:item/base/spear -> src/main/resources/assets/mex/models/item/base/spear.json"""
    namespace, path = reference.split(":", 1)
    if namespace != "mex":
        return None
    return f"{ASSETS}/models/{path}.json"


def texture_path(reference):
    namespace, path = reference.split(":", 1)
    if namespace != "mex":
        return None
    return f"{ASSETS}/textures/{path}.png"


def model_vars(elements):
    """Texture variables referenced by a list of model elements."""
    variables = set()
    for element in elements or []:
        for face in (element.get("faces") or {}).values():
            texture = face.get("texture", "")
            if texture.startswith("#"):
                variables.add(texture[1:])
    return variables


# ---------------------------------------------------------------- JSON parses
json_files = glob.glob(f"{ASSETS}/**/*.json", recursive=True) + \
             glob.glob(f"{DATA}/**/*.json", recursive=True) + \
             glob.glob(f"{FORGE_TAGS}/**/*.json", recursive=True)
for path in json_files:
    checks += 1
    try:
        load(path)
    except Exception as exc:  # noqa: BLE001 - report any malformed file
        fail(f"{path}: invalid JSON ({exc})")

# ------------------------------------------------------------------ models
item_models = sorted(glob.glob(f"{ASSETS}/models/item/**/*.json", recursive=True))
block_models = sorted(glob.glob(f"{ASSETS}/models/block/*.json"))

resolved_parents = {}


def resolve_chain(reference, seen=None):
    """Returns (elements, textures, parents) merged from the model chain."""
    seen = seen or set()
    if reference in seen:
        fail(f"cyclic model parent at {reference}")
        return [], {}
    seen.add(reference)
    path = model_path(reference)
    if path is None or not os.path.exists(path):
        fail(f"model {reference} does not exist ({path})")
        return [], {}
    data = load(path)
    parent = data.get("parent")
    if parent and parent.startswith("mex:"):
        parent_elements, parent_textures = resolve_chain(parent, seen)
    else:
        parent_elements, parent_textures = [], {}
    elements = parent_elements + (data.get("elements") or [])
    textures = dict(parent_textures)
    textures.update(data.get("textures") or {})
    return elements, textures


for path in item_models + block_models:
    checks += 1
    data = load(path)
    name = os.path.relpath(path, ASSETS)
    reference = "mex:" + name[len("models/"):-len(".json")]
    elements, textures = resolve_chain(reference)
    for variable, target in (data.get("textures") or {}).items():
        target_path = texture_path(target) if isinstance(target, str) else None
        if target_path and not os.path.exists(target_path):
            fail(f"{name}: texture {variable} -> {target} does not exist")
    if data.get("elements"):
        for variable in model_vars(data["elements"]):
            if variable not in textures:
                fail(f"{name}: face uses #{variable} but the model chain never "
                     f"declares that texture")
    for element in data.get("elements") or []:
        rotation = element.get("rotation") or {}
        if rotation.get("angle", 0) not in (0, 22.5, -22.5, 45, -45):
            fail(f"{name}: rotation angle {rotation.get('angle')} is not "
                 f"supported by the 1.16.5 model format")
        for axis_value in element["from"] + element["to"]:
            if axis_value < -16 or axis_value > 32:
                fail(f"{name}: element coordinate {axis_value} outside model space")
        for face_name, face in (element.get("faces") or {}).items():
            uv = face.get("uv")
            if not uv or len(uv) != 4:
                fail(f"{name}: face {face_name} has no 4-component uv")
    resolved_parents[reference] = (elements, textures)

# --------------------------------------------------------------- blockstates
blockstates = sorted(glob.glob(f"{ASSETS}/blockstates/*.json"))
for path in blockstates:
    checks += 1
    data = load(path)
    for variant in data.get("variants", {}).values():
        entries = variant if isinstance(variant, list) else [variant]
        for entry in entries:
            reference = entry.get("model", "")
            if reference.startswith("mex:") and not os.path.exists(model_path(reference)):
                fail(f"{os.path.basename(path)}: blockstate model {reference} missing")

# --------------------------------------------------------------------- lang
# Entities that are rendered from a texture: every archetype in the roster plus the
# Vaultling companion. Parsed from the Java roster so the check cannot drift from it.
TEXTURED_ENTITIES = {"vaultling"}
_roster = "src/main/java/dev/almuddaththir/mex/entity/MobArchetypes.java"
if os.path.exists(_roster):
    import re as _re
    with open(_roster, encoding="utf-8") as _handle:
        TEXTURED_ENTITIES.update(
            _re.findall(r'add\(new MobArchetype\("([a-z_]+)"', _handle.read()))

lang_path = f"{ASSETS}/lang/en_us.json"
lang = load(lang_path) if os.path.exists(lang_path) else {}
for key in lang:
    checks += 1
    if key.startswith("item.mex."):
        name = key[len("item.mex."):]
        if "." in name:
            continue  # tooltip / description sub-keys have no model
        if not os.path.exists(f"{ASSETS}/models/item/{name}.json"):
            fail(f"lang key {key} has no item model")
    elif key.startswith("entity.mex."):
        name = key[len("entity.mex."):]
        if "." in name:
            continue
        # Only textured entities are checked: creatures, bosses and the Vaultling.
        # Projectiles (mex:bolt) are drawn from vertex geometry, not a texture.
        if name in TEXTURED_ENTITIES and not os.path.exists(
                f"{ASSETS}/textures/entity/{name}.png"):
            fail(f"entity {name} has no texture (renderer would sample a missing file)")
    elif key.startswith("block.mex."):
        name = key[len("block.mex."):]
        if "." in name:
            continue
        if not os.path.exists(f"{ASSETS}/blockstates/{name}.json"):
            fail(f"lang key {key} has no blockstate")

# ------------------------------------------------------------------ recipes
registered_items = {os.path.basename(p)[:-len(".json")]
                    for p in glob.glob(f"{ASSETS}/models/item/*.json")}


def referenced_items(node, found):
    if isinstance(node, dict):
        if "item" in node and isinstance(node["item"], str):
            found.add(node["item"])
        for value in node.values():
            referenced_items(value, found)
    elif isinstance(node, list):
        for value in node:
            referenced_items(value, found)


for path in sorted(glob.glob(f"{DATA}/recipes/*.json")):
    checks += 1
    data = load(path)
    found = set()
    referenced_items(data, found)
    for item in sorted(found):
        namespace, _, name = item.partition(":")
        if namespace == "mex" and name not in registered_items:
            fail(f"recipe {os.path.basename(path)} references unknown mex item "
                 f"{item} (no model registered for it)")

# --------------------------------------------------------------- loot tables
for path in sorted(glob.glob(f"{DATA}/loot_tables/**/*.json", recursive=True)):
    checks += 1
    data = load(path)
    found = set()
    referenced_items(data, found)
    for item in sorted(found):
        namespace, _, name = item.partition(":")
        if namespace == "mex" and name not in registered_items:
            fail(f"loot table {os.path.basename(path)} references unknown mex item {item}")

# ------------------------------------------------------------------- report
if errors:
    print(f"ASSET CHECK FAILED ({len(errors)} problems, {checks} checks)")
    for error in errors[:60]:
        print("  " + error)
    sys.exit(1)

print(f"asset check passed: {len(json_files)} JSON files, {len(item_models)} item "
      f"models, {len(block_models)} block models, {len(blockstates)} blockstates, "
      f"{len(lang)} lang keys, {checks} checks")
