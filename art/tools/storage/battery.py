import sys; sys.path.insert(0,'/tmp/claude-0/r/gen')
from common import *
OAK=(168,128,76); OAKD=(118,86,48); OAKL=(196,156,98); SEAM=(78,56,32)
# --- crate planks
im=Img(3)
for y in range(16):
    for x in range(16):
        c=OAK
        if y%4==3: c=SEAM
        elif y%4==0: c=OAKL
        im.px(x,y,im.jit(c,7))
    if y%4 in (1,2):
        for x in range(16):
            if im.r.random()<0.18: im.px(x,y,im.jit(OAKD,6))
for y in (1,5,9,13):
    for x in (1,14): im.px(x,y,(60,58,56))
im.save('battery_crate')
# --- trim atlas
im=Img(4)
for x in range(12):
    im.px(x,0,im.jit(OAKL,6)); im.px(x,1,im.jit(OAKD if x%5==2 else OAK,6)); im.px(x,2,im.jit(OAKD,5))
im.px(0,0,(60,58,56)); im.px(11,0,(60,58,56))
for y in range(2,14):
    im.px(14,y,im.jit(OAKL if y%5 else OAK,6)); im.px(15,y,im.jit(OAKD,6))
for p in ((12,0),(13,0),(12,1),(13,1)): im.px(*p,im.jit((140,104,60),6))
im.px(13,1,(100,72,40))
im.save('battery_trim')
# --- cell atlas
im=Img(5)
GL=(170,205,180); LIQ=(82,112,96); BR=(108,62,40); GR=(92,96,100)
for y in range(11):
    for x in range(5):
        if x in (0,4): c=sh(GL,0.95 if x==0 else 0.75)
        elif y==0: c=GL
        elif y==1: c=(70,62,54)
        elif y==2: c=(150,180,165)
        elif y==10: c=(64,80,70)
        else: c=[BR,GR,BR][x-1]; c=tuple(int(a*0.55+b*0.45) for a,b in zip(c,LIQ))
        im.px(x,y,im.jit(c,5))
for y in range(3,10): im.px(0,y,(200,228,210)) if y in (3,4) else None
for y in range(5):
    for x in range(5,10):
        c=(36,32,30) if 0<x-5<4 and 0<y<4 else (60,72,64)
        im.px(x,y,im.jit(c,4))
for x in range(10,16):
    for y in range(2): im.px(x,y,im.jit((112,116,124) if y==0 else (92,96,104),5))
for x in range(10,16):
    for y in range(2,6): im.px(x,y,im.jit([(236,196,96),(214,166,66),(186,136,50),(150,104,40)][y-2],5))
im.px(10,6,(190,40,30)); im.px(14,6,(30,30,30))
im.save('battery_cell')

B=[]
B.append(Box('base',(0,0,0),(16,2,16),'crate'))
for (x,z) in ((0,0),(14,0),(0,14),(14,14)):
    B.append(Box('post',(x,2,z),(x+2,14,z+2),'trim',region=(14,2),faces={'up':{'region':(12,0)}},skip=('down',)))
for y in (4,10):
    B.append(Box('slat_n',(2,y,0),(14,y+2,1),'trim',region=(0,0),faces={'up':{'region':(0,2)},'down':{'region':(0,2)}},skip=('east','west')))
    B.append(Box('slat_s',(2,y,15),(14,y+2,16),'trim',region=(0,0),faces={'up':{'region':(0,2)},'down':{'region':(0,2)}},skip=('east','west')))
    B.append(Box('slat_w',(0,y,2),(1,y+2,14),'trim',region=(0,0),faces={'up':{'region':(0,2)},'down':{'region':(0,2)}},skip=('north','south')))
    B.append(Box('slat_e',(15,y,2),(16,y+2,14),'trim',region=(0,0),faces={'up':{'region':(0,2)},'down':{'region':(0,2)}},skip=('north','south')))
B.append(Box('rim_n',(0,14,0),(16,15,2),'crate'))
B.append(Box('rim_s',(0,14,14),(16,15,16),'crate'))
B.append(Box('rim_w',(0,14,2),(2,15,14),'crate',skip=('north','south')))
B.append(Box('rim_e',(14,14,2),(16,15,14),'crate',skip=('north','south')))
for x in (2.5,8.5):
    for z in (2.5,8.5):
        B.append(Box('cell_jar',(x,2,z),(x+5,13,z+5),'cell',region=(0,0),faces={'up':{'region':(5,0)}},skip=('down',)))
lead=dict(region=(10,0))
for f,t in (((4.5,13,6),(5.5,14,7)),((4.5,13,9),(5.5,14,10)),((6,13,11),(7,14,12)),((9,13,11),(10,14,12)),((10.5,13,9),(11.5,14,10)),((10.5,13,6),(11.5,14,7))):
    B.append(Box('lead_post',f,t,'cell',skip=('down',),**lead))
for f,t in (((4.5,14,6),(5.5,14.5,10)),((6,14,11),(10,14.5,12)),((10.5,14,6),(11.5,14.5,10))):
    B.append(Box('lead_strap',f,t,'cell',**lead))
for x,cap in ((4,(10,6)),(10,(14,6))):
    B.append(Box('terminal',(x,13,3.5),(x+2,15,5.5),'cell',region=(10,2),skip=('down',)))
    B.append(Box('terminal_cap',(x+0.5,15,4),(x+1.5,16,5),'cell',region=(10,2),faces={'up':{'region':cap}},skip=('down',)))
build('lead_acid_battery',B,{'crate':'battery_crate','trim':'battery_trim','cell':'battery_cell'},'battery_crate')
