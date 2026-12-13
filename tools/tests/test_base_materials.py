import json
import unittest
from tools.audit_chemistry import ROOT, recipe_data, reachable


RECIPES = ROOT / "src/main/resources/data/cbc_gc/recipe"
ASSETS = ROOT / "src/main/resources/assets/cbc_gc"
MATERIALS = ("washed_bauxite", "alumina", "aluminum_plate", "rock_salt",
             "purified_salt", "starch", "cellulose", "glucose")


class BaseMaterialTests(unittest.TestCase):
    def test_localizations_have_unique_matching_keys(self):
        def unique(pairs):
            self.assertEqual(len(pairs), len(dict(pairs)), "duplicate localization key")
            return dict(pairs)

        ru, en = [json.loads((ASSETS / f"lang/{locale}.json").read_text(encoding="utf-8-sig"),
                             object_pairs_hook=unique) for locale in ("ru_ru", "en_us")]
        self.assertEqual(ru.keys(), en.keys())

    def test_base_recipe_inputs_never_require_optional_mods(self):
        paths = list(RECIPES.glob("base_*.json")) + [RECIPES / "aluminum_casing.json"]
        self.assertGreaterEqual(len(paths), 14)
        for path in paths:
            data = json.loads(path.read_text(encoding="utf-8-sig"))
            self.assertFalse(data.get("neoforge:conditions"), path.name)
            for namespace in ("createdieselgenerators:", "tfmg:", "createbb:"):
                self.assertNotIn(namespace, json.dumps(data), path.name)

    def test_starter_chain_reaches_first_housing_without_our_processing_machine(self):
        rows = [recipe_data(path, {}) for path in RECIPES.glob("base_*.json")
                if json.loads(path.read_text(encoding="utf-8-sig"))["type"] != "cbc_gc:aluminum_mixing"]
        rows.append(recipe_data(RECIPES / "aluminum_casing.json",
                                {("item", "c:stripped_logs"): ["minecraft:stripped_oak_log"]}))
        reached, _, _ = reachable(rows, {"minecraft", "create", "cbc_gc"},
                                  {"item:cbc_gc:raw_bauxite"}, [])
        for material in ("bauxite_dust", "washed_bauxite", "alumina", "aluminum_ingot", "aluminum_plate", "aluminum_casing"):
            self.assertIn("item:cbc_gc:" + material, reached)
        self.assertNotIn("item:cbc_gc:aluminum_mixer", reached)

    def test_base_processing_uses_animated_create_recipe_types_not_manual_washing(self):
        self.assertFalse((RECIPES / "base_bauxite_washing_manual.json").exists())
        for path in RECIPES.glob("base_*.json"):
            data = json.loads(path.read_text(encoding="utf-8-sig"))
            self.assertTrue(data["type"].startswith("create:"), path.name)
        for name in ("base_alumina_calcining", "base_aluminum_smelting"):
            data = json.loads((RECIPES / (name + ".json")).read_text())
            self.assertEqual("create:mixing", data["type"])
            self.assertEqual("heated", data["heat_requirement"])

    def test_style_matches_vanilla_backgrounds_and_create_silhouettes(self):
        try:
            from PIL import Image
        except ImportError:
            self.skipTest("Pillow required only for asset pixel comparison")
        import importlib.util
        spec = importlib.util.spec_from_file_location("base_assets", ROOT / "tools/generate_base_material_assets.py")
        generator = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(generator)
        overlays = []
        for name, background in (("rock_salt_ore", "stone"), ("deepslate_rock_salt_ore", "deepslate")):
            image = Image.open(ASSETS / f"textures/block/{name}.png").convert("RGBA")
            source = generator.reference("minecraft", f"block/{background}")
            changed = {(x,y): image.getpixel((x,y)) for y in range(16) for x in range(16)
                       if image.getpixel((x,y)) != source.getpixel((x,y))}
            self.assertEqual(30, len(changed))
            overlays.append(changed)
        self.assertEqual(overlays[0], overlays[1])
        casing = Image.open(ASSETS / "textures/block/aluminum_casing.png").convert("RGBA")
        original = generator.reference("create", "block/andesite_casing")
        self.assertEqual(casing.crop((2,2,14,14)).tobytes(), original.crop((2,2,14,14)).tobytes())
        connected = Image.open(ASSETS / "textures/block/aluminum_casing_connected.png").convert("RGBA")
        original_ct = generator.reference("create", "block/andesite_casing_connected")
        self.assertEqual((128,128), connected.size)
        self.assertEqual(original_ct.getchannel("A").tobytes(), connected.getchannel("A").tobytes())
        changed_metal = 0
        for y in range(128):
            for x in range(128):
                r,g,b,a = original_ct.getpixel((x,y))
                if max(r,g,b)-min(r,g,b)>12:
                    self.assertEqual(original_ct.getpixel((x,y)), connected.getpixel((x,y)))
                elif a and original_ct.getpixel((x,y)) != connected.getpixel((x,y)):
                    changed_metal += 1
        self.assertGreater(changed_metal, 0)
        for name, source in (("aluminum_plate","iron_sheet"), ("alumina","wheat_flour"),
                             ("starch","wheat_flour"), ("cellulose","wheat_flour"),
                             ("purified_salt","wheat_flour"), ("glucose","wheat_flour")):
            image = Image.open(ASSETS / f"textures/item/{name}.png").convert("RGBA")
            original = generator.reference("create", f"item/{source}")
            self.assertEqual(original.size, image.size)
            self.assertEqual(original.getchannel("A").tobytes(), image.getchannel("A").tobytes())

    def test_previous_alternatives_still_exist(self):
        for name in ("vinegar_craft", "neutralize_vinegar", "aluminum_dust_craft", "smelt_aluminum_dust",
                     "alumisilicate_ingot_recipe", "distilled_water_craft"):
            self.assertTrue((RECIPES / f"{name}.json").is_file())
        self.assertIn("createdieselgenerators", (RECIPES / "vinegar_craft.json").read_text(encoding="utf-8-sig"))

    def test_new_materials_are_visible_and_localized(self):
        languages = [json.loads((ASSETS / f"lang/{name}.json").read_text(encoding="utf-8"))
                     for name in ("ru_ru", "en_us")]
        for material in MATERIALS:
            for language in languages:
                self.assertIn("item.cbc_gc." + material, language)
            self.assertTrue((ASSETS / f"models/item/{material}.json").is_file())
            self.assertTrue((ASSETS / f"textures/item/{material}.png").read_bytes().startswith(b"\x89PNG"))

    def test_aluminium_names_and_category_no_longer_say_zinc(self):
        for locale in ("ru_ru", "en_us"):
            data = json.loads((ASSETS / f"lang/{locale}.json").read_text(encoding="utf-8"))
            for key in ("block.cbc_gc.aluminum_basin", "block.cbc_gc.aluminum_mixer", "cbc_gc.recipe.aluminum_mixing"):
                self.assertNotIn("zinc", data[key].lower())
                self.assertNotIn("\u0446\u0438\u043d\u043a", data[key].lower())

    def test_new_materials_are_not_drugs_food_or_injectable_samples(self):
        source = (ROOT / "src/main/java/net/mcreator/cbcgc/init/CbcGcModItems.java").read_text(encoding="utf-8")
        for material in MATERIALS:
            line = next(line for line in source.splitlines() if f'REGISTRY.register("{material}"' in line)
            self.assertIn("new Item(new Item.Properties())", line)
            self.assertNotIn(".food(", line)

    def test_rock_salt_generation_is_overworld_only(self):
        path = ROOT / "src/main/resources/data/cbc_gc/neoforge/biome_modifier/rock_salt_ore.json"
        data = json.loads(path.read_text(encoding="utf-8"))
        self.assertEqual("#minecraft:is_overworld", data["biomes"])
        self.assertEqual("underground_ores", data["step"])

    def test_machine_textures_keep_dimensions_and_rgba_format(self):
        # PNGs are checked without Pillow so CI needs only the Python standard library.
        import struct
        def rgba(path):
            data = path.read_bytes()
            width, height, depth, color, *_ = struct.unpack(">IIBBBBB", data[16:29])
            self.assertEqual((8, 6), (depth, color))
            # This checks format and dimensions, not the visual appearance.
            return width, height
        for original in (ROOT / "tools/asset_sources/aluminum_machines").glob("*.png"):
            self.assertEqual(rgba(original), rgba(ASSETS / "textures/block" / original.name))


if __name__ == "__main__":
    unittest.main()
