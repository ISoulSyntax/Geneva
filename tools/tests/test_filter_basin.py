import json
from pathlib import Path
import unittest

ROOT=Path(__file__).resolve().parents[2]
RESOURCES=ROOT/"src/main/resources"
RECIPES=RESOURCES/"data/cbc_gc/recipe"
ASSETS=RESOURCES/"assets/cbc_gc"


def load(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


class FilterBasinTests(unittest.TestCase):
    def test_water_filtering_has_fluid_output_and_no_bottles(self):
        recipe=load(RECIPES/"filtration/water_filtering.json")
        self.assertEqual("cbc_gc:filtering",recipe["type"])
        self.assertEqual(200,recipe["processing_time"])
        self.assertEqual([{"item":"cbc_gc:laboratory_filter"},
                          {"type":"neoforge:single","fluid":"minecraft:water","amount":1000}],recipe["ingredients"])
        self.assertIn({"id":"cbc_gc:filtered_water","amount":1000},recipe["results"])
        self.assertIn({"id":"cbc_gc:spent_laboratory_filter","count":1},recipe["results"])
        self.assertNotIn("bottle",json.dumps(recipe))
        self.assertFalse((RECIPES/"filtration/water_bottling.json").exists())

    def test_bottle_and_bucket_are_separate_reversible_filling_operations(self):
        for name,empty,full,amount in (
                ("filtration/fill_filtered_water_bottle","minecraft:glass_bottle","cbc_gc:filtered_water_bottle",250),
                ("fill_filtered_water_bucket","minecraft:bucket","cbc_gc:filtered_water_bucket",1000)):
            recipe=load(RECIPES/(name+".json"))
            self.assertEqual("create:filling",recipe["type"])
            self.assertEqual([{"item":empty},{"type":"neoforge:single","fluid":"cbc_gc:filtered_water","amount":amount}],recipe["ingredients"])
            self.assertEqual([{"id":full,"count":1}],recipe["results"])
        for name,amount in (("filtration/empty_filtered_water_bottle",250),("empty_filtered_water_bucket",1000)):
            recipe=load(RECIPES/(name+".json"))
            self.assertEqual("create:emptying",recipe["type"])
            self.assertIn({"id":"cbc_gc:filtered_water","amount":amount},recipe["results"])

    def test_no_mandatory_bottle_in_the_new_water_consumer(self):
        recipe=load(RECIPES/"filtration/gel_from_filtered_water.json")
        self.assertIn({"type":"neoforge:single","fluid":"cbc_gc:filtered_water","amount":250},recipe["ingredients"])
        self.assertNotIn("bottle",json.dumps(recipe))

    def test_station_uses_our_basin_and_aluminium_not_a_press_housing(self):
        recipe=load(RECIPES/"filter_basin.json")
        inputs={value["item"] for value in recipe["key"].values()}
        self.assertIn("cbc_gc:aluminum_basin",inputs)
        self.assertIn("cbc_gc:aluminum_plate",inputs)
        self.assertEqual("create:mechanical_crafting",recipe["type"])
        self.assertEqual("cbc_gc:filter_basin",recipe["result"]["id"])
        self.assertFalse((RECIPES/"filter_press.json").exists())
        state=load(ASSETS/"blockstates/filter_basin.json")
        self.assertEqual({"facing="+face for face in ("north","south","west","east")},set(state["variants"]))

    def test_water_has_the_full_existing_registration_pattern(self):
        files={
            "CbcGcModFluidTypes.java":"FILTERED_WATER_TYPE",
            "CbcGcModFluids.java":"FLOWING_FILTERED_WATER",
            "CbcGcModBlocks.java":'createFluidBlock("filtered_water"',
            "CbcGcModItems.java":"FILTERED_WATER_BUCKET",
        }
        for file,token in files.items():
            source=(ROOT/"src/main/java/net/mcreator/cbcgc/init"/file).read_text(encoding="utf-8")
            self.assertIn(token,source)
        for path in ("blockstates/filtered_water.json","models/block/filtered_water.json","models/item/filtered_water_bucket.json"):
            self.assertTrue((ASSETS/path).exists(),path)
        for locale in ("ru_ru","en_us"):
            lang=load(ASSETS/f"lang/{locale}.json")
            for key in ("fluid_type.cbc_gc.filtered_water","item.cbc_gc.filtered_water_bucket","item.cbc_gc.filtered_water_bottle"):
                self.assertIn(key,lang)

    def test_world_bucket_placement_delegates_to_vanilla_water(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/item/CbcGcFilteredWaterBucketItem.java").read_text()
        self.assertIn("extends BucketItem",source)
        self.assertIn("CbcGcModFluids.FILTERED_WATER",source)
        self.assertIn("((BucketItem)Items.WATER_BUCKET).emptyContents",source)

    def test_cartridge_rebuild_is_not_free_or_multiplying(self):
        recipe=load(RECIPES/"filtration/rebuild_cartridge.json")
        self.assertEqual({"cbc_gc:spent_laboratory_filter","cbc_gc:filter_medium","cbc_gc:filter_cloth"},
                         {i["item"] for i in recipe["ingredients"]})
        self.assertEqual([{"id":"cbc_gc:laboratory_filter","count":1}],recipe["results"])

    def test_animation_shows_a_single_basin_and_rotor_not_piston(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/create/CbcGcFilteringCategory.java").read_text()
        self.assertIn("extends BasinCategory",source)
        self.assertIn("getCurrentAngle()",source)
        self.assertIn("CbcGcModBlocks.FILTER_BASIN",source)
        self.assertIn("CbcGcPartialModels.FILTER_BASIN_ROTOR",source)
        self.assertNotIn("MECHANICAL_PRESS_HEAD",source)
        self.assertNotIn("FILTER_PRESS",source)

    def test_bowl_keeps_its_original_walls_and_shaft_has_only_an_exterior_face(self):
        body=load(ASSETS/"models/block/filter_basin/block.json")
        original=load(ASSETS/"models/block/aluminum_basin/block.json")
        self.assertEqual(original["elements"],body["elements"])
        self.assertEqual(original["textures"],body["textures"])
        shaft=load(ASSETS/"models/block/filter_basin/shaft.json")
        self.assertEqual(1,len(shaft["elements"]))
        end=shaft["elements"][0]
        self.assertEqual({"south"},set(end["faces"]))
        self.assertGreater(end["from"][2],16)
        self.assertEqual(end["from"][2],end["to"][2])

    def test_renderer_draws_real_installed_filter_above_impeller_and_below_fluids(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/create/CbcGcFilterBasinRenderer.java").read_text()
        self.assertIn("basin.installedFilter()",source)
        self.assertIn("renderStatic(filter,ItemDisplayContext.NONE",source)
        self.assertIn("pose.translate(.5,7/16D,.5)",source)
        self.assertIn("Axis.YP.rotationDegrees(90)",source)
        self.assertNotIn("Axis.XP.rotationDegrees(90)",source)
        self.assertLess(source.index("renderStatic(filter"),source.index("fluid(basin.input"))

    def test_filter_resource_and_count_have_both_localizations(self):
        for locale in ("ru_ru","en_us"):
            lang=load(ASSETS/f"lang/{locale}.json")
            for key,slots in (("goggles.cbc_gc.filter_basin.count",1),
                              ("goggles.cbc_gc.filter_basin.uses",2),
                              ("goggles.cbc_gc.filter_basin.spent",1)):
                self.assertEqual(slots,lang[key].count("%s"))
            self.assertIn("tooltip.cbc_gc.filter_spent_after_three",lang)


if __name__=="__main__":
    unittest.main()
