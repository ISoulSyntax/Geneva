import ast
import json
from pathlib import Path
import unittest
from tools.audit_chemistry import recipe_data, reachable

ROOT = Path(__file__).resolve().parents[2]
RESOURCES = ROOT / "src/main/resources"
DATA = RESOURCES / "data/cbc_gc"
ASSETS = RESOURCES / "assets/cbc_gc"
GENERATOR = ROOT / "tools/generate_foundation_resources.py"
CONSTANTS = {
    node.targets[0].id: ast.literal_eval(node.value)
    for node in ast.parse(GENERATOR.read_text(encoding="utf-8")).body
    if isinstance(node, ast.Assign) and isinstance(node.targets[0], ast.Name)
    and node.targets[0].id in ("MINERALS", "CROPS", "MATERIALS")
}


def load(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


class FoundationMaterialTests(unittest.TestCase):
    def test_all_twenty_production_recipes_use_create_without_optional_mods(self):
        recipes = list((DATA / "recipe/foundation").glob("*.json"))
        self.assertEqual(20, len(recipes))
        for path in recipes:
            data = load(path)
            self.assertTrue(data["type"].startswith("create:"), path.name)
            self.assertFalse(data.get("neoforge:conditions"), path.name)
            for namespace in ("tfmg:", "createbb:", "createdieselgenerators:"):
                self.assertNotIn(namespace, json.dumps(data))
            self.assertTrue(data["results"], path.name)

    def test_each_intermediate_has_a_producer_and_a_consumer(self):
        produced = set()
        consumed = set()
        for path in (DATA / "recipe/foundation").glob("*.json"):
            data = load(path)
            produced.update(value["id"].removeprefix("cbc_gc:") for value in data["results"])
            consumed.update(value["item"].removeprefix("cbc_gc:") for value in data["ingredients"] if "item" in value)
        natural = {"raw_" + name for name in CONSTANTS["MINERALS"]}
        natural.update(spec[2] for spec in CONSTANTS["CROPS"].values())
        final_products = {"laboratory_filter", "dressing_blank", "packaged_botanical_base"}
        materials = set(CONSTANTS["MATERIALS"])
        self.assertEqual(materials, natural | produced)
        self.assertEqual(materials - final_products, materials & consumed)

    def test_progression_is_reachable_without_optional_mods(self):
        recipes = [recipe_data(path, {}) for path in (DATA / "recipe/foundation").glob("*.json")]
        seeds = {"item:cbc_gc:raw_" + name for name in CONSTANTS["MINERALS"]}
        seeds.update("item:cbc_gc:" + spec[2] for spec in CONSTANTS["CROPS"].values())
        # Existing independently obtainable bases, verified by the preceding stage.
        seeds.update(("item:cbc_gc:cellulose", "item:cbc_gc:starch", "fluid:cbc_gc:distilled_water"))
        reached, _, _ = reachable(recipes, {"minecraft", "create", "cbc_gc"}, seeds, [])
        for material in CONSTANTS["MATERIALS"]:
            self.assertIn("item:cbc_gc:" + material, reached)

    def test_all_items_have_icons_models_localization_and_registration(self):
        source = (ROOT / "src/main/java/net/mcreator/cbcgc/init/CbcGcFoundationMaterials.java").read_text(encoding="utf-8")
        languages = [load(ASSETS / f"lang/{locale}.json") for locale in ("ru_ru", "en_us")]
        names = list(CONSTANTS["MATERIALS"]) + [name + "_seeds" for name in CONSTANTS["CROPS"]]
        for name in names:
            self.assertTrue((ASSETS / f"models/item/{name}.json").exists(), name)
            self.assertTrue((ASSETS / f"textures/item/{name}.png").read_bytes().startswith(b"\x89PNG"), name)
            for language in languages:
                self.assertTrue(language["item.cbc_gc." + name], name)
        for name in CONSTANTS["MATERIALS"]:
            self.assertIn('"' + name + '"', source)
        self.assertNotIn(".food(", source)
        self.assertNotIn("CbcGcTestTubeItem", source)
        self.assertNotIn("CbcGcSyringeItem", source)

    def test_all_minerals_have_two_variants_loot_mining_and_overworld_generation(self):
        mining = load(RESOURCES / "data/minecraft/tags/block/mineable/pickaxe.json")["values"]
        tier = load(RESOURCES / "data/minecraft/tags/block/needs_stone_tool.json")["values"]
        for mineral in CONSTANTS["MINERALS"]:
            for prefix in ("", "deepslate_"):
                name = prefix + mineral + "_ore"
                for values in (mining, tier):
                    self.assertIn("cbc_gc:" + name, values)
                loot = json.dumps(load(DATA / f"loot_table/blocks/{name}.json"))
                self.assertIn("cbc_gc:raw_" + mineral, loot)
                self.assertIn("minecraft:silk_touch", loot)
                self.assertIn("minecraft:fortune", loot)
                self.assertTrue((ASSETS / f"blockstates/{name}.json").exists())
            modifier = load(DATA / f"neoforge/biome_modifier/{mineral}_ore.json")
            self.assertEqual("#minecraft:is_overworld", modifier["biomes"])
            self.assertEqual("underground_ores", modifier["step"])

    def test_crops_have_eight_age_states_natural_sources_and_renewable_loot(self):
        for crop, spec in CONSTANTS["CROPS"].items():
            states = load(ASSETS / f"blockstates/{crop}.json")["variants"]
            self.assertEqual({"age=" + str(age) for age in range(8)}, set(states))
            for model in {value["model"] for value in states.values()}:
                path = ASSETS / ("models/" + model.split(":")[1] + ".json")
                self.assertEqual("minecraft:cutout", load(path)["render_type"])
            pools = load(DATA / f"loot_table/blocks/{crop}.json")["pools"]
            self.assertEqual("cbc_gc:" + crop + "_seeds", pools[0]["entries"][0]["name"])
            self.assertEqual("7", pools[1]["conditions"][0]["properties"]["age"])
            self.assertEqual("cbc_gc:" + spec[2], pools[2]["entries"][0]["name"])
            self.assertEqual(spec[3], load(DATA / f"neoforge/biome_modifier/wild_{crop}.json")["biomes"])
            patch = load(DATA / f"worldgen/configured_feature/wild_{crop}.json")
            self.assertIn("minecraft:would_survive", json.dumps(patch))
            self.assertIn("minecraft:matching_blocks", json.dumps(patch))

    def test_mold_is_reusable_and_only_improves_existing_vessel_yield(self):
        recipe = load(DATA / "recipe/foundation/molded_lab_vessel.json")
        self.assertEqual("create:deploying", recipe["type"])
        self.assertTrue(recipe["keep_held_item"])
        self.assertEqual("cbc_gc:gypsum_mold", recipe["ingredients"][1]["item"])
        self.assertEqual([{"id": "cbc_gc:unfired_lab_vessel", "count": 2}], recipe["results"])

    def test_mineral_pixels_preserve_vanilla_background_and_same_overlay(self):
        try:
            from PIL import Image
        except ImportError:
            self.skipTest("Pillow required only for texture comparison")
        import importlib.util
        spec = importlib.util.spec_from_file_location("base_assets", ROOT / "tools/generate_base_material_assets.py")
        generator = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(generator)
        for mineral in CONSTANTS["MINERALS"]:
            overlays = []
            for prefix, stone in (("", "stone"), ("deepslate_", "deepslate")):
                source = generator.reference("minecraft", "block/" + stone)
                image = Image.open(ASSETS / f"textures/block/{prefix}{mineral}_ore.png").convert("RGBA")
                self.assertEqual((16,16), image.size)
                overlay = {(x,y): image.getpixel((x,y)) for y in range(16) for x in range(16)
                           if image.getpixel((x,y)) != source.getpixel((x,y))}
                self.assertEqual(24, len(overlay))
                overlays.append(overlay)
            self.assertEqual(overlays[0], overlays[1])


if __name__ == "__main__":
    unittest.main()
