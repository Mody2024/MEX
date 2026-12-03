#!/usr/bin/env python3
"""Generate MEX recipes, tags and loot tables."""
import json, os

D = "src/main/resources/data/mex/recipes"
T = "src/main/resources/data/mex/tags"
L = "src/main/resources/data/mex/loot_tables/blocks"
FT = "src/main/resources/data/forge/tags"
for d in (D, T, L, FT + "/items/ingots", FT + "/items/nuggets", FT + "/items/ores",
          FT + "/items/storage_blocks", FT + "/items/raw_materials", T + "/items", T + "/blocks"):
    os.makedirs(d, exist_ok=True)

def w(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2, sort_keys=False)

def shapeless(rid, ingredients, result, count=1):
    w(f"{D}/{rid}.json", {
        "type": "minecraft:crafting_shapeless",
        "ingredients": [{"item": i} if isinstance(i, str) else i for i in ingredients],
        "result": {"item": result, "count": count}
    })

def shaped(rid, pattern, keys, result, count=1):
    w(f"{D}/{rid}.json", {
        "type": "minecraft:crafting_shaped",
        "pattern": pattern,
        "key": {k: ({"item": v} if isinstance(v, str) else v) for k, v in keys.items()},
        "result": {"item": result, "count": count}
    })

def smelting(rid, ingredient, result, xp=0.4, time=200):
    w(f"{D}/{rid}.json", {
        "type": "minecraft:smelting",
        "ingredient": {"item": ingredient} if isinstance(ingredient, str) else ingredient,
        "result": result, "experience": xp, "cookingtime": time
    })

# ---- ore processing -------------------------------------------------------
smelting("copper_ingot_from_raw", "mex:raw_copper", "mex:copper_ingot", 0.7, 200)
smelting("copper_ingot_from_ore", "mex:copper_ore", "mex:copper_ingot", 0.7, 200)
smelting("tin_ingot_from_raw", "mex:raw_tin", "mex:tin_ingot", 0.7, 200)
smelting("tin_ingot_from_ore", "mex:tin_ore", "mex:tin_ingot", 0.7, 200)
smelting("steel_ingot_from_blasting", "mex:steel_blend", "mex:steel_ingot", 1.0, 400)
w(f"{D}/steel_ingot_blasting.json", {
    "type": "minecraft:blasting",
    "ingredient": {"item": "minecraft:iron_ingot"},
    "result": "mex:steel_ingot", "experience": 1.0, "cookingtime": 400
})

# ---- alloy blends ---------------------------------------------------------
shapeless("bronze_blend", ["mex:copper_ingot", "mex:copper_ingot", "mex:copper_ingot", "mex:tin_ingot"],
          "mex:bronze_ingot", 4)
shapeless("steel_blend", ["minecraft:iron_ingot", "minecraft:coal", "minecraft:coal"],
          "mex:steel_blend", 1)

# ---- nuggets --------------------------------------------------------------
for m in ("copper", "bronze", "steel", "tin"):
    shapeless(f"{m}_nugget_from_ingot", [f"mex:{m}_ingot"], f"mex:{m}_nugget", 9)
    shaped(f"{m}_ingot_from_nuggets", ["NNN", "NNN", "NNN"], {"N": f"mex:{m}_nugget"},
           f"mex:{m}_ingot", 1)

# ---- storage blocks -------------------------------------------------------
for m in ("copper", "bronze", "steel", "tin"):
    shaped(f"{m}_block", ["III", "III", "III"], {"I": f"mex:{m}_ingot"}, f"mex:{m}_block", 1)
    shapeless(f"{m}_ingot_from_block", [f"mex:{m}_block"], f"mex:{m}_ingot", 9)

# ---- machines -------------------------------------------------------------
shaped("foundry", ["III", "IFI", "SSS"],
       {"I": "minecraft:iron_ingot", "F": "minecraft:furnace", "S": "minecraft:stone_bricks"},
       "mex:foundry")
shaped("grinder", ["ISI", "STS", "SSS"],
       {"I": "minecraft:iron_ingot", "S": "minecraft:stone", "T": "minecraft:stick"},
       "mex:grinder")
shaped("assembler", ["III", "SCS", "SSS"],
       {"I": "minecraft:iron_ingot", "S": "mex:weapon_shaft", "C": "minecraft:crafting_table"},
       "mex:assembler")
shaped("tempering", ["IBI", "BFB", "IBI"],
       {"I": "minecraft:iron_ingot", "B": "minecraft:bricks", "F": "minecraft:blast_furnace"},
       "mex:tempering")
shaped("salvage", ["III", "I I", "SSS"],
       {"I": "minecraft:iron_ingot", "S": "minecraft:stone_bricks"}, "mex:salvage")
shaped("rune", ["OOO", "OEO", "SSS"],
       {"O": "minecraft:obsidian", "E": "minecraft:ender_pearl", "S": "minecraft:stone_bricks"},
       "mex:rune")
shaped("alloy", ["IBI", "BFB", "IBI"],
       {"I": "minecraft:iron_block", "B": "minecraft:bricks", "F": "minecraft:blast_furnace"},
       "mex:alloy")
shaped("processor", ["ICI", "CSC", "ICI"],
       {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "S": "minecraft:hopper"},
       "mex:processor")
shaped("dummy", ["PWP", "PSP", "SSS"],
       {"P": "minecraft:oak_planks", "W": "minecraft:white_wool", "S": "minecraft:stick"},
       "mex:dummy")

# ---- parts ----------------------------------------------------------------
shaped("weapon_shaft", ["P", "P", "P"], {"P": "minecraft:oak_planks"}, "mex:weapon_shaft", 1)
shaped("weapon_grip", ["LL", "LL"], {"L": "minecraft:leather"}, "mex:weapon_grip", 1)
shaped("weapon_binding", ["SS", "SS"], {"S": "minecraft:string"}, "mex:weapon_binding", 1)
shaped("weapon_weight", [" I ", "III", " I "], {"I": "minecraft:iron_nugget"}, "mex:weapon_weight", 1)
shaped("weapon_attachment", [" G ", "GEG", " G "],
       {"G": "minecraft:gold_ingot", "E": "minecraft:ender_pearl"}, "mex:weapon_attachment", 1)
shaped("weapon_head", [" I ", "IFI", " I "],
       {"I": "minecraft:iron_ingot", "F": "minecraft:flint"}, "mex:weapon_head", 1)

# ---- utility --------------------------------------------------------------
shaped("codex", ["LBL", "BPB", "LBL"],
       {"L": "minecraft:leather", "B": "minecraft:book", "P": "minecraft:paper"}, "mex:codex")
shaped("traverse_rig", ["C C", "CHC", "SRS"],
       {"C": "minecraft:string", "H": "minecraft:hopper", "S": "minecraft:stick",
        "R": "minecraft:redstone_block"}, "mex:traverse_rig")
shaped("vault_core", ["IGI", "GEG", "IGI"],
       {"I": "minecraft:iron_ingot", "G": "minecraft:gold_ingot", "E": "minecraft:ender_chest"},
       "mex:vault_core")

# ---- basic starter weapons (material matrix produced by the Assembly Station) ----
WOOD = {"item": "minecraft:oak_planks"}
def starter(name, mat_a, mat_b, head="mex:weapon_head", shaft="mex:weapon_shaft"):
    w(f"{D}/{name}.json", {
        "type": "minecraft:crafting_shaped",
        "pattern": ["H", "S", "G"],
        "key": {"H": {"item": head} if isinstance(head, str) else head,
                "S": {"item": shaft},
                "G": {"item": mat_a} if isinstance(mat_a, str) else mat_a},
        "result": {"item": name if ":" in name else "mex:" + name}
    })
for fam in ["spear", "dagger", "rapier", "glaive", "halberd", "war_pick", "battleaxe",
            "greatsword", "flail", "mace", "boomerang", "javelin", "throwing_knife"]:
    starter(f"wood_{fam}", "minecraft:stick", None)

# ---- loot tables ----------------------------------------------------------
def loot(block, drops):
    entries = []
    for item in drops:
        entries.append({"type": "minecraft:item", "name": item})
    w(f"{L}/{block}.json", {
        "type": "minecraft:block",
        "pools": [{
            "rolls": 1,
            "entries": [{"type": "minecraft:alternatives", "children": [
                {"type": "minecraft:item", "name": f"mex:{block}",
                 "conditions": [{"condition": "minecraft:match_tool",
                                 "predicate": {"enchantments": [{"enchantment": "minecraft:silk_touch",
                                                                 "levels": {"min": 1}}]}}]},
                {"type": "minecraft:item", "name": drops[0]}
            ]}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]
        }]
    })

for b in ["foundry","grinder","assembler","tempering","salvage","rune","alloy","processor","dummy",
          "copper_block","bronze_block","steel_block","tin_block"]:
    loot(b, [f"mex:{b}"])
loot("copper_ore", ["mex:raw_copper"])
loot("tin_ore", ["mex:raw_tin"])
loot("deepslate_copper_ore", ["mex:raw_copper"])

# ---- tags -----------------------------------------------------------------
def tag(path, values):
    w(path, {"replace": False, "values": values})

tag(f"{FT}/items/ingots/copper.json", ["mex:copper_ingot"])
tag(f"{FT}/items/ingots/bronze.json", ["mex:bronze_ingot"])
tag(f"{FT}/items/ingots/steel.json", ["mex:steel_ingot"])
tag(f"{FT}/items/ingots/tin.json", ["mex:tin_ingot"])
tag(f"{FT}/items/nuggets/copper.json", ["mex:copper_nugget"])
tag(f"{FT}/items/nuggets/tin.json", ["mex:tin_nugget"])
tag(f"{FT}/items/ores/copper.json", ["mex:copper_ore", "mex:deepslate_copper_ore"])
tag(f"{FT}/items/ores/tin.json", ["mex:tin_ore"])
tag(f"{FT}/items/storage_blocks/copper.json", ["mex:copper_block"])
tag(f"{FT}/items/storage_blocks/bronze.json", ["mex:bronze_block"])
tag(f"{FT}/items/storage_blocks/steel.json", ["mex:steel_block"])
tag(f"{FT}/items/raw_materials/copper.json", ["mex:raw_copper"])
tag(f"{FT}/items/raw_materials/tin.json", ["mex:raw_tin"])
tag(f"{T}/blocks/machines.json", ["mex:foundry","mex:grinder","mex:assembler","mex:tempering",
    "mex:salvage","mex:rune","mex:alloy","mex:processor","mex:dummy"])
tag(f"{T}/items/mex_weapons.json", [f"mex:{m}_{f}" for m in
    ["wood","flint","stone","copper","bronze","iron","gold","steel","diamond","netherite"]
    for f in ["spear","dagger","rapier","glaive","halberd","war_pick","battleaxe","greatsword",
              "flail","mace","boomerang","javelin","throwing_knife"]])
print("recipes, loot tables and tags generated")
