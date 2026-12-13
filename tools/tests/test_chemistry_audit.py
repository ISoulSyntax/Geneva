import unittest
from tools.audit_chemistry import enabled, options, reachable, token


class ChemistryAuditTests(unittest.TestCase):
    def test_optional_conditions(self):
        condition = [{"type": "neoforge:mod_loaded", "modid": "optional_mod"}]
        self.assertFalse(enabled(condition, {"minecraft", "cbc_gc"}))
        self.assertTrue(enabled(condition, {"minecraft", "cbc_gc", "optional_mod"}))

    def test_unknown_conditions_are_not_silently_enabled(self):
        with self.assertRaises(ValueError):
            enabled([{"type": "unknown:condition"}], set())

    def test_nested_tags_and_cycles(self):
        tags = {("item", "test:a"): ["#test:b"], ("item", "test:b"): ["minecraft:paper", "#test:a"]}
        self.assertEqual({"item:minecraft:paper"}, options({"tag": "test:a"}, tags))

    def test_missing_tag_is_empty(self):
        self.assertEqual(set(), options({"tag": "test:missing"}, {}))

    def test_alternative_ingredients_are_or_not_and(self):
        group = [{"item": "minecraft:paper"}, {"item": "minecraft:stick"}]
        self.assertEqual({"item:minecraft:paper", "item:minecraft:stick"}, options(group, {}))

    def test_named_potion_is_not_an_arbitrary_bottle(self):
        one = token({"item": "minecraft:potion", "components": {"minecraft:potion_contents": {"potion": "test:one"}}})
        two = token({"item": "minecraft:potion", "components": {"minecraft:potion_contents": {"potion": "test:two"}}})
        self.assertNotEqual(one, two)
        self.assertEqual(one, token({"item": "minecraft:potion", "components": {"minecraft:potion_contents": "test:one"}}))

    def test_converting_empty_containers_cannot_bootstrap_a_fluid(self):
        rows = [{"id": "empty", "conditions": [], "inputs": [{"item:cbc_gc:test_fluid_bucket"}],
                 "outputs": {"fluid:cbc_gc:test_fluid"}}]
        reached, used, _ = reachable(rows, {"cbc_gc", "minecraft"}, set(), ["test_fluid"])
        self.assertNotIn("fluid:cbc_gc:test_fluid", reached)
        self.assertEqual(set(), used)

    def test_recipe_output_classification(self):
        self.assertEqual("fluid:cbc_gc:test_fluid", token({"id": "cbc_gc:test_fluid", "amount": 1}, output=True))
        self.assertEqual("item:cbc_gc:test_item", token({"id": "cbc_gc:test_item", "count": 1}, output=True))

    def test_filtering_requires_a_reachable_station(self):
        rows = [{"id": "example", "type": "cbc_gc:filtering", "conditions": [],
                 "inputs": [{"fluid:minecraft:water"}], "outputs": {"fluid:cbc_gc:filtered_water"}}]
        for seeds in (set(), {"item:cbc_gc:filter_basin"}):
            reached, _, _ = reachable(rows, {"minecraft", "cbc_gc"}, seeds, [])
            self.assertEqual(bool(seeds), "fluid:cbc_gc:filtered_water" in reached)

    def test_disabled_external_recipe_does_not_make_an_item_obtainable(self):
        rows = [{"id": "recipe", "conditions": [{"type": "neoforge:mod_loaded", "modid": "missing_mod"}],
                 "inputs": [{"item:minecraft:paper"}], "outputs": {"fluid:cbc_gc:test_fluid"}}]
        reached, _, active = reachable(rows, {"minecraft", "cbc_gc"}, set(), ["test_fluid"])
        self.assertEqual([], active)
        self.assertNotIn("fluid:cbc_gc:test_fluid", reached)


if __name__ == "__main__":
    unittest.main()
