"""Minecraft production batches; the sealed reactor is an abstract game operation."""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/data/cbc_gc/recipe/pharma"
MIX = "cbc_gc:aluminum_mixing"
PACK = "cbc_gc:pharma_packing"


def item(name):
    return {"item": name if ":" in name else "cbc_gc:" + name}


def fluid(name, amount):
    return {"type": "neoforge:single", "fluid": "cbc_gc:" + name, "amount": amount}


def save(name, value):
    (OUT / f"{name}.json").write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def batch(name, operation, inputs, count=1, ticks=120, vessel=False):
    results = [{"id": "cbc_gc:" + name, "count": count}]
    if vessel:
        results.append({"id": "cbc_gc:ceramic_lab_vessel", "count": 1})
    row = {"type": operation, "ingredients": [item(i) if isinstance(i, str) else i for i in inputs],
           "results": results}
    if ticks:
        row["processing_time"] = ticks
    save(name, row)


def liquid(name, ingredients, heat):
    save(name, {"type": MIX, "ingredients": ingredients, "heat_requirement": heat, "processing_time": 200,
                "results": [{"id": "cbc_gc:" + name, "amount": 1000}]})
    bucket = name + "_bucket"
    save("fill_" + bucket, {"type": "create:filling", "ingredients": [item("minecraft:bucket"), fluid(name, 1000)],
                            "results": [{"id": "cbc_gc:" + bucket, "count": 1}]})
    save("empty_" + bucket, {"type": "create:emptying", "ingredients": [item(bucket)],
                             "results": [{"id": "minecraft:bucket", "count": 1}, {"id": "cbc_gc:" + name, "amount": 1000}]})


def main():
    for name, pattern, parts in [
            ("medical_couch", ["WLL", "AAA", "I I"], {"W": "minecraft:white_wool", "L": "linen_fabric",
                                                       "A": "aluminum_plate", "I": "create:andesite_alloy"}),
            ("iv_drip", ["IB", "IH", "A "], {"I": "minecraft:iron_bars", "B": "create:brass_sheet",
                                                 "H": "aluminum_hose", "A": "aluminum_plate"})]:
        save(name, {"type": "create:mechanical_crafting", "accept_mirrored": False, "pattern": pattern,
                    "key": {key: item(value) for key, value in parts.items()},
                    "result": {"id": "cbc_gc:" + name, "count": 1}})
    batch("empty_iv_bag", "create:compacting", ["gel_base", "cellulose", "aluminum_hose"], 2, None)
    batch("saline_bag", MIX, ["empty_iv_bag", "purified_salt", fluid("distilled_water", 500)], 1, 180)
    batch("capsule_shell", "create:compacting", ["cellulose", "gel_base", fluid("coating_solution", 250)], 8, None)
    for drug in ("tranexamic_acid", "dextromethorphan"):
        capsule = drug + "_capsule"
        batch(capsule, PACK, ["capsule_shell", drug + "_granules"], 1, 80)
        batch(capsule + "_blister", PACK, ["blister_stock"] + [capsule] * 8, 1, 60)
    save("pharma_reactor", {
        "type": "create:mechanical_crafting", "accept_mirrored": False, "pattern": [" T ", "ACA", " M "],
        "key": {k: item(v) for k, v in {"T": "create:fluid_tank", "A": "aluminum_plate",
                                        "C": "aluminum_casing", "M": "create:precision_mechanism"}.items()},
        "result": {"id": "cbc_gc:pharma_reactor", "count": 1}})
    batch("blister_stock", "create:compacting", ["aluminum_plate", "minecraft:paper"], 8, None)
    batch("salicylate_fraction", MIX, ["packaged_botanical_base", "filter_cloth", fluid("distilled_water", 250)],
          2, 240, True)
    batch("acetyl_cartridge", MIX, ["ceramic_lab_vessel", "porous_ceramic_insert", fluid("vinegar", 250)], 2, 320)
    batch("biosynthesis_cassette", "create:compacting",
          ["create:electron_tube", "porous_ceramic_insert", "aluminum_plate", "laboratory_filter"], 2, None)
    batch("heterocyclic_fraction", MIX, ["organic_concentrate", "purified_amino_acid_kit", "porous_ceramic_insert"], 2, 360)
    batch("amino_fraction", MIX, ["basic_amino_acid_kit", "organic_concentrate", fluid("distilled_water", 250)], 2, 280)
    batch("empty_oxygen_cartridge", "create:compacting", ["aluminum_plate", "create:fluid_pipe"], 1, None)
    batch("oxygen_cartridge", "create:filling", ["empty_oxygen_cartridge", fluid("oxygen", 1000)], 1, None)
    batch("electrode_pair", "create:compacting", ["create:copper_sheet", "gel_base", "filter_cloth"], 2, None)
    batch("respiratory_kit", PACK, ["oxygen_cartridge", "aluminum_hose", "filter_cloth", "linen_fabric"])
    batch("cardiac_kit", PACK, ["electrode_pair", "create:electron_tube", "create:precision_mechanism", "linen_fabric"])
    liquid("starch_paste", [item("starch"), fluid("filtered_water", 1000)], "heated")
    liquid("coating_solution", [item("cellulose"), fluid("distilled_water", 750), fluid("glycerol", 250)], "none")
    batch("glass_ampoule", "create:compacting", ["minecraft:glass_pane", "minecraft:glass_pane",
                                                  "minecraft:glass_bottle"], 4, None)
    batch("sterile_ampoule", "cbc_gc:autoclaving", ["glass_ampoule", fluid("filtered_water", 250)], 1, 120)
    for drug, auxiliary in [("tranexamic_acid", "laboratory_filter"), ("ondansetron", "purified_salt"),
                            ("paracetamol", "glucose")]:
        solution = drug + "_solution"
        liquid(solution, [item(drug + "_substance"), item(auxiliary), fluid("distilled_water", 1000)], "none")
        batch(drug + "_ampoule", "create:filling", ["sterile_ampoule", fluid(solution, 250)], 1, None)
    batch("dry_binder", "create:compacting", ["cellulose", "glucose"], 4, None)
    batch("coated_pellets", "create:filling", ["dry_binder", fluid("coating_solution", 125)], 1, None)
    batch("aromatic_fraction", MIX, ["botanical_concentrate", "filter_paper", fluid("distilled_water", 250)], 3, 240)
    batch("aminophenol_fraction", "cbc_gc:pharma_processing", ["aromatic_fraction", "amino_fraction"], 2, 200)
    batch("chiral_resin", "create:compacting", ["gel_base", "purified_amino_acid_kit", "filter_medium"], 2, None)
    batch("nucleoside_fraction", MIX, ["purified_nucleotide_kit", "laboratory_filter", fluid("filtered_water", 250)], 3, 320)
    batch("pyrimidine_core", "create:compacting", ["nucleoside_fraction", "sulfur_crystal", "chiral_resin"], 2, None)
    batch("pyrazine_core", "cbc_gc:pharma_processing", ["heterocyclic_fraction", "aromatic_fraction", "silicon_crystal"], 2, 320)
    for drug, inputs, duration, granulation, additives in [
            ("aspirin", ["salicylate_fraction", "acetyl_cartridge"], 240, MIX, ["tablet_blend"]),
            ("penicillin_v", ["biosynthesis_cassette", "organic_concentrate", "sterile_vessel"], 400,
             "create:compacting", ["dry_binder"]),
            ("ondansetron", ["heterocyclic_fraction", "amino_fraction", "sterile_vessel"], 480,
             MIX, ["glucose", "coated_pellets"]),
            ("tranexamic_acid", ["amino_fraction", "purified_salt", "porous_ceramic_insert"], 360,
             MIX, ["cellulose", fluid("starch_paste", 125)]),
            ("paracetamol", ["aminophenol_fraction", "acetyl_cartridge"], 260,
             "create:mixing", ["tablet_blend", fluid("starch_paste", 250)]),
            ("dextromethorphan", ["aromatic_fraction", "chiral_resin", "heterocyclic_fraction"], 420,
             "create:compacting", ["coated_pellets", "glucose"]),
            ("favipiravir", ["pyrazine_core", "porous_ceramic_insert", "sterile_vessel"], 500,
             MIX, ["dry_binder", fluid("coating_solution", 250)]),
            ("lamivudine", ["pyrimidine_core", "nucleoside_fraction", "sterile_vessel", "laboratory_filter"], 540,
             MIX, ["tablet_blend", "coated_pellets", fluid("starch_paste", 125)])]:
        batch(drug + "_substance", "cbc_gc:pharma_processing", inputs, 2, duration)
        batch(drug + "_granules", granulation, [drug + "_substance", *additives], 4, 160)
        batch(drug + "_tablet", "cbc_gc:tablet_pressing", [drug + "_granules"], 1, 80)
        batch(drug, PACK, ["blister_stock"] + [drug + "_tablet"] * 8, 1, 60)


if __name__ == "__main__":
    main()
