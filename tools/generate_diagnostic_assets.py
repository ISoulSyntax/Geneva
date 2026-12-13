"""Original laboratory props, moving partials and 16px inventory art. No edits to test_tube."""
from PIL import Image, ImageDraw
from generate_base_material_assets import ASSETS, reference, write_json
from generate_bio_workbench_assets import biohazard
from generate_pharma_assets import sprite
from lab_apparatus import machinery


def panels():
    """Pixel bevels, corner fasteners and enamel, sized in Minecraft GUI units."""
    out=ASSETS/"textures/gui"
    for kind,w,h in [("console",236,116),("tray",176,100),("clipboard",280,220),("matrix",292,136)]:
        im=Image.new("RGBA",(w,h))
        d=ImageDraw.Draw(im)
        def frame(k,base,light,dark):
            x,y=w-1-k,h-1-k
            d.rectangle((k+1,k,x-1,y),base)
            d.rectangle((k,k+1,x,y-1),base)
            d.line([(k,y-2),(k,k+1),(k+1,k),(x-2,k)],fill=light)
            d.line([(k+1,y),(x-1,y),(x,y-1),(x,k+1)],fill=dark)
        frame(0,"#282331","#282331","#211926")
        frame(1,"#685448","#dfaf66","#644339")
        frame(2,"#936344","#ffe097","#593a33")
        frame(4,"#bf8847","#573937","#ffe199")
        frame(5,"#23212b","#24212b","#322332")
        if kind=="tray":
            frame(6,"#c5bfba","#f9f4e3","#716567")
        elif kind=="clipboard":
            frame(6,"#965638","#df9258","#4f342c")
            for i in [3,2,1,0]:
                d.rectangle((12+i,10+i,w-16+i,h-15+i),"#f3e5bc","#805c41")
            d.rectangle((15,13,w-19,34),"#3b776d")
            for y in range(44,h-18,13):d.line((18,y,w-22,y),"#decfae")
            d.line((27,36,27,h-18),"#d69f82")
        elif kind=="matrix":
            frame(6,"#52525b","#81818d","#37303e")
            d.rectangle((7,7,w-8,21),"#335b59","#253538")
            d.line((7,7,w-8,7),"#61a393")
            d.rectangle((9,24,116,128),"#302e3a","#25202d")
            d.rectangle((120,24,282,128),"#302e3a","#25202d")
            d.rectangle((123,46,279,69),"#202934","#546061")
            d.rectangle((123,108,190,124),"#282536","#211d29")
        else:
            frame(6,"#52525b","#81818d","#37303e")
            d.rectangle((7,7,w-8,21),"#335b59")
            d.line((7,7,w-8,7),"#61a393")
            d.line((7,21,w-8,21),"#22212b")
            d.rectangle((9,24,w-10,63),"#302e3a","#25202d")
            d.line((10,64,w-11,64),"#7e757c")
            d.rectangle((10,67,w-11,82),"#282536","#211d29")
            d.line((11,82,w-12,82),"#817680")
            d.rectangle((11,87,56,106),"#34313a","#27222a")
            d.rectangle((w-57,87,w-12,106),"#34313a","#27222a")
        for x in (4,w-5):
            for y in (4,h-5):
                d.rectangle((x-2,y-2,x+2,y+2),"#342832")
                d.rectangle((x-1,y-1,x+1,y+1),"#ddaf60")
                d.line((x-1,y-1,x+1,y-1),"#fff0bb")
                d.line((x,y,x+1,y),"#865332")
        im.save(out/f"lab_{kind}.png")


def thermometer():
    # Create whisk-like steel bevels, brass cap, enamel scale and glass capillary.
    rows = [
        "............##..",
        "...........#Yya.",
        "..........#saya#",
        ".........#WWsa#.",
        "........#bwiw#..",
        ".......#Wwiw#...",
        "......#bWRs#....",
        ".....#WwRs#.....",
        "....#bWRs#......",
        "...#WwRs#.......",
        "..#bWRs#........",
        ".#wwRs#.........",
        ".#sRs#..........",
        "#rPR#...........",
        "#Rrr#...........",
        ".##............."]
    sprite("thermometer", rows, {"r":"89263b","R":"ef3c41","P":"ff9180","i":"75b7c9"})
    sprite("empty_thermometer", rows, {"r":"698599","R":"a7cdd7","P":"faffff","i":"a7cdd7"})


def journal():
    # Vanilla's closed book, bound in the teal leather used on the clipboard panel.
    book=reference("minecraft","item/book")
    colors={"654b17":"28726b","543e13":"215954","522e10":"418e80",
            "44250a":"164147","312104":"14252d","161005":"211923",
            "d6d6d6":"fffae1","b7b7b7":"e6d9ba","999999":"ba9d7c","5b5b5b":"756054"}
    palette={bytes.fromhex(k):bytes.fromhex(v) for k,v in colors.items()}
    for y in range(16):
        for x in range(16):
            r,g,b,a=book.getpixel((x,y))
            if a:book.putpixel((x,y),(*palette[bytes((r,g,b))],a))
    draw=ImageDraw.Draw(book)
    for x,y in [(2,5),(9,2)]:
        draw.line((x,y,x+1,y+1),"#ffdb85")
        draw.point((x+1,y+2),"#ab673a")
    draw.line((6,6,10,6),"#164147")
    draw.line((8,3,8,7),"#164147")
    draw.line((6,5,10,5),"#fff0c6")
    draw.line((8,3,8,6),"#fff0c6")
    draw.line((10,9,10,12),"#913635")
    draw.line((11,9,11,11),"#ef5843")
    book.save(ASSETS/"textures/item/lab_journal.png")
    # Only the tab's display stack carries this override; no extra registered item.
    badge=Image.new("RGBA",(16,16))
    draw=ImageDraw.Draw(badge)
    draw.rounded_rectangle((0,0,15,15),radius=3,fill="#30232b")
    draw.rounded_rectangle((1,1,14,14),radius=2,fill="#bc7229")
    draw.rounded_rectangle((1,1,13,13),radius=2,fill="#ffda32")
    draw.line((3,1,12,1),"#fff5a4")
    biohazard(draw,1,2)
    badge.save(ASSETS/"textures/item/biohazard_tab.png")
    for name in ("lab_journal","biohazard_tab"):
        model={"parent":"minecraft:item/generated","textures":{"layer0":"cbc_gc:item/"+name}}
        if name=="lab_journal":
            model["overrides"]=[{"predicate":{"custom_model_data":1},"model":"cbc_gc:item/biohazard_tab"}]
        write_json(ASSETS/f"models/item/{name}.json",model)


def instruments():
    extra = {"r":"902d40", "R":"ed5355", "P":"ff9c86", "n":"2b4959", "B":"3986b2", "i":"95d9eb"}
    for name,palette,symbol in [
            ("serum",("984822","ee992f","ffdb72"),["wwppww","wppppw","wwppww"]),
            ("vaccine",("1b6370","1db494","86ffbd"),["wpwwpw","wwppww","wwppww"])]:
        sprite(name+"_ampoule",["......####","......#YL#","......#lp#","......bWs#",
                "......bws#",".....bWwss#","....#Wwwssm#","....#wLLllp#"]+
                ["....#s"+row+"b#" for row in symbol]+["....#wLlllp#","....#slllpp#",
                "....#mssmmb#",".....######"],dict(zip("plL",palette)))
    thermometer()
    sprite("thermometer_shards", [
        "...........nn", "..........nWn", "...n.....niwn", "...nin...nmn", "...nWn...n",
        "...nsmn.....nn", ".nn.nn.....nWsn", "nWin..rr..nnnn", ".nnn.rPRr",
        "....rrRr...rsn", "..nsnrr..nWmn", ".nnn......nn"],extra)
    sprite("reflex_hammer", [
        "..........rr", ".........rPRr", "........rPRRRr", ".......#yRPRRrr", "......#sYyRrrr",
        ".....#bswy#rr", ".....#mbs#.#", "......#sn", ".....#wm#", "....#wm#",
        "...#sy#", "..#ty#", ".#gg#", "#tG#", ".##"],extra)
    sprite("stethoscope", [
        "..##....##", ".#sy#..#ys#", ".#w#....#s#", ".#s#....#s#", ".#wn....ns#",
        "..#sn..ns#..nn", "...#tggt#..nyYn", "....#gt#..nyWisn", ".....#t#..ngssbn",
        ".....#g#...nbbn", ".....#g#....ntn", ".....#gg#..ngtn", "......#tgggt#",
        ".......#####"],extra)
    sprite("safe_reference", [
        "......####", ".....#yYYy#", ".....#aaay#", "......nWin", ".....nWwwin",
        "....nWiBBiin", "....nWBigBBn", "....nwswwwsn", "....nWwttwsn", "....niwwwssn",
        "....niGBBBbn", "....nnBBbbnn", ".....nnnnnn"],extra)
    sprite("medical_card", [
        "............##", ".........###yn#", "......###YYayn#", "...###yyayytn#", "..#YaytGgtwsn#",
        ".#yttgGwwwwsn#", ".#ggwwwwrwwsn#", ".#swwwRrRrwmn#", ".#swwwwRwwmn#",
        ".#swwbwwwmn#", ".#smwwwmn#", ".#swwmn#", "..#mn#", "...#"],extra)
    journal()
    sprite("organic_concentrate", [
        ".........###", "........#HLh#", ".....###HLLhh#", "....#HLHHhhod#", "...#HLLHhohd#",
        "...#LHhohHhd###", "..#HhohHLHhHHoh#", ".#LHoHHLhhohhd#", ".#hHHhoohHhhd#",
        "..#hhohHHohd#", ".#hooddohdd#", "..##dddd##", "....####"],
        {"L":"e7ed83","H":"afc54d","h":"769139","o":"726339","d":"45392d"})


def rapid_test():
    extra={"R":"ed5355","n":"2b4959"}
    overrides=[]
    for i,stage in enumerate(("", "_ready", "_negative", "_positive")):
        name="rapid_test"+stage
        cap="tggGt" if i else "bmsmb"
        stripe="nWRWn" if i>=2 else "nWWWn"
        sprite(name, [".....nnnnn", "....n"+cap+"n", "....nwwwwsn", "....nwmmmwn",
                      "....nw"+stripe[1:-1]+"sn","....nwwwwsn",
                      "....nw"+("WRW" if i==3 else "WWW")+"sn","....nwmmswn","....nwwwwsn",
                      "....nwsbssn","....nwmnmsn","....nsmmmsn","....nmsmsmn",".....nnnnn"],extra)
        if i:
            overrides.append({"predicate":{"cbc_gc:assay":i},"model":"cbc_gc:item/"+name})
    write_json(ASSETS/"models/item/rapid_test.json",{"parent":"minecraft:item/generated",
               "textures":{"layer0":"cbc_gc:item/rapid_test"},"overrides":overrides})


def kits():
    for rank,(tier,metal) in enumerate([("basic",("49434a","837773","bdb1a4","ece6cb")),
                                       ("purified",("274860","507b9a","91bad4","d3f6f7")),
                                       ("precision",("80462d","c57939","f6ba52","fff5a2"))]):
        for kind,hue in [("amino_acid",("94392b","e67537","ffd581")),
                         ("nucleotide",("315287","28a8b8","97fcdf"))]:
            # Two distinct holders: stoppered bottles and a comb of long cartridges.
            rows = ["..###.###.###", ".#mWm#mWm#mWm#", ".#nwn#nwn#nwn#", ".#WGg#WGg#WGg#",
                    ".#wgt#wgt#wgt#", ".#gtt#gtt#gtt#"] if kind=="nucleotide" else [
                    "...###....###","..#sWs#..#sWs#", "...nwn....nwn", "..nWWsn..nWWsn",
                    ".nWGggtnnWGggtn",".nwgggtnnwgggtn"]
            marks=("bbWbb","bWbWb","WbWbW")[rank]
            sprite(tier+"_"+kind+"_kit",rows+["#YYYYYYYYYYYYYy#","#aayaaaaaaaayaa#",
                    "#abbb"+marks+"bbbba#","#ygttggttggttgy#","#aYyyyyyyyyyyya#",".##############"],
                    {"n":"2b4959",**dict(zip("bayY",metal)),**dict(zip("tgG",hue))})


if __name__=="__main__":
    panels()
    instruments()
    rapid_test()
    kits()
    machinery()
