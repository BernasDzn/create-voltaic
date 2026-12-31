"""Writes the challenges' words into the language file, and their advancements: python3 tools/challenges/texts.py"""
import json,re
import os
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)),"..",".."))
p='mod/src/main/resources/assets/voltaic/lang/en_us.json'
C=[
("light","Light a lamp","Get a lamp of yours to shine.",["A source gives 10 V or more","Current runs through a lamp","The lamp is bright"]),
("switch","Put a switch on it","Turn a lamp off and on again.",["A lamp is lit through a knife switch","Switch open: the lamp is dark","Closed again: it is back"]),
("both","Two lamps, one out","Lose one lamp and keep the other.",["Two lamps are lit together","One goes out or is taken away, the other stays lit"]),
("measure","Read it yourself","Clip a multimeter's leads on, twice.",["Black on a lamp's −, red on its +: near its rated volts","A lead on each end of one wire that carries current"]),
("fuse","Blow a fuse","Let a short circuit do no harm.",["A lamp is lit through a fuse","That fuse has blown","It has a new cartridge, and the lamp is lit"]),
("motor","Send work down a wire","Drive a machine with a motor.",["An electric motor turns at 32 RPM or more","It drives a machine","Its power comes from 16 blocks away or more"]),
("store","Light without wind","Keep a lamp lit while the generator stands still.",["A generator charges a battery","The generator stands still and draws nothing","The battery alone keeps a lamp lit"]),
("sun","Catch the sun","Charge a battery with nothing but daylight.",["Solar panels give 100 W or more","A battery takes their current","No generator helps"]),
("steady","Hold the volts","Change the load, and not the voltage.",["A generator's load has changed by 5 A or more","Its volts came to rest within 4 % each time"]),
("far","Power from far away","Bring 1 kW across the map without losing it in the wire.",["Something runs 96 blocks or more from its source","1 kW arrives out there","The wires keep 5 % or less"]),
("critical","A power station of your own","Run a generator on a reactor, and the reactor on that generator.",["A reactor makes 100 kW of heat","A generator gives 2 kW or more","Its rod drives hold on a generator's current"]),
("board","Light up a board","Make a circuit board, and give it its supply.",["A board has its supply","A light on it shines"]),
("blink","Make it blink","Build a light that flashes with nobody near.",["It flashes five times by itself","The flashes keep time"]),
("stairs","Two switches, one light","Have either of two switches turn a light over.",["Two switches and a light in one circuit","All four positions tried","Every throw turned the light over"]),
("dusk","Night light","Build a light that knows when it is dark.",["A board with a light sensor runs","Its light is out by day","It comes on by itself in the dark"]),
("carrier","On the air","Put a transmitter on the air.",["A wire runs from the aerial pin to a mast","Its earth is 80 Ω or better","It radiates 20 µW or more"]),
("hear","Hear it out there","Hear your own transmitter from far off.",["A transmitter is on the air","Its wave reaches an aerial 50 blocks away or more","There, you hear the key go down and up"]),
("message","Send word by radio","Get SOS onto paper, 64 blocks from the key.",["A transmitter is on the air","A Morse register with paper, 64 blocks away or more","SOS stands on its tape"]),
]
B='mod/src/main/java/io/github/bernasdzn/voltaic/content/challenge/Challenge.java'
S={m[0]:re.findall(r'"(\w+)"',m[1]) for m in re.findall(r'new Challenge\("(\w+)", List\.of\(([^)]*)\)',open(B).read())}
new={}
for i,t,g,st in C:
    assert len(st)==len(S[i]),i
    new[f"challenge.voltaic.{i}"]=t; new[f"challenge.voltaic.{i}.goal"]=g
    for k,x in zip(S[i],st): new[f"challenge.voltaic.{i}.step.{k}"]=x
new.update({
"challenge.voltaic.root":"Create: Voltaic","challenge.voltaic.root.goal":"Challenges from the guide, checked on your own circuits",
"voltaic.challenge.done":"Done","voltaic.challenge.is_done":"Done. It works in your world.","voltaic.challenge.where":"Watching what you built within %s blocks",
"voltaic.challenge.keep":"Keep on screen","voltaic.challenge.drop":"Take off the screen","voltaic.challenge.next":"Next: %s","voltaic.challenge.then":"Next in the guide: %s",
"voltaic.guide.challenge":"Your next challenge"})
s=open(p).read(); old=json.loads(s)
lines=[l for l in s.split('\n') if not re.match(r'\s*"(challenge\.voltaic\.|voltaic\.challenge\.|voltaic\.guide\.challenge")',l)]
i=next(n for n,l in enumerate(lines) if '"voltaic.guide.this_one"' in l)
lines[i:i]=[f"  {json.dumps(k,ensure_ascii=False)}: {json.dumps(v,ensure_ascii=False)}," for k,v in new.items()]
s='\n'.join(lines); json.loads(s); open(p,'w').write(s)
# advancements
import os
G=[("light","task",15,"incandescent_lamp",0),("switch","task",15,"knife_switch",0),("both","task",20,"lamp_bulb_120v_60w",0),("measure","task",20,"multimeter",0),("fuse","task",30,"fuse_box",0),
("motor","task",30,"dc_motor",1),("store","task",40,"lead_acid_battery",0),("sun","task",40,"solar_panel",0),("steady","goal",50,"voltage_regulator",0),("far","goal",60,"power_transformer",0),("critical","challenge",150,"reactor_vessel",0),
("board","task",40,"circuit_card",1),("blink","task",40,"timer_chip",0),("stairs","goal",50,"slide_switch",0),("dusk","goal",50,"photocell",0),
("carrier","task",60,"triode",1),("hear","goal",70,"headphones",0),("message","challenge",100,"morse_register",0)]
D='mod/src/main/resources/data/voltaic/advancement/challenges'; os.makedirs(D,exist_ok=True)
def w(n,d): open(f'{D}/{n}.json','w').write(json.dumps(d,indent=2)+'\n')
w('root',{"display":{"icon":{"id":"voltaic:dynamo"},"title":{"translate":"challenge.voltaic.root"},"description":{"translate":"challenge.voltaic.root.goal"},
 "background":"minecraft:textures/block/copper_block.png","show_toast":False,"announce_to_chat":False},
 "criteria":{"done":{"trigger":"minecraft:impossible"}},"sends_telemetry_event":False})
prev='root'
for n,f,xp,icon,first in G:
    parent='root' if first or n=='light' else prev
    w(n,{"parent":f"voltaic:challenges/{parent}","display":{"icon":{"id":f"voltaic:{icon}"},"title":{"translate":f"challenge.voltaic.{n}"},"description":{"translate":f"challenge.voltaic.{n}.goal"},"frame":f},
     "criteria":{"done":{"trigger":"minecraft:impossible"}},"rewards":{"experience":xp},"sends_telemetry_event":False})
    prev=n
