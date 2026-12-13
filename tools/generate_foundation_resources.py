"""Reproducible harmless mineral/crop resources, using vanilla/Create visual references.

Development dependency: Pillow. Run from the repository root.
"""
import json
from pathlib import Path
from PIL import Image, ImageDraw
from generate_base_material_assets import reference, tint, write_json, ROOT, ASSETS, DATA

MINERALS = {
    "kaolin": ("Каолин", "Kaolin", (147, 133, 119), (253, 245, 227), -16, 96, 5),
    "gypsum": ("Гипс", "Gypsum", (132, 140, 148), (249, 253, 255), -32, 64, 5),
    "diatomite": ("Диатомит", "Diatomite", (145, 137, 103), (246, 238, 199), 0, 96, 4),
}
CROPS = {
    "flax": ("Лён", "Flax", "flax_stalk", ["minecraft:plains", "minecraft:sunflower_plains"]),
    "chamomile": ("Ромашка", "Chamomile", "chamomile_flowers", ["minecraft:meadow", "minecraft:flower_forest"]),
    "aloe": ("Алоэ", "Aloe", "aloe_leaf", ["minecraft:desert", "minecraft:badlands"]),
}
# Each icon inherits the silhouette/shading of a real Create/vanilla counterpart.
MATERIALS = {
    "raw_kaolin": ("Сырой каолин", "Raw Kaolin", "create", "crushed_raw_aluminum", (147,133,119), (253,245,227)),
    "raw_gypsum": ("Сырой гипс", "Raw Gypsum", "create", "crushed_raw_aluminum", (132,140,148), (249,253,255)),
    "raw_diatomite": ("Сырой диатомит", "Raw Diatomite", "create", "crushed_raw_aluminum", (145,137,103), (246,238,199)),
    "kaolin_powder": ("Каолиновый порошок", "Kaolin Powder", "create", "wheat_flour", (148,137,120), (255,249,234)),
    "gypsum_powder": ("Гипсовый порошок", "Gypsum Powder", "create", "wheat_flour", (130,141,151), (255,255,255)),
    "diatomite_powder": ("Диатомитовый порошок", "Diatomite Powder", "create", "wheat_flour", (144,137,108), (253,247,216)),
    "ceramic_paste": ("Керамическая масса", "Ceramic Paste", "create", "dough", (120,107,95), (236,226,209)),
    "unfired_lab_vessel": ("Необожжённый лабораторный сосуд", "Unfired Lab Vessel", "minecraft", "flower_pot", (83,89,95), (195,198,193)),
    "ceramic_lab_vessel": ("Керамический лабораторный сосуд", "Ceramic Lab Vessel", "minecraft", "flower_pot", (120,112,101), (252,246,225)),
    "porous_ceramic_insert": ("Пористая керамическая вставка", "Porous Ceramic Insert", "create", "sand_paper", (126,123,107), (250,244,218)),
    "filter_medium": ("Фильтрующая засыпка", "Filter Medium", "create", "wheat_flour", (97,116,111), (231,243,216)),
    "flax_stalk": ("Стебли льна", "Flax Stalks", "minecraft", "wheat", (61,90,51), (174,203,112)),
    "chamomile_flowers": ("Соцветия ромашки", "Chamomile Flowers", "minecraft", "oxeye_daisy", None, None),
    "aloe_leaf": ("Лист алоэ", "Aloe Leaf", "minecraft", "kelp", (31,78,59), (150,210,133)),
    "flax_fiber": ("Льняное волокно", "Flax Fiber", "create", "pulp", (133,123,92), (250,240,201)),
    "linen_fabric": ("Льняная ткань", "Linen Fabric", "minecraft", "paper", (136,125,94), (242,231,192)),
    "filter_cloth": ("Фильтровальная ткань", "Filter Cloth", "minecraft", "paper", (104,127,129), (234,248,241)),
    "dried_chamomile": ("Сушёная ромашка", "Dried Chamomile", "minecraft", "wheat", (95,76,43), (212,187,115)),
    "botanical_concentrate": ("Растительная основа", "Botanical Base", "create", "dough", (58,92,55), (172,196,104)),
    "gel_base": ("Гелевая основа", "Gel Base", "minecraft", "slime_ball", (53,112,91), (191,235,194)),
    "filter_paper": ("Фильтровальная бумага", "Filter Paper", "minecraft", "paper", (143,160,169), (252,255,253)),
    "gypsum_mold": ("Гипсовая форма", "Gypsum Mold", "create", "sturdy_sheet", (196,194,182), (255,254,241)),
    "laboratory_filter": ("Лабораторный фильтрующий элемент", "Laboratory Filter Element", "create", "filter", (79,112,126), (228,242,242)),
    "dressing_blank": ("Перевязочная заготовка", "Dressing Blank", "minecraft", "paper", (142,146,141), (255,254,241)),
    "packaged_botanical_base": ("Упакованная растительная основа", "Packaged Botanical Base", "create", "cardboard", (84,104,72), (215,225,171)),
}
LABELS = {}


def label(kind, name, ru, en):
    LABELS[f"{kind}.cbc_gc.{name}"] = (ru, en)


def item_icon(name, namespace, counterpart, low, high):
    # Flowers use block sprites as their vanilla item does.
    prefix = "block/" if counterpart == "oxeye_daisy" else "item/"
    image = reference(namespace, prefix + counterpart)
    if low is not None:
        image = tint(image, low, high)
    if name in ("linen_fabric", "filter_cloth", "dressing_blank"):
        # A restrained weave on the vanilla paper silhouette.
        for y in range(image.height):
            for x in range(image.width):
                r,g,b,a = image.getpixel((x,y))
                if a and x % 3 == 0 and y % 3 == 0:
                    image.putpixel((x,y),(max(0,r-24),max(0,g-24),max(0,b-24),a))
    if name in ("porous_ceramic_insert", "gypsum_mold"):
        draw = ImageDraw.Draw(image)
        if name == "gypsum_mold":
            # Thick plaster tool, not paper: preserve Create's sturdy-sheet
            # silhouette and add a dropped side wall and a recessed vessel cavity.
            side=tint(reference("create","item/sturdy_sheet"),(117,123,122),(200,204,194))
            top=image
            image=Image.new("RGBA",top.size)
            image.alpha_composite(side,(0,2))
            image.alpha_composite(top)
            draw=ImageDraw.Draw(image)
            draw.polygon(((5,6),(9,4),(12,6),(11,9),(7,11),(4,8)),fill=(240,237,221,255))
            draw.polygon(((6,6),(9,5),(11,6),(10,9),(7,10),(5,8)),fill=(105,116,117,255))
            draw.polygon(((6,7),(9,6),(10,7),(9,9),(7,9)),fill=(161,171,166,255))
            draw.line(((5,8),(7,10),(10,9)),fill=(224,226,209,255))
        else:
            for x,y in ((5,6),(8,5),(11,6),(6,9),(9,8),(10,11)):
                draw.point((x,y),fill=(130,137,130,255))
    path = ASSETS / f"textures/item/{name}.png"
    if name == 'laboratory_filter':
        from generate_equipment_sprites import laboratory
        image = laboratory(False)
    image.save(path)
    write_json(ASSETS / f"models/item/{name}.json",
               {"parent":"minecraft:item/generated","textures":{"layer0":f"cbc_gc:item/{name}"}})


def mineral_resources(name, spec):
    ru,en,low,high,min_y,max_y,count=spec
    for deep in (False,True):
        block=("deepslate_" if deep else "")+name+"_ore"
        image=reference("minecraft","block/deepslate" if deep else "block/stone")
        # Same overlay positions for both backgrounds, with distinct mineral patterns.
        coords={"kaolin":((2,3),(8,2),(11,8),(4,11)),
                "gypsum":((3,2),(10,4),(6,9),(12,12)),
                "diatomite":((2,4),(9,3),(4,10),(11,11))}[name]
        for x,y in coords:
            for dx,dy,t in ((0,0,1.0),(1,0,.8),(-1,1,.4),(0,1,.85),(1,1,.65),(0,2,.25)):
                color=tuple(round(a+(b-a)*t) for a,b in zip(low,high))
                image.putpixel((x+dx,y+dy),color+(255,))
        image.save(ASSETS / f"textures/block/{block}.png")
        write_json(ASSETS / f"models/block/{block}.json",
                   {"parent":"minecraft:block/cube_all","textures":{"all":f"cbc_gc:block/{block}"}})
        write_json(ASSETS / f"models/item/{block}.json",{"parent":f"cbc_gc:block/{block}"})
        write_json(ASSETS / f"blockstates/{block}.json",{"variants":{"":{"model":f"cbc_gc:block/{block}"}}})
        label("block",block,"Залежь "+{"kaolin":"каолина","gypsum":"гипса","diatomite":"диатомита"}[name]+(" в глубинном сланце" if deep else ""),
              ("Deepslate " if deep else "")+en+" Deposit")
        write_json(DATA / f"loot_table/blocks/{block}.json",{
            "type":"minecraft:block","pools":[{"rolls":1,"entries":[{
                "type":"minecraft:alternatives","children":[
                    {"type":"minecraft:item","name":f"cbc_gc:{block}","conditions":[{
                        "condition":"minecraft:match_tool","predicate":{"predicates":{"minecraft:enchantments":[
                            {"enchantments":"minecraft:silk_touch","levels":{"min":1}}]}}}]},
                    {"type":"minecraft:item","name":f"cbc_gc:raw_{name}","functions":[
                        {"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":1,"max":3}},
                        {"function":"minecraft:apply_bonus","enchantment":"minecraft:fortune","formula":"minecraft:ore_drops"},
                        {"function":"minecraft:explosion_decay"}]}]}],
                "conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    write_json(DATA / f"worldgen/configured_feature/{name}_ore.json",{
        "type":"minecraft:ore","config":{"size":7,"discard_chance_on_air_exposure":0.0,"targets":[
            {"target":{"predicate_type":"minecraft:tag_match","tag":f"minecraft:{substrate}_ore_replaceables"},
             "state":{"Name":f"cbc_gc:{prefix}{name}_ore"}}
            for substrate,prefix in (("stone",""),("deepslate","deepslate_"))]}})
    write_json(DATA / f"worldgen/placed_feature/{name}_ore.json",{
        "feature":f"cbc_gc:{name}_ore","placement":[
            {"type":"minecraft:count","count":count},{"type":"minecraft:in_square"},
            {"type":"minecraft:height_range","height":{"type":"minecraft:uniform",
             "min_inclusive":{"absolute":min_y},"max_inclusive":{"absolute":max_y}}},
            {"type":"minecraft:biome"}]})
    write_json(DATA / f"neoforge/biome_modifier/{name}_ore.json",{
        "type":"neoforge:add_features","biomes":"#minecraft:is_overworld",
        "features":f"cbc_gc:{name}_ore","step":"underground_ores"})


def crop_image(name, stage):
    if name=="flax":
        image=tint(reference("minecraft",f"block/wheat_stage{(1,3,5,7)[stage]}"),
                   (28,78,47),(142,187,89))
        if stage==3:
            draw=ImageDraw.Draw(image)
            for x,y in ((2,2),(7,1),(12,3)):
                draw.line((x-1,y,x+1,y),fill=(140,170,235,255))
                draw.line((x,y-1,x,y+1),fill=(123,153,220,255))
                draw.point((x,y),fill=(244,226,150,255))
    elif name=="chamomile":
        source=reference("minecraft","block/oxeye_daisy")
        if stage==3:
            image=source
        else:
            size=(6,9,12)[stage]
            image=Image.new("RGBA",(16,16))
            spr=source.resize((size,size),Image.Resampling.NEAREST)
            image.alpha_composite(spr,((16-size)//2,16-size))
    else:
        # Vanilla fern is the leaf/shading reference; broader succulent blades on that scale.
        image=tint(reference("minecraft","block/fern"),(25,74,55),(123,185,112))
        if stage<3:
            size=(6,9,12)[stage]
            spr=image.resize((size,size),Image.Resampling.NEAREST)
            image=Image.new("RGBA",(16,16));image.alpha_composite(spr,((16-size)//2,16-size))
        else:
            draw=ImageDraw.Draw(image)
            for tip in ((2,8),(4,3),(8,1),(12,4),(14,8)):
                draw.polygon(((7,15),tip,(9,15)),fill=(61,122,80,255))
                draw.line(((8,14),tip),fill=(140,190,126,255))
    return image


def crop_resources(name,spec):
    ru,en,produce,biomes=spec
    label("block",name,ru,en)
    label("item",name+"_seeds",{"flax":"Семена льна","chamomile":"Семена ромашки","aloe":"Семена алоэ"}[name],en+" Seeds")
    for stage in range(4):
        crop_image(name,stage).save(ASSETS / f"textures/block/{name}_stage{stage}.png")
        write_json(ASSETS / f"models/block/{name}_stage{stage}.json",{
            "parent":"minecraft:block/cross","render_type":"minecraft:cutout",
            "textures":{"cross":f"cbc_gc:block/{name}_stage{stage}"}})
    write_json(ASSETS / f"blockstates/{name}.json",{"variants":{
        f"age={age}":{"model":f"cbc_gc:block/{name}_stage{min(3,age//2)}"} for age in range(8)}})
    seed=reference("minecraft","item/wheat_seeds")
    seed=tint(seed,(39,74,47),{"flax":(179,187,116),"chamomile":(227,216,139),"aloe":(133,202,135)}[name])
    seed.save(ASSETS / f"textures/item/{name}_seeds.png")
    write_json(ASSETS / f"models/item/{name}_seeds.json",{
        "parent":"minecraft:item/generated","textures":{"layer0":f"cbc_gc:item/{name}_seeds"}})
    mature={"condition":"minecraft:block_state_property","block":f"cbc_gc:{name}","properties":{"age":"7"}}
    write_json(DATA / f"loot_table/blocks/{name}.json",{"type":"minecraft:block","pools":[
        {"rolls":1,"entries":[{"type":"minecraft:item","name":f"cbc_gc:{name}_seeds"}],
         "conditions":[{"condition":"minecraft:survives_explosion"}]},
        {"rolls":1,"entries":[{"type":"minecraft:item","name":f"cbc_gc:{name}_seeds"}],
         "conditions":[mature,{"condition":"minecraft:survives_explosion"}]},
        {"rolls":1,"entries":[{"type":"minecraft:item","name":f"cbc_gc:{produce}","functions":[
            {"function":"minecraft:set_count","count":{"type":"minecraft:uniform","min":1,"max":3}},
            {"function":"minecraft:explosion_decay"}]}],"conditions":[mature]}]})
    write_json(DATA / f"worldgen/configured_feature/wild_{name}.json",{
        "type":"minecraft:random_patch","config":{"tries":24,"xz_spread":5,"y_spread":3,"feature":{
            "feature":{"type":"minecraft:simple_block","config":{"to_place":{"type":"minecraft:simple_state_provider",
                "state":{"Name":f"cbc_gc:{name}","Properties":{"age":"7"}}}}},
            "placement":[{"type":"minecraft:block_predicate_filter","predicate":{"type":"minecraft:all_of","predicates":[
                {"type":"minecraft:matching_blocks","blocks":["minecraft:air"]},
                {"type":"minecraft:would_survive","state":{"Name":f"cbc_gc:{name}","Properties":{"age":"7"}}}]}}]}}})
    write_json(DATA / f"worldgen/placed_feature/wild_{name}.json",{
        "feature":f"cbc_gc:wild_{name}","placement":[
            {"type":"minecraft:rarity_filter","chance":12},{"type":"minecraft:in_square"},
            {"type":"minecraft:heightmap","heightmap":"WORLD_SURFACE_WG"},{"type":"minecraft:biome"}]})
    write_json(DATA / f"neoforge/biome_modifier/wild_{name}.json",{
        "type":"neoforge:add_features","biomes":biomes,"features":f"cbc_gc:wild_{name}","step":"vegetal_decoration"})


def ingredient(name):
    return {"item": name if ":" in name else "cbc_gc:"+name}


def processing(name,kind,inputs,output,count=1,heat=None):
    data={"type":"create:"+kind,"ingredients":[ingredient(i) if isinstance(i,str) else i for i in inputs],
          "results":[{"id":"cbc_gc:"+output,"count":count}]}
    if kind in ("milling","mixing","compacting","cutting"):
        data["processing_time"]=200
    if heat:
        data["heat_requirement"]=heat
    write_json(DATA / f"recipe/foundation/{name}.json",data)


def recipes():
    water={"type":"neoforge:single","fluid":"minecraft:water","amount":250}
    clean_water={"type":"neoforge:single","fluid":"cbc_gc:distilled_water","amount":250}
    for mineral in MINERALS:
        processing(mineral+"_milling","milling",["raw_"+mineral],mineral+"_powder",2)
    processing("ceramic_paste","mixing",["kaolin_powder","minecraft:clay_ball",water],"ceramic_paste",2)
    processing("unfired_lab_vessel","pressing",["ceramic_paste"],"unfired_lab_vessel")
    processing("ceramic_lab_vessel","mixing",["unfired_lab_vessel"],"ceramic_lab_vessel",heat="heated")
    processing("porous_ceramic_insert","compacting",["ceramic_paste","diatomite_powder"],"porous_ceramic_insert",heat="heated")
    processing("filter_medium","mixing",["diatomite_powder","minecraft:charcoal"],"filter_medium",2)
    processing("gypsum_mold","compacting",["gypsum_powder",water],"gypsum_mold")
    processing("flax_fiber","cutting",["flax_stalk"],"flax_fiber",2)
    processing("linen_fabric","compacting",["flax_fiber"]*4,"linen_fabric")
    processing("filter_cloth","splashing",["linen_fabric"],"filter_cloth")
    processing("filter_paper","compacting",["cellulose","diatomite_powder",water],"filter_paper",2)
    processing("dried_chamomile","mixing",["chamomile_flowers"],"dried_chamomile",heat="heated")
    processing("botanical_concentrate","mixing",["dried_chamomile",water],"botanical_concentrate")
    processing("gel_base","mixing",["aloe_leaf","starch",clean_water],"gel_base",2)
    processing("dressing_blank","cutting",["filter_cloth"],"dressing_blank",2)
    processing("laboratory_filter","compacting",["porous_ceramic_insert","filter_medium","filter_cloth","filter_paper"],"laboratory_filter")
    processing("packaged_botanical_base","mixing",
               ["botanical_concentrate","gel_base","ceramic_lab_vessel","minecraft:paper"],"packaged_botanical_base")
    # A reusable mold: the deployer retains its held tool, rather than deleting it.
    write_json(DATA / "recipe/foundation/molded_lab_vessel.json",{
        "type":"create:deploying","ingredients":[ingredient("ceramic_paste"),ingredient("gypsum_mold")],
        "results":[{"id":"cbc_gc:unfired_lab_vessel","count":2}],"keep_held_item":True})


def tags():
    for tag in ("mineable/pickaxe","needs_stone_tool"):
        path=ROOT / f"src/main/resources/data/minecraft/tags/block/{tag}.json"
        data=json.loads(path.read_text(encoding="utf-8-sig"))
        for mineral in MINERALS:
            for prefix in ("","deepslate_"):
                name=f"cbc_gc:{prefix}{mineral}_ore"
                if name not in data["values"]:
                    data["values"].append(name)
        write_json(path,data)
    for name in CROPS:
        write_json(DATA / f"tags/item/seeds/{name}.json",{"replace":False,"values":[f"cbc_gc:{name}_seeds"]})
    write_json(DATA / "tags/item/textile_materials.json",{"replace":False,"values":[
        "cbc_gc:flax_fiber","cbc_gc:linen_fabric","cbc_gc:filter_cloth"]})
    write_json(DATA / "tags/item/mineral_powders.json",{"replace":False,"values":[
        "cbc_gc:"+name+"_powder" for name in MINERALS]})
    write_json(DATA / "tags/item/botanical_bases.json",{"replace":False,"values":[
        "cbc_gc:botanical_concentrate","cbc_gc:gel_base"]})
    for name in CROPS:
        # Explicit vanilla-compatible block tag, also useful to other harvesters.
        path=ROOT / "src/main/resources/data/minecraft/tags/block/crops.json"
        data=json.loads(path.read_text(encoding="utf-8-sig")) if path.exists() else {"replace":False,"values":[]}
        if f"cbc_gc:{name}" not in data["values"]:
            data["values"].append(f"cbc_gc:{name}")
        write_json(path,data)


def main():
    for name,spec in MINERALS.items():
        mineral_resources(name,spec)
    for name,spec in CROPS.items():
        crop_resources(name,spec)
    for name,(ru,en,namespace,source,low,high) in MATERIALS.items():
        label("item",name,ru,en)
        item_icon(name,namespace,source,low,high)
    recipes()
    tags()
    for index,locale in enumerate(("ru_ru","en_us")):
        path=ASSETS / f"lang/{locale}.json"
        data=json.loads(path.read_text(encoding="utf-8-sig"))
        data.update({key:values[index] for key,values in LABELS.items()})
        path.write_text(json.dumps(data,ensure_ascii=False,indent=4)+"\n",encoding="utf-8")
    print("Generated 6 mineral blocks, 3 crops, 25 material items, 20 Create recipes and worldgen.")


if __name__=="__main__":
    main()
