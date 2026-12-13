"""Props on the shared lab table, in half-units. Pivots match CbcGcLabRenderer."""
from generate_station_atlas import station


def microscope(b):
    fixed=[b(12,8,10,26,10,24,"teal"),b(17,10,20,21,28,24,"iron"),
           b(17,28,20,21,29,24,"brass"),b(21,18,20,24,22,23,"dark"),
           b(24,17,17,26,24,24,"brass",east="dial"),
           b(16,10,12,22,12,18,"brass",up="blue"),
           b(14,12,10,24,14,20,"dark"),b(16,14,13,22,15,17,"glass"),
           b(1,8,12,11,10,23,"iron"),b(2,10,13,10,11,21,"brass"),
           b(3,11,14,9,17,20,"fluid_jade",up="glass",down="glass"),
           b(4,17,15,8,18,19,"glass"),b(5,18,16,7,21,18,"glass"),
           b(4,21,15,8,22,19,"brass"),b(27,8,10,31,13,14,"fluid_red",up="glass"),
           b(28,13,11,30,15,13,"glass"),b(27,15,10,31,16,14,"brass")]
    focus=[b(16,21,12,22,27,18,"teal"),b(17,19,13,21,21,17,"brass"),
           b(18,18,14,20,19,16,"dark",down="blue"),b(18,22,18,20,25,20,"brass")]
    for y,Y,r,mat in [(27,31,2,"brass"),(31,33,3,"dark")]:
        eye=b(19-r,y,15-r,19+r,Y,15+r,mat,up="blue" if mat=="dark" else mat)
        eye["rotation"]={"axis":"x","angle":-22.5,"origin":[9.5,13.5,7.5]}
        focus.append(eye)
    return fixed,focus


def centrifuge(b):
    fixed=[b(4,8,11,28,14,24,"aluminum"),b(6,14,12,26,16,24,"dark",up="aluminum"),
           b(10,16,13,22,20,23,"aluminum",north="carriage"),b(12,13,9,19,20,11,"brass",north="dial"),
           b(2,8,18,4,16,22,"brass"),b(28,8,18,30,16,22,"brass")]
    rotor=[b(13,20,15,19,27,21,"brass",up="red"),b(6,24,16,13,26,20,"dark"),
           b(19,24,16,26,26,20,"dark"),b(14,24,8,18,26,15,"dark"),b(14,24,21,18,26,28,"dark")]
    for x,z,hue in [(8,18,"red"),(24,18,"amber"),(16,10,"amber"),(16,26,"red")]:
        rotor.extend([b(x-2,26,z-2,x+2,30,z+2,"fluid_"+hue,up="glass",down="glass"),
                      b(x-2,30,z-2,x+2,32,z+2,"aluminum")])
    return fixed,rotor


def comparator(b):
    fixed=[b(1,8,12,5,28,22,"iron"),b(27,8,12,31,28,22,"iron"),
           b(1,28,11,31,31,23,"brass",north="carriage",up="back"),
           b(5,24,18,27,26,20,"steel"),b(5,8,10,27,11,22,"dark"),
           b(2,12,11,4,24,12,"brass"),b(28,12,11,30,24,12,"brass")]
    for x,hue in [(6,"blue"),(17,"jade")]:
        fixed.extend([b(x,11,12,x+9,17,20,"fluid_"+hue,up="glass",down="glass"),
                      b(x,17,12,x+9,18,20,"brass",up="glass")])
    head=[b(6,21,10,13,28,18,"teal",north="dial"),b(7,20,12,12,21,17,"brass"),
          b(8,19,13,11,20,16,"blue")]
    return fixed,head


def press(b):
    fixed=[b(10,8,10,22,10,22,"dark"),b(12,10,12,20,11,20,"brass",up="iron"),
           b(14,11,14,18,15,18,"glass"),b(15,15,15,17,16,17,"amber"),
           b(12,20,22,20,28,24,"iron"),b(11,26,11,21,31,22,"teal",up="back"),
           b(12,25,10,19,32,11,"brass",north="dial"),
           b(2,22,16,4,30,18,"copper"),b(4,27,16,11,30,18,"brass"),
           b(28,22,16,30,30,18,"copper"),b(21,27,16,28,30,18,"brass")]
    for x,hue in [(5,"amber"),(27,"jade")]:
        fixed.extend([b(x-4,8,13,x+4,11,21,"brass"),b(x-3,11,14,x+3,21,20,"fluid_"+hue,
                      up="glass",down="glass"),b(x-4,21,13,x+4,22,21,"steel")])
    return fixed,[b(14,22,14,18,30,18,"steel"),b(13,20,13,19,22,19,"brass",down="dark")]


def machinery():
    station()
    station("medical_analyzer","teal",4,microscope)
    station("blood_analyzer","red",4,centrifuge)
    station("molecular_analyzer","blue",5,comparator)
    station("immune_station","jade",5,press)


if __name__=="__main__":
    machinery()
