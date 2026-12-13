"""Original pharmacy geometry and 16 px sprites; block materials resolve from live Create/vanilla resources."""
import json
from PIL import Image
from generate_base_material_assets import ASSETS, DATA, write_json


def part(start, end, texture, **faces):
    return {"from": start, "to": end, "faces": {
        face: {"texture": "#" + faces.get(face, texture)}
        for face in ("up", "down", "north", "south", "west", "east")}}


def station(name, body, moving):
    textures = {
        "particle": "cbc_gc:block/aluminum_casing", "casing": "cbc_gc:block/aluminum_casing",
        "metal": "cbc_gc:block/aluminum_block", "hub": "create:block/gearbox",
        "rim": "create:block/brass_block", "foot": "create:block/depot_side",
        "deck": "create:block/depot_top", "press": "create:block/mechanical_press_side",
        "crown": "create:block/mechanical_press_top", "ram": "create:block/mechanical_press_head",
        "drum": "create:block/fluid_tank", "lid": "create:block/fluid_tank_top",
        "wrap": "create:block/packager_horizontal_unpowered", "dark": "create:block/andesite_block",
        "seal": "minecraft:block/oxidized_copper", "steel": "create:block/roller_metal",
        "shaft": "create:block/axis_top", "copper": "create:block/copper_casing",
        "gauge": "create:block/gauge"}
    body = [part([0, 0, 0], [16, 3, 16], "foot", up="deck"),
            part([0, 3, 12], [16, 14, 16], "casing", south="hub")] + body
    for model, pieces in (("block", body), ("moving", moving), ("item", body + moving)):
        keys = {face["texture"][1:] for piece in pieces for face in piece["faces"].values()}
        mapping = {k: v for k, v in textures.items() if k in keys or k == "particle"}
        path = ASSETS / "models/block" / name / (model + ".json")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text('{\n  "parent":"minecraft:block/block",\n  "textures":' + json.dumps(mapping)
                        + ',\n  "elements":[\n    ' + ',\n    '.join(map(json.dumps, pieces)) + '\n  ]\n}\n',
                        encoding="utf-8")
    write_json(ASSETS / f"blockstates/{name}.json", {"variants": {
        f"facing={d}": {"model": f"cbc_gc:block/{name}/block", "y": i * 90}
        for i, d in enumerate(("north", "east", "south", "west"))}})
    write_json(ASSETS / f"models/item/{name}.json", {"parent": f"cbc_gc:block/{name}/item"})
    write_json(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "cbc_gc:" + name}],
         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def machines():
    station("pharma_reactor", [
        part([1, 3, 4], [15, 14, 12], "drum"), part([0, 14, 2], [16, 16, 16], "copper", up="lid"),
        part([0, 3, 2], [2, 14, 4], "rim"), part([14, 3, 2], [16, 14, 4], "rim"),
        part([2, 3, 3], [14, 14, 4], "copper"), part([3, 3, 2], [13, 13, 3], "dark"),
        part([0, 10, 1], [4, 14, 2], "metal", north="gauge"), part([12, 4, 1], [16, 8, 2], "seal")], [
        part([5, 5, 1], [11, 11, 2], "metal"), part([6, 4, 1], [10, 5, 2], "seal"),
        part([6, 11, 1], [10, 12, 2], "seal"), part([4, 6, 1], [5, 10, 2], "seal"),
        part([11, 6, 1], [12, 10, 2], "seal"), part([6, 6, .5], [10, 10, 1], "rim", north="shaft"),
        part([7, 10, .5], [9, 11, 1], "rim")])
    station("autoclave", [
        part([1, 3, 3], [15, 14, 12], "drum"), part([0, 14, 1], [16, 16, 16], "metal", up="lid"),
        part([2, 3, 2], [14, 13, 3], "metal"), part([3, 4, 1.5], [13, 12, 2], "seal"),
        part([4, 3, 1.5], [12, 4, 2], "seal"), part([4, 12, 1.5], [12, 13, 2], "seal"),
        part([5, 5, 1], [11, 11, 1.5], "dark"), part([0, 6, 2], [2, 10, 5], "rim"),
        part([14, 6, 2], [16, 10, 5], "rim")], [
        part([7, 4, .25], [9, 12, 1], "rim"), part([4, 7, .25], [7, 9, 1], "rim"),
        part([9, 7, .25], [12, 9, 1], "rim"), part([6.5, 6.5, 0], [9.5, 9.5, .25], "metal", north="shaft")])
    station("tablet_press", [
        part([0, 3, 1], [2, 14, 12], "metal"), part([14, 3, 1], [16, 14, 12], "metal"),
        part([2, 10, 1], [14, 14, 12], "press"), part([0, 14, 0], [16, 16, 16], "metal", up="crown"),
        part([3, 3, 2], [13, 4, 11], "seal", up="deck"), part([5, 4, 4], [11, 5, 9], "rim")], [
        part([6, 9, 5], [10, 14, 9], "steel"), part([4, 8, 3], [12, 9, 10], "ram")])
    station("pharma_packer", [
        part([0, 3, 2], [16, 5, 12], "dark", up="deck"), part([0, 5, 5], [2, 13, 12], "rim"),
        part([14, 5, 5], [16, 13, 12], "rim"), part([0, 10, 1], [16, 14, 5], "wrap"),
        part([2, 10, 5], [14, 14, 12], "casing"), part([0, 14, 1], [16, 16, 16], "metal", up="casing"),
        part([11, 5, 2], [14, 9, 10], "seal"), part([1, 5, 1], [2, 9, 5], "metal")], [
        part([2, 5.25, 2], [5, 9, 10], "steel"), part([5, 5.25, 2], [6, 9, 10], "rim")])


def sprite(name, rows, palette=None):
    colors = {"#": "31343f", "b": "56586a", "m": "858b9f", "s": "b9c9d2", "w": "e5f2ee",
              "W": "fffff5", "t": "23726d", "g": "40a99a", "G": "86ded0", "p": "7a598f",
              "l": "ad86cc", "L": "e0c3f6", "a": "af713d", "y": "efb85b", "Y": "ffeea2"}
    colors.update(palette or {})
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows, (16-len(rows))//2):
        assert len(row) <= 16
        for x, symbol in enumerate(row):
            if symbol != ".":
                image.putpixel((x, y), tuple(bytes.fromhex(colors[symbol]))+(255,))
    image.save(ASSETS / f"textures/item/{name}.png")
    write_json(ASSETS / f"models/item/{name}.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": f"cbc_gc:item/{name}"}})


def blister(drug, palette, capsule=False):
    overrides = []
    for spent in range(8):
        rows = []
        for pair in range(4):
            full = ("wLs", "Lll", "sps") if not capsule else ("sWLL", "WWlp", "mspp")
            empty = ("sbs", "b#m", "sms") if not capsule else ("sbbm", "b##b", "mmms")
            cells = [empty if 2*pair+side < spent else full for side in range(2)]
            for left, right in zip(*cells):
                rows.append((".bW" if capsule else "..bW")+left+"sw"+right+"sb")
            if pair != 3:
                rows.append(".bwwwsswsssssmb" if capsule else "..bwwsswssssmb")
        # A foil edge and eight separately emptied pockets.
        rows.append("..bbbbbbbbbbbb" if capsule else "...bbbbbbbbbb")
        name = f"{drug}_used_{spent}" if spent else drug
        sprite(name, rows, palette)
        if spent:
            overrides.append({"predicate": {"cbc_gc:used_tablets": spent}, "model": f"cbc_gc:item/{name}"})
    write_json(ASSETS / f"models/item/{drug}.json", {"parent": "minecraft:item/generated",
               "textures": {"layer0": f"cbc_gc:item/{drug}"}, "overrides": overrides})


def liquids():
    # Keep the existing animated water frames and the vanilla metal bucket.
    for name, base, opacity in [("starch_paste", (206, 186, 139), 245),
                                ("coating_solution", (98, 169, 148), 210),
                                ("tranexamic_acid_solution", (212, 102, 110), 192),
                                ("ondansetron_solution", (167, 112, 202), 192),
                                ("paracetamol_solution", (208, 164, 64), 192)]:
        for shape in ("still", "flow", "bucket"):
            directory = "item" if shape == "bucket" else "block"
            src = ASSETS / f"textures/{directory}/filtered_water_{shape}.png"
            dest = src.with_name(f"{name}_{shape}.png")
            im = Image.open(src).convert("RGBA")
            def tint(pixel):
                r, g, b, a = pixel
                if r == b:
                    return pixel
                delta = (r - 52) if shape == "bucket" else (r - 122)
                return tuple(min(255, v + delta) for v in base) + (255 if shape == "bucket" else opacity,)
            im.putdata([tint(im.getpixel((x, y))) for y in range(im.height) for x in range(im.width)])
            im.save(dest)
            if shape != "bucket":
                dest.with_suffix(".png.mcmeta").write_bytes(src.with_suffix(".png.mcmeta").read_bytes())
        write_json(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": f"cbc_gc:block/{name}"}}})
        write_json(ASSETS / f"models/block/{name}.json", {"textures": {"particle": f"cbc_gc:block/{name}_still"}})
        write_json(ASSETS / f"models/item/{name}_bucket.json", {"parent": "minecraft:item/generated",
                   "textures": {"layer0": f"cbc_gc:item/{name}_bucket"}})


def items():
    sprite("capsule_shell", [".........bbbb", "........bWwwsb", ".......bWwssmb", "......bwwssmmb",
                            "......bsbsmmmb", "...bbb.bmbbmb", "..bWWWb.bbbb", ".bWWwwsb",
                            ".bWwwssb", ".bwwssmb", "..bssmb", "...bbb"])
    from iv_assets import bags
    bags(sprite)
    for name, colors in {
        "glass": ("818799", "abbace", "d9e8ec"),
        "sterile": ("308587", "75ccc5", "c6fff7"),
        "tranexamic_acid": ("8b384d", "dc6565", "ffb39e"),
        "ondansetron": ("604183", "a472ce", "e1b8ff"),
        "paracetamol": ("9a6429", "e6ad3d", "ffe594")}.items():
        dose = ["....bWLlllpb", "....bWLlllpb", "....bwllllpb", "....bLllllpb", "....bplllppb"]
        if name in ("glass", "sterile"):
            dose = ["....bW....mb", "....bW....mb", "....bw....mb", "....bs....mb", "....bsssssmb"]
        sprite(name + "_ampoule", ["......bbbb", "......bWsb", "......bwsb", "......bllb", "......bppb",
                                  ".....bWssmb", "....bWwwssmb", "....bW....mb"] + dose +
               ["....bwwssmmb", ".....bbbbbb"], dict(zip("plL", colors)))
    sprite("emergency_stabilizer", [
        ".....######", "....#myYYam#", "....#b####b#", "..############",
        ".#GGGGGggggggg#", ".#gtgggWWgggtg#", ".#gtgggWWgggtg#", ".#gtgWWWWWWgtg#",
        ".#bYbWWWWWWbYb#", ".#tayttWWttayt#", ".#gtgggWWgggtg#", ".#gtggggggggtg#",
        ".#tttttttttttb#", "..############"])
    sprite("sterile_dressing", [
        ".........bb", ".......bbWWb", ".....bbWWwwsb", "...bbWWwwGGwsb", ".bbWWwwGGggswmb",
        "bWWwwGGggwwsmb#", "bwssgggwwsmb#b", "#mswgwwsmb#bb", ".#mswsmb#bb", "..#mmb#bb", "...###"])
    sprite("sterile_vessel", [
        "....bbbbbbbb", "...bWWWWWWwwb", "..bGGGGGGggggb", "..bggggggggttb", "...bttttttttb",
        "...bWWwwwwwsb", "...bWwwggwwsb", "....bwwggwsb", "....bwwwwssb", "....bswssmmb", ".....bbbbbb"])
    powder = [
        ".......p..l", ".....plLl..p", "....plLLWlp..l", "..pplWLlLLlp", ".plLLLlWLlllp.p",
        "plLlWLLllplLlpp", "bplllplLLllppb", ".bbpppllpppbb", "...bbbbbbbb"]
    tablet = [
        "......bbbb", "....bbWWWWbb", "...bWWWWWplLb", "..bWWWWplLLLlb", "..bWWplLLLLLlb",
        "..bsplLLLLllpb", "..bmpLllllpppb", "...bpppppppbb", "....bbbbbbb"]
    sprite("tablet_blend", powder)
    sprite("stabilizer_tablet", tablet)
    granules = ["......Llp..p", "...Ll.pl...Ll", "...lp..Llp.pl", ".Ll..l.pl.Llp",
                ".lp.Llp.Ll.plLl", "..Lplp..lp.Lplp", "..pp..Llp..pp", "......pl..p"]
    for drug, colors in {
        "aspirin": ("375989", "669dd0", "bdeaff"),
        "penicillin_v": ("26664f", "4db182", "b3f6ad"),
        "ondansetron": ("604183", "a472ce", "e1b8ff"),
        "paracetamol": ("9a6429", "e6ad3d", "ffe594"),
        "dextromethorphan": ("95432b", "ed7e3a", "ffc493"),
        "favipiravir": ("13626b", "28bbc8", "96fff2"),
        "lamivudine": ("902760", "df61a3", "ffbcdf"),
        "tranexamic_acid": ("8b384d", "dc6565", "ffb39e")}.items():
        palette = dict(zip("plL", colors))
        blister(drug, palette)
        if drug in ("dextromethorphan", "tranexamic_acid"):
            sprite(drug + "_capsule", [".........bbbb", "........bWLLlb", ".......bWLLllpb",
                   "......bWLLlllpb", ".....bLWlllllpb", "....bWblllllppb", "...bWWWblllppb",
                   "..bWWwwwblppb", ".bWWwwwssbpb", ".bWwwwssmmb", ".bwwwssmmb", ".bwsssmmb",
                   "..bsmmmb", "...bbbb"], palette)
            blister(drug + "_capsule_blister", palette, True)
        for suffix, rows in [("_substance", powder), ("_granules", granules), ("_tablet", tablet)]:
            sprite(drug + suffix, rows, palette)
    for name, colors in [("salicylate_fraction", ("6a6444", "b1af79", "e3ecae")),
                         ("aromatic_fraction", ("6d493e", "b57c59", "e6af71")),
                         ("aminophenol_fraction", ("92652c", "ccad61", "f7e295")),
                         ("nucleoside_fraction", ("6d405f", "b0648e", "f5b5e0")),
                         ("dry_binder", ("716552", "b2a898", "f5eedb")),
                         ("amino_fraction", ("996540", "cf996a", "ffe5bb")),
                         ("heterocyclic_fraction", ("50546b", "8f93b9", "cecce4"))]:
        sprite(name, powder, dict(zip("plL", colors)))
    sprite("coated_pellets", granules, {"p": "477d76", "l": "91c7b1", "L": "e1f9e3"})
    sprite("chiral_resin", ["......bb", "....bbYYbb.bb", "...bYYyyaabyYb", "..bYyyyayaaayb", "..byyaayyyyab",
                            ".bYaayYYyyaab", ".byayyyyaabb", "..bbbaaaab", ".....bbbb"])
    for name, colors in [("pyrimidine_core", ("702a55", "bf6189", "ffb8da")),
                         ("pyrazine_core", ("206677", "6bbbc4", "a9f6ec"))]:
        sprite(name, [".....######", "....#WLLLLlb", "...#WLlllllpb", "..#WLllpplllpb", "..#Llppbbpplpb",
                      "..#Llpb..bplpb", "..#llpb..bplpb", "..bllppbbpplpb", "..bplllpplllpb", "...bpllllllpb",
                      "....bppppppb", ".....bbbbbb"], dict(zip("plL", colors)))
    sprite("blister_stock", [".........bb", ".......bbWWb", ".....bbWWssmb", "...bbWWssmmwsb",
                             ".bbWWssmmwwsmb", "bWWssmmwwsmbbb", "bssmmwwsmbbmb", ".bmwwsmbbmb", "..bsmbbmb", "...bbb"])
    sprite("electrode_pair", ["..#####", ".#wwwws#..###", ".#wYYaw#.#...#", ".#wyaaw##....#", ".#wwwws#.....#",
                              "..#####..#####", "..#.....#wwwws#", "..#.....#wYYaw#", "...#####wwyaaw#", "........#wwwws#", ".........#####"])
    for name, stripe in [("empty_oxygen_cartridge", "m"), ("oxygen_cartridge", "G"), ("acetyl_cartridge", "y")]:
        sprite(name, ["......####", "......#ys#", ".....#mmsb#", "....#swwsmb#", "....#wwssmb#",
                      "....#" + stripe*6 + "#", "....#" + stripe*6 + "#", "....#wwssmb#", "....#wwssmb#",
                      "....#wwssmb#", "....#wwssmb#", "....#ssmmbb#", ".....######"])
    sprite("biosynthesis_cassette", ["...##########", "..#yyYyyyyyaa#", "..#mwwwwwwsmb#", "..#mwGGGGtsmb#",
                                    "..#mwgttgtsmb#", "..#mwGGGGtsmb#", "..#mwwwwwwsmb#", "..#yyYyyyyyaa#", "...##########"])
    for name, symbol, palette in [
            ("respiratory_kit", ["gggwwggg", "ggwggwgg", "ggwggwgg", "ggwggwgg", "gggwwggg"],
             {"g":"477bb4", "G":"88c4ee", "t":"2d4d7b"}),
            ("cardiac_kit", ["gwwggwwg", "wwwwwwww", "gwwwwwwg", "ggwwwwgg", "gggwwggg"],
             {"g":"bf4943", "G":"ff8768", "t":"883738"})]:
        sprite(name, [".....######", "....#myYYam#", "....#b####b#", "..############",
                      ".#GGGGGggggggg#", ".#gtggggggggtg#"] +
                     [".#gt"+row+"tg#" for row in symbol]+[".#gYggggggggYg#", ".#tttttttttttb#", "..############"], palette)


def recovery():
    textures = {"particle": "cbc_gc:block/aluminum_block", "frame": "cbc_gc:block/aluminum_block",
                "dark": "create:block/andesite_block",
                "top": "create:block/seat/top_cyan", "side": "create:block/seat/side_cyan",
                "pillow": "create:block/seat/top_white", "hem": "create:block/seat/side_white"}

    def model(name, parts, display=None):
        # Item geometry spans two blocks. Seat fabric is rows 8–11.
        for piece in parts:
            dx, dy, dz = [b-a for a, b in zip(piece["from"], piece["to"])]
            for face, entry in piece["faces"].items():
                w, h = (dx, dz) if face in ("up", "down") else (dz if face in ("west", "east") else dx, dy)
                if entry["texture"] in ("#side", "#hem"):
                    entry["uv"] = [0, 8, w, 12]
                elif entry["texture"] in ("#pillow", "#top"):
                    entry["uv"] = [0, 0, 16, 16]
                else:
                    entry["uv"] = [0, 0, min(w, 16), min(h, 16)]
        used = {face["texture"][1:] for piece in parts for face in piece["faces"].values()}
        obj = {"parent": "minecraft:block/block", "elements": parts,
               "textures": {k: v for k, v in textures.items() if k in used or k == "particle"}}
        if display:
            obj["display"] = display
        path = ASSETS / f"models/block/{name}.json"
        path.write_text(json.dumps(obj, separators=(",", ":")).replace('},{"from"', '},\n{"from"')+"\n", encoding="utf-8")

    def drop(name, foot=False):
        conditions = [{"condition": "minecraft:survives_explosion"}]
        if foot:
            conditions.append({"condition": "minecraft:block_state_property", "block": "cbc_gc:"+name,
                               "properties": {"head": "false"}})
        write_json(DATA / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [
            {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "cbc_gc:"+name}], "conditions": conditions}]})
    variants = {}
    both = []
    for head in (False, True):
        # The headboard occupies the first pixel. Never run fabric through its back or sides.
        parts = [part([0, 3, 0], [16, 5, 16], "frame"),
                 part([0, 5, 1 if head else 0], [16, 8, 16], "side", up="top", down="top")]
        z = 1 if head else 12
        for x in (1, 12):
            parts += [part([x, 0, z], [x+3, 1, z+3], "dark"), part([x, 1, z], [x+3, 3, z+3], "frame"),
                      part([x, 2, 0], [x+2, 3, z], "dark"),
                      part([x, 2, z+3], [x+2, 3, 16], "dark")]
        if head:
            parts += [part([2, 8, 1], [14, 9.5, 9], "hem", up="pillow", down="pillow"),
                      part([0, 5, 0], [16, 10, 1], "frame")]
        name = "medical_couch_" + ("head" if head else "foot")
        model(name, parts)
        for i, d in enumerate(("north", "east", "south", "west")):
            variants[f"facing={d},head={str(head).lower()}"] = {"model": "cbc_gc:block/"+name, "y": i*90}
        for piece in parts:
            for key in ("from", "to"):
                piece[key][2] += -8 if head else 8
        both.extend(parts)
    model("medical_couch", both, {"gui": {"rotation": [30, 45, 0], "translation": [0, 2, 0], "scale": [.48]*3}})
    write_json(ASSETS / "blockstates/medical_couch.json", {"variants": variants})
    drop("medical_couch", True)
    from iv_assets import drip
    drip()
    variants = {}
    for fill in range(5):
        name = "iv_drip_"+str(fill)
        for i, d in enumerate(("north", "east", "south", "west")):
            variants[f"facing={d},fill={fill}"] = {"model": "cbc_gc:block/"+name, "y": i*90}
    write_json(ASSETS / "blockstates/iv_drip.json", {"variants": variants})
    drop("iv_drip")
    write_json(ASSETS / "models/item/medical_couch.json", {"parent": "cbc_gc:block/medical_couch"})
    write_json(ASSETS / "models/item/iv_drip.json", {"parent": "cbc_gc:block/iv_drip_4",
               "display": {"gui": {"rotation": [20, 70, 0], "translation": [-.6, 2, 0], "scale": [.65]*3}}})


if __name__ == "__main__":
    recovery()
    machines()
    items()
    liquids()
