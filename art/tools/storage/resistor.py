import sys,json; sys.path.insert(0,'/tmp/claude-0/r/gen')
from common import *
ST=(62,70,64); STL=(92,102,94); STD=(38,42,40)
# frame steel plate
im=Img(7)
for y in range(16):
    for x in range(16):
        c=ST
        if x==0 or y==0: c=STL
        elif x==15 or y==15: c=STD
        im.px(x,y,im.jit(c,4))
for (x,y) in ((2,2),(13,2),(2,13),(13,13),(7,2),(7,13)):
    im.px(x,y,(120,128,120)); im.px(x+1,y+1 if y<15 else y,STD)
im.save('resistor_frame')
# top plate with painted louvres
im=Img(8)
for y in range(16):
    for x in range(16):
        c=ST
        if x in (0,) or y==0: c=STL
        elif x==15 or y==15: c=STD
        elif 3<=x<=12 and y in (3,6,9,12): c=(20,22,21)
        elif 3<=x<=12 and y in (4,7,10,13): c=STL
        im.px(x,y,im.jit(c,4))
im.save('resistor_top')
# cage grille (cutout)
im=Img(9)
for y in range(16):
    for x in range(16):
        if y in (0,15) or y in (7,8): c=STL if y in (0,7) else STD
        elif x%2==0: c=(84,92,86) if y%3 else (100,108,100)
        else: continue
        im.px(x,y,im.jit(c,4))
im.save('resistor_cage')
# grid element (cutout)
def grid(name,hot):
    im=Img(10)
    for y in range(3,13):
        for x in range(3,13):
            frame = x in (3,12) or y in (3,12)
            hole=False
            if 4<=x<=11 and y in (4,6,8,10):
                hole = (x<=10) if y in (4,8) else (x>=5)
            if hole: continue
            if hot: c=(214,72,24) if frame else ((255,196,92) if x in range(5,11) else (246,128,40))
            else: c=(70,64,60) if frame else (96,90,84)
            if not hot and not frame and y in (5,7,9,11): c=(86,80,74) if x%3 else (110,74,52)  # rust flecks
            im.px(x,y,im.jit(c,5))
    im.save(name)
grid('resistor_grid',False); grid('resistor_grid_hot',True)
# parts
im=Img(11)
for x in range(13):
    im.px(x,0,im.jit((150,154,156),4)); im.px(x,1,im.jit((100,104,108),4))
    for y in range(2,6): im.px(x,y,im.jit([(244,240,228),(226,222,210),(206,202,190),(176,172,162)][y-2],3))
for y in range(6,14):
    for x in range(6): im.px(x,y,im.jit((234,230,218) if x and y>6 else (248,246,238),3))
    im.px(5,y,(190,186,176))
for x in range(7,11):
    for y in range(6,8): im.px(x,y,im.jit((230,186,84) if y==6 else (180,130,48),5))
for x in range(7,13):
    for y in range(8,10): im.px(x,y,(232,226,204))
for x in range(7,13): im.px(x,9,(34,44,92))
for x in (8,9,11): im.px(x,8,(70,66,60))
for y in (8,9): im.px(7,y,(176,130,52)); im.px(12,y,(176,130,52))
for x in (13,14):
    im.px(x,0,im.jit((150,82,44),4)); im.px(x,1,im.jit((112,58,30),4))
im.save('resistor_parts')

def boxes(hot):
    B=[Box('plinth',(0,0,0),(16,1,16),'frame')]
    for (x,z) in ((0,0),(14,0),(0,14),(14,14)):
        B.append(Box('post',(x,1,z),(x+2,13,z+2),'frame',skip=('down','up')))
    B.append(Box('top_plate',(0,13,0),(16,14,16),'top',faces={d:'frame' for d in ('north','south','east','west','down')}))
    for n,f,t,ds in (('cage_n',(2,1,1),(14,13,1),('north','south')),('cage_s',(2,1,15),(14,13,15),('north','south')),
                     ('cage_w',(1,1,2),(1,13,14),('east','west')),('cage_e',(15,1,2),(15,13,14),('east','west'))):
        B.append(Box(n,f,t,'cage',skip=tuple(d for d in ('north','south','east','west','up','down') if d not in ds)))
    glow={'neoforge_data':{'block_light':15,'sky_light':15}} if hot else None
    for z in (4,6,8,10,12):
        B.append(Box('grid',(3,3,z),(13,13,z+1),'grid',faces={d:{'region':(3,3)} for d in ('east','west','up','down')},extra=glow))
    for y in (5,10):
        B.append(Box('tie_rod',(7.5,y,2.5),(8.5,y+1,13.5),'parts',region=(0,0)))
        for z in (2,13):
            B.append(Box('rod_insulator',(7,y-0.5,z),(9,y+1.5,z+1),'parts',region=(13,0)))
    B.append(Box('terminal_strip',(3,14,6),(13,15,10),'parts',region=(0,2),skip=('down',)))
    for x in (4,10):
        B.append(Box('terminal',(x,15,7),(x+2,16,9),'parts',region=(7,6),skip=('down',)))
    B.append(Box('nameplate',(5,2,0.5),(11,4,1),'parts',region=(7,8),faces={'up':{'uv':[7,6,13,6.5]},'down':{'uv':[7,6,13,6.5]},'east':{'uv':[7,6,7.5,8]},'west':{'uv':[7,6,7.5,8]}},skip=('south',)))
    return B
T={'frame':'resistor_frame','top':'resistor_top','cage':'resistor_cage','grid':'resistor_grid','parts':'resistor_parts'}
build('resistor_bank',boxes(False),T,'resistor_frame','minecraft:cutout')
build('resistor_bank_hot',boxes(True),{**T,'grid':'resistor_grid_hot'},'resistor_frame','minecraft:cutout')
