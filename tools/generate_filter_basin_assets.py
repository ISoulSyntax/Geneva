"""Use the project's aluminium basin and Create fan/shaft references, not a press."""
import json
from PIL import Image
from generate_base_material_assets import ROOT,ASSETS,reference,tint,write_json


def cube(start,end,texture):
    return {"from":start,"to":end,"faces":{face:{"texture":"#"+texture,"uv":[0,0,16,16]}
            for face in ("north","south","east","west","up","down")}}


def main():
    from generate_equipment_sprites import laboratory
    body=json.loads((ASSETS/"models/block/aluminum_basin/block.json").read_text())
    body["credit"]="Project aluminium basin; uninterrupted inner wall, rear-only shaft face."
    write_json(ASSETS/"models/block/filter_basin/block.json",body)
    rotor={"credit":"Four solid horizontal blades on the Create fan pixel scale.",
           "textures":{"metal":"cbc_gc:block/aluminum_mixer_head"},"elements":[
               cube([6,2,6],[10,4,10],"metal"),
               cube([3,2.5,6.5],[6,3.5,9.5],"metal"),
               cube([10,2.5,6.5],[13,3.5,9.5],"metal"),
               cube([6.5,2.5,3],[9.5,3.5,6],"metal"),
               cube([6.5,2.5,10],[9.5,3.5,13],"metal")]}
    write_json(ASSETS/"models/block/filter_basin/rotor.json",rotor)
    write_json(ASSETS/"models/block/filter_basin/shaft.json",{
        "textures":{"shaft":"create:block/axis_top"},"elements":[{
            "from":[6,6,16.01],"to":[10,10,16.01],
            "faces":{"south":{"texture":"#shaft","uv":[0,0,16,16]}}
        }]})
    item=json.loads(json.dumps(body))
    item["elements"]+=rotor["elements"]
    item["textures"].update(rotor["textures"])
    write_json(ASSETS/"models/block/filter_basin/item.json",item)
    write_json(ASSETS/"models/item/filter_basin.json",{"parent":"cbc_gc:block/filter_basin/item"})
    write_json(ASSETS/"blockstates/filter_basin.json",{"variants":{
        "facing="+face:{"model":"cbc_gc:block/filter_basin/block",**({"y":rotation} if rotation else {})}
        for face,rotation in (("north",0),("east",90),("south",180),("west",270))}})
    for kind,source in (("still","water_still"),("flow","water_flow")):
        image=tint(reference("minecraft","block/"+source),(45,108,165),(167,221,242))
        image.save(ASSETS/f"textures/block/filtered_water_{kind}.png")
        write_json(ASSETS/f"textures/block/filtered_water_{kind}.png.mcmeta",{"animation":{"frametime":2}})
    write_json(ASSETS/"blockstates/filtered_water.json",{"variants":{"":{"model":"cbc_gc:block/filtered_water"}}})
    write_json(ASSETS/"models/block/filtered_water.json",{"textures":{"particle":"cbc_gc:block/filtered_water_still"}})
    reference("minecraft","item/water_bucket").save(ASSETS/"textures/item/filtered_water_bucket.png")
    write_json(ASSETS/"models/item/filtered_water_bucket.json",{
        "parent":"minecraft:item/generated","textures":{"layer0":"cbc_gc:item/filtered_water_bucket"}})
    icons={
        "filtered_botanical_base":tint(reference("create","item/dough"),(55,102,72),(197,223,160)),
        "spent_laboratory_filter":laboratory(True),
    }
    bottle=reference("minecraft","item/glass_bottle")
    water=tint(reference("minecraft","item/potion_overlay"),(63,132,180),(179,225,249))
    water.alpha_composite(bottle)
    icons["filtered_water_bottle"]=water
    for name,image in icons.items():
        image.save(ASSETS/f"textures/item/{name}.png")
        write_json(ASSETS/f"models/item/{name}.json",
                   {"parent":"minecraft:item/generated","textures":{"layer0":"cbc_gc:item/"+name}})
    translations={
        "block.cbc_gc.filter_basin":("Алюминиевая чаша-фильтр","Aluminium Filter Basin"),
        "fluid_type.cbc_gc.filtered_water":("Фильтрованная вода","Filtered Water"),
        "block.cbc_gc.filtered_water":("Фильтрованная вода","Filtered Water"),
        "item.cbc_gc.filtered_water_bucket":("Ведро фильтрованной воды","Filtered Water Bucket"),
        "item.cbc_gc.filtered_water_bottle":("Бутылка фильтрованной воды","Filtered Water Bottle"),
        "item.cbc_gc.filtered_botanical_base":("Отфильтрованная растительная основа","Filtered Botanical Base"),
        "item.cbc_gc.spent_laboratory_filter":("Отработанный лабораторный фильтр","Spent Laboratory Filter"),
        "cbc_gc.recipe.filtering":("Фильтрация","Filtration"),
        "tooltip.cbc_gc.filtration_base":(
            "Производственная основа. Фильтрация не означает дистилляцию или стерильность. Не лекарство.",
            "Production base. Filtration is not distillation or sterilisation. Not a medicine."),
    }
    for index,locale in enumerate(("ru_ru","en_us")):
        path=ASSETS/f"lang/{locale}.json"
        data=json.loads(path.read_text(encoding="utf-8-sig"))
        data.update({key:values[index] for key,values in translations.items()})
        path.write_text(json.dumps(data,ensure_ascii=False,indent=4)+"\n",encoding="utf-8")
    print("Generated single-block filter basin/impeller and full filtered-water asset set.")


if __name__=="__main__":
    main()
