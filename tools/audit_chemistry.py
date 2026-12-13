"""Read-only Minecraft recipe/resource audit. No real-world chemistry validation.

Outputs identifiers/statuses, never a synthesis guide. Reachability is an upper
bound: vanilla/loaded external materials are assumed available; machine/power,
heat, player progression and runtime recipe decoding still need game tests.
"""
import collections
import json
from pathlib import Path
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / "src/main"


def load_resources():
    tags = collections.defaultdict(list)
    mods = {"minecraft", "neoforge", "cbc_gc", "create", "jei"}
    vanilla = ROOT / ".gradle/caches/minecraft/versions/1.21.1/server_extracted.jar"
    if not vanilla.is_file():
        raise RuntimeError("Vanilla tag resources missing: prepare the local NeoForge/Gradle environment before auditing")
    # Common tags such as c:stripped_logs and c:stripped_woods come from NeoForge itself.
    properties = (ROOT / "gradle.properties").read_text(encoding="utf-8")
    version = re.search(r"(?m)^neo_version=(\S+)", properties)[1]
    neoforge = ROOT / ".gradle/repositories/ng_dummy_ng/net/neoforged/neoforge" / version / f"neoforge-{version}.jar"
    if not neoforge.is_file():
        raise RuntimeError("Run the Gradle build first to prepare NeoForge tag resources")
    archives = [vanilla, neoforge] + sorted((ROOT / "run/client/mods").glob("*.jar"))
    for path in archives:
        with zipfile.ZipFile(path) as archive:
            for name in ("META-INF/neoforge.mods.toml", "META-INF/mods.toml"):
                if name in archive.namelist():
                    text = archive.read(name).decode("utf-8")
                    for block in re.findall(r"\[\[mods\]\]([^\[]*)", text):
                        mods.update(re.findall(r'(?m)^\s*modId\s*=\s*"([^"]+)"', block))
            for name in archive.namelist():
                match = re.fullmatch(r"data/([^/]+)/tags/(item|fluid)/(.+)\.json", name)
                if match:
                    value = json.loads(archive.read(name))
                    key = (match[2], f"{match[1]}:{match[3]}")
                    if value.get("replace"):
                        tags[key].clear()
                    tags[key].extend(value.get("values", []))
    for path in (BASE / "resources/data").glob("*/tags/**/*.json"):
        rel = path.relative_to(BASE / "resources/data").parts
        if rel[2] not in ("item", "fluid"):
            continue
        key = (rel[2], f"{rel[0]}:" + "/".join(rel[3:]).removesuffix(".json"))
        value = json.loads(path.read_text(encoding="utf-8-sig"))
        if value.get("replace"):
            tags[key].clear()
        tags[key].extend(value.get("values", []))
    return tags, mods


def enabled(conditions, mods):
    def one(condition):
        kind = condition["type"]
        if kind == "neoforge:mod_loaded":
            return condition["modid"] in mods
        if kind == "neoforge:not":
            return not one(condition["value"])
        if kind in ("neoforge:and", "neoforge:or"):
            values = [one(c) for c in condition["values"]]
            return all(values) if kind.endswith(":and") else any(values)
        if kind in ("neoforge:true", "neoforge:false"):
            return kind.endswith(":true")
        raise ValueError(f"Unknown condition {kind}")
    return all(one(c) for c in conditions)


def token(stack, output=False):
    if "components" in stack and "minecraft:potion_contents" in stack["components"]:
        contents = stack["components"]["minecraft:potion_contents"]
        if isinstance(contents, str):
            return "potion:" + contents
        if isinstance(contents, dict) and "potion" in contents:
            return "potion:" + contents["potion"]
    if "fluid" in stack:
        return "fluid:" + stack["fluid"]
    if output and "amount" in stack:
        return "fluid:" + stack["id"]
    key = stack.get("item", stack.get("id"))
    return ("item:" + key) if key else None


def options(ingredient, tags, seen=frozenset()):
    if isinstance(ingredient, list):
        return set().union(*(options(i, tags, seen) for i in ingredient))
    if isinstance(ingredient, str):
        return {"item:" + ingredient}
    if "tag" in ingredient or "fluid_tag" in ingredient:
        kind = "fluid" if "fluid_tag" in ingredient else "item"
        tag = ingredient.get("fluid_tag", ingredient.get("tag"))
        key = (kind, tag)
        if key in seen:
            return set()
        result = set()
        for value in tags.get(key, []):
            name = value if isinstance(value, str) else value["id"]
            if name.startswith("#"):
                result.update(options({"fluid_tag" if kind == "fluid" else "tag": name[1:]}, tags, seen | {key}))
            else:
                result.add(kind + ":" + name)
        return result
    value = token(ingredient)
    if value is None:
        raise ValueError(f"Unsupported ingredient shape: {sorted(ingredient)}")
    return {value}


def recipe_data(path, tags):
    data = json.loads(path.read_text(encoding="utf-8-sig"))
    inputs = data.get("ingredients")
    if inputs is None:
        inputs = list(data.get("key", {}).values())
    if not inputs and "ingredient" in data:
        inputs = [data["ingredient"]]
    inputs = [options(i, tags) for i in inputs]
    outputs = data.get("results", [data["result"]] if isinstance(data.get("result"), dict) else [])
    outputs = {t for value in outputs if (t := token(value, output=True))}
    recipe_root = BASE / "resources/data/cbc_gc/recipe"
    name = path.relative_to(recipe_root).with_suffix("").as_posix() if path.is_relative_to(recipe_root) else path.stem
    return {"id": name, "type": data["type"], "conditions": data.get("neoforge:conditions", []),
            "inputs": inputs, "outputs": outputs, "raw": data}


def reachable(recipes, mods, seeds, fluids):
    stations = {
        "cbc_gc:filtering": {"item:cbc_gc:filter_basin"},
        "cbc_gc:autoclaving": {"item:cbc_gc:autoclave"},
        "cbc_gc:pharma_processing": {"item:cbc_gc:pharma_reactor"},
        "cbc_gc:tablet_pressing": {"item:cbc_gc:tablet_press"},
        "cbc_gc:pharma_packing": {"item:cbc_gc:pharma_packer"},
        "cbc_gc:aluminum_mixing": {"item:cbc_gc:aluminum_basin", "item:cbc_gc:aluminum_mixer"},
    }
    reached = set(seeds)
    active = [r for r in recipes if enabled(r["conditions"], mods)]
    # External material availability is explicitly an assumption, not a proof.
    for row in active:
        for group in row["inputs"]:
            reached.update(t for t in group if t.split(":")[1] in mods - {"cbc_gc", "c"})
    changed = True
    used = set()
    while changed:
        before = len(reached)
        for fluid in fluids:
            fluid_token, bucket_token = "fluid:cbc_gc:" + fluid, "item:cbc_gc:" + fluid + "_bucket"
            if fluid_token in reached or bucket_token in reached:
                reached.update((fluid_token, bucket_token))
        for row in active:
            if not stations.get(row.get("type"), set()).issubset(reached):
                continue
            if row["inputs"] and all(group & reached for group in row["inputs"]):
                reached.update(row["outputs"])
                used.add(row["id"])
        changed = len(reached) != before
    return reached, used, active


def audit():
    tags, installed = load_resources()
    source = (BASE / "java/net/mcreator/cbcgc/init/CbcGcModFluids.java").read_text(encoding="utf-8")
    fluids = sorted(set(re.findall(r'REGISTRY\.register\("([^"]+)"', source)) - set(re.findall(r'REGISTRY\.register\("(flowing_[^"]+)"', source)))
    formulas = (BASE / "java/net/mcreator/cbcgc/init/CbcGcChemicalFormulas.java").read_text(encoding="utf-8")
    solids = sorted(key for key in re.findall(r'Map.entry\("([^"]+)"', formulas)
                    if not key.endswith(("_bucket", "_item")))
    recipe_root = BASE / "resources/data/cbc_gc/recipe"
    paths = sorted(recipe_root.rglob("*.json"))
    rows = [recipe_data(path, tags) for path in paths]
    reactions = (BASE / "java/net/mcreator/cbcgc/fluid/CbcGcReactionTable.java").read_text(encoding="utf-8")
    world_rows = [{
        "id": f"world_reaction_{index}", "type": "world_reaction", "conditions": [],
        "inputs": [{"fluid:cbc_gc:" + first}, {"fluid:cbc_gc:" + second}],
        "outputs": {"fluid:cbc_gc:" + product}, "raw": {}
    } for index, (first, second, product) in enumerate(re.findall(
        r'new Reaction\("([^"]+)",\s*"([^"]+)",\s*"([^"]+)"', reactions))]
    seeds = {"item:cbc_gc:bauxite_ore", "item:cbc_gc:deepslate_bauxite_ore",
             "item:cbc_gc:raw_bauxite", "item:cbc_gc:urine_bucket",
             "item:cbc_gc:charred_log", "item:cbc_gc:charred_planks", "item:cbc_gc:rock_salt"}
    seeds.update("item:cbc_gc:raw_" + mineral for mineral in ("kaolin", "gypsum", "diatomite"))
    seeds.update("item:cbc_gc:" + plant for plant in ("flax_stalk", "chamomile_flowers", "aloe_leaf"))
    result = {
        "limits": ["Static upper-bound reachability, external vanilla/loaded-mod resources assumed obtainable.",
                   "No quantities, heat, processing order or real-world synthesis advice exported.",
                   "Worldgen/urine/charred wood are explicit non-recipe source assumptions.",
                   "Recipe existence is not proof of runtime decoding or machine operability."],
        "fluidCount": len(fluids), "solidMaterialCount": len(solids), "topLevelRecipeCount": len(rows),
        "types": dict(collections.Counter(r["type"] for r in rows)),
        "profiles": {}, "emptyTags": [], "capacityIssues": [], "missingGuards": [],
        "fluidsWithoutProductionRecipe": [], "overlappingInputs": [],
        "worldReactionCount": len(world_rows),
        "mixingProfiles": dict(collections.Counter(
            f"{r['raw'].get('heat_requirement', 'none')}/{r['raw'].get('processing_time', 'default')}"
            for r in rows if r["type"] == "cbc_gc:aluminum_mixing"))
    }
    minimal = {"minecraft", "neoforge", "cbc_gc", "create", "jei"}
    for label, mods in (("minimal", minimal), ("minimal_plus_diesel", minimal | {"createdieselgenerators"}),
                        ("installed", installed)):
        reached, used, active = reachable(rows + world_rows, mods, seeds, fluids)
        result["profiles"][label] = {
            "mods": sorted(mods), "activeRecipes": len(active) - len(world_rows),
            "reachableFluids": [f for f in fluids if "fluid:cbc_gc:" + f in reached],
            "unreachableFluids": [f for f in fluids if "fluid:cbc_gc:" + f not in reached],
            "blockedRecipeIds": sorted(r["id"] for r in active if r["inputs"] and r["id"] not in used),
            "reachableCoreItems": sorted(t.removeprefix("item:cbc_gc:") for t in reached
                                        if t.startswith("item:cbc_gc:") and not t.endswith("_bucket")),
            "fluidStatus": {f: ("reachable" if "fluid:cbc_gc:" + f in reached else "blocked") for f in fluids},
            "solidStatus": {s: ("reachable" if "item:cbc_gc:" + s in reached else "blocked") for s in solids},
        }
    for fluid in fluids:
        producers = [r["id"] for r in rows if "fluid:cbc_gc:" + fluid in r["outputs"]
                     and r["type"] != "create:emptying"]
        if not producers:
            result["fluidsWithoutProductionRecipe"].append(fluid)
    for row in rows:
        if any(not group for group in row["inputs"]) and enabled(row["conditions"], installed):
            result["emptyTags"].append(row["id"])
        namespaces = {t.split(":")[1] for group in row["inputs"] for t in group}
        namespaces |= {t.split(":")[1] for t in row["outputs"]}
        missing = namespaces - installed - {"c"}
        if missing and enabled(row["conditions"], installed):
            result["missingGuards"].append({"recipe": row["id"], "namespaces": sorted(missing)})
        if row["type"] in ("cbc_gc:aluminum_mixing", "create:mixing"):
            raw = row["raw"]
            ins = [i for i in raw.get("ingredients", []) if isinstance(i, dict) and ("fluid" in i or "fluid_tag" in i)]
            outs = [o for o in raw.get("results", []) if "amount" in o]
            cap = 4 if row["type"].startswith("cbc_gc:") else 2
            if len(ins) > cap or len(outs) > cap or any(i["amount"] > 1000 for i in ins + outs):
                result["capacityIssues"].append(row["id"])
    signatures = collections.defaultdict(list)
    for row in rows:
        raw = row["raw"]
        if raw["type"] != "cbc_gc:aluminum_mixing":
            continue
        signature = (raw["type"], raw.get("heat_requirement", "none"),
                     tuple(sorted(json.dumps(i, sort_keys=True) for i in raw.get("ingredients", []))))
        signatures[signature].append(row)
    result["overlappingInputs"] = [sorted(r["id"] for r in group) for group in signatures.values() if len(group) > 1]
    folder = ROOT / "build/reports/chemistry-audit"
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "static-audit.json").write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Fluids: {len(fluids)}; audited recipes: {len(rows)}; world reactions: {len(world_rows)}")
    for name, profile in result["profiles"].items():
        print(f"{name}: {len(profile['reachableFluids'])}/{len(fluids)} reachable (static upper bound)")
    for key in ("emptyTags", "capacityIssues", "overlappingInputs", "fluidsWithoutProductionRecipe"):
        print(f"{key}: {result[key]}")
    print(f"Full identifier/status report: {folder / 'static-audit.json'}")


if __name__ == "__main__":
    audit()
