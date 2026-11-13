import json, base64, uuid, os, io, random
from PIL import Image
REPO='/home/user/create-voltaic'
TEX=f'{REPO}/mod/src/main/resources/assets/voltaic/textures/block'
MOD=f'{REPO}/mod/src/main/resources/assets/voltaic/models/block'
os.makedirs(TEX,exist_ok=True); os.makedirs(MOD,exist_ok=True)

def auto_uv(d,f,t):
    x1,y1,z1=f; x2,y2,z2=t
    return {'north':[16-x2,16-y2,16-x1,16-y1],'south':[x1,16-y2,x2,16-y1],
            'east':[16-z2,16-y2,16-z1,16-y1],'west':[z1,16-y2,z2,16-y1],
            'up':[x1,z1,x2,z2],'down':[x1,16-z2,x2,16-z1]}[d]
def size(d,f,t):
    w={'north':(0,1),'south':(0,1),'east':(2,1),'west':(2,1),'up':(0,2),'down':(0,2)}[d]
    return t[w[0]]-f[w[0]], t[w[1]]-f[w[1]]
def onbound(d,f,t):
    return {'north':f[2]==0,'south':t[2]==16,'west':f[0]==0,'east':t[0]==16,'down':f[1]==0,'up':t[1]==16}[d]

class Box:
    def __init__(s,name,f,t,tex,faces=None,skip=(),region=None,extra=None):
        s.name,s.f,s.t,s.tex=name,list(f),list(t),tex
        s.faces=faces or {}; s.skip=skip; s.region=region; s.extra=extra
    def face(s,d):
        o=s.faces.get(d,{})
        if isinstance(o,str): o={'texture':o}
        tex=o.get('texture',s.tex)
        if 'uv' in o: uv=o['uv']
        elif 'region' in o or s.region:
            ox,oy=(o.get('region') or s.region)
            w,h=size(d,s.f,s.t); uv=[ox,oy,ox+w,oy+h]
        else: uv=auto_uv(d,s.f,s.t)
        r={'uv':[round(v,3) for v in uv],'texture':'#'+tex}
        if onbound(d,s.f,s.t): r['cullface']=d
        return r

def build(name,boxes,textures,particle,render_type=None):
    els=[]
    for b in boxes:
        e={'name':b.name,'from':b.f,'to':b.t,'faces':{d:b.face(d) for d in ['north','east','south','west','up','down'] if d not in b.skip}}
        if b.extra: e.update(b.extra)
        els.append(e)
    m={'parent':'minecraft:block/block'}
    if render_type: m['render_type']=render_type
    m['textures']={'particle':'voltaic:block/'+particle, **{k:'voltaic:block/'+v for k,v in textures.items()}}
    m['elements']=els
    with open(f'{MOD}/{name}.json','w') as fh: json.dump(m,fh,indent=1)
    # bbmodel
    texlist=list(textures.items()); idx={k:i for i,(k,_) in enumerate(texlist)}
    bels=[]
    for e in els:
        u=str(uuid.uuid4())
        bels.append({'name':e['name'],'box_uv':False,'rescale':False,'locked':False,'render_order':'default','allow_mirror_modeling':True,
          'from':e['from'],'to':e['to'],'autouv':0,'color':0,'origin':[8,8,8],'uv_offset':[0,0],
          'faces':{d:{'uv':fc['uv'],'texture':idx[fc['texture'][1:]],**({'cullface':fc['cullface']} if 'cullface' in fc else {})} for d,fc in e['faces'].items()},
          'type':'cube','uuid':u})
    btex=[]
    for k,v in texlist:
        p=f'{TEX}/{v}.png'
        btex.append({'path':p,'name':v+'.png','folder':'block','namespace':'voltaic','id':k,'width':16,'height':16,'uv_width':16,'uv_height':16,
          'particle':v==particle,'render_mode':'default','render_sides':'auto','frame_time':1,'visible':True,'internal':True,'saved':True,
          'uuid':str(uuid.uuid4()),'source':'data:image/png;base64,'+base64.b64encode(open(p,'rb').read()).decode()})
    bb={'meta':{'format_version':'4.10','model_format':'java_block','box_uv':False},'name':name,'parent':'block/block',
        'ambientocclusion':True,'front_gui_light':False,'visible_box':[1,1,0],
        'resolution':{'width':16,'height':16},'elements':bels,'outliner':[b['uuid'] for b in bels],'textures':btex}
    with open(f'{REPO}/art/{name}.bbmodel','w') as fh: json.dump(bb,fh)
    print('wrote',name,len(els),'elements')

class Img:
    def __init__(s,seed=1): s.im=Image.new('RGBA',(16,16),(0,0,0,0)); s.r=random.Random(seed)
    def px(s,x,y,c):
        if 0<=x<16 and 0<=y<16: s.im.putpixel((x,y),tuple(c)+((255,) if len(c)==3 else ()))
    def rect(s,x1,y1,x2,y2,c):
        for y in range(y1,y2):
            for x in range(x1,x2): s.px(x,y,c)
    def get(s,x,y): return s.im.getpixel((x,y))
    def jit(s,c,a=8): return tuple(max(0,min(255,v+s.r.randint(-a,a))) for v in c[:3])
    def save(s,n): s.im.save(f'{TEX}/{n}.png')
def sh(c,k): return tuple(max(0,min(255,int(v*k))) for v in c[:3])
