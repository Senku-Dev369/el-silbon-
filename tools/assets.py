import json, os, random, math, wave, subprocess
import numpy as np
from PIL import Image, ImageDraw
random.seed(11); np.random.seed(11)
R='src/main/resources'; A=R+'/assets/silbon'; D=R+'/data/silbon'
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'))
def png(p,im):
    os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p)
# ---------- textures ----------
def noise(c,grime=0.0,size=32,streak=False):
    im=Image.new('RGBA',(size,size))
    col=[random.randint(-10,8) for _ in range(size)]
    for x in range(size):
        for y in range(size):
            k=random.randint(-12,10)+(col[x] if streak else 0)
            v=[max(0,min(255,a+k)) for a in c]
            if random.random()<grime: v=[int(a*.62) for a in v]
            im.putpixel((x,y),(*v,255))
    return im
T=dict(bone=noise((196,184,158),.12),straw=noise((188,150,78),.1,streak=True),band=noise((104,66,36),.1),
 shirt=noise((190,182,164),.14),pants=noise((108,78,48),.16),sack=noise((150,114,72),.18),wood=noise((82,54,32),.12,streak=True),
 dark=noise((18,12,10)),rot=noise((92,66,56),.3),eye=Image.new('RGBA',(32,32),(255,60,30,255)),
 poncho=noise((140,48,40),.08),skin=noise((168,118,86),.08),white=noise((214,212,206),.06),felt=noise((52,42,40),.06))
d=ImageDraw.Draw(T['poncho'])
for y in (6,9,24): d.line((0,y,31,y),fill=(214,170,70,255))
# skull face: deep sockets, broken nose, long teeth, cracks
f=noise((188,176,148),.14); d=ImageDraw.Draw(f)
for x0 in (3,19):
    d.ellipse((x0-1,8,x0+11,19),fill=(70,54,42,255)); d.ellipse((x0+1,10,x0+9,18),fill=(6,3,3,255))
d.polygon([(15,18),(13,23),(15,22),(17,24),(18,22)],fill=(20,10,8,255))
d.rectangle((6,25,26,31),fill=(14,6,6,255))
for x in range(7,26,3):
    d.polygon([(x,25),(x+2,25),(x+1,random.randint(28,30))],fill=(206,190,140,255))
for pts in ([(20,0),(18,4),(21,7),(19,10)],[(2,20),(6,22),(5,26)],[(29,19),(26,23)]): d.line(pts,fill=(74,58,44,255))
d.line((0,8,12,11),fill=(92,74,56,255),width=2); d.line((31,8,20,11),fill=(92,74,56,255),width=2)
T['face']=f
o=noise((168,118,86),.08); d=ImageDraw.Draw(o)
for x0 in (6,20):
    d.rectangle((x0,13,x0+5,15),fill=(40,26,20,255)); d.line((x0-1,10,x0+6,11),fill=(225,225,220,255),width=2)
for y in (7,4): d.line((5,y,27,y),fill=(126,84,62,255))
d.rectangle((3,22,29,31),fill=(214,212,206,255)); d.line((11,24,21,24),fill=(110,70,60,255),width=2); d.rectangle((14,16,17,21),fill=(150,102,74,255))
T['oldface']=o
for n,im in T.items(): png(f'{A}/textures/item/p_{n}.png',im)
# ---------- part models: pixel space, feet at 0, front +z ----------
def model(name,pivot,boxes):
    px,py,pz=pivot; els=[]; used=set()
    for (x1,y1,z1,x2,y2,z2,m,*front) in boxes:
        fr=[8-(x2-px),8+(y1-py),8-(z2-pz)]; to=[8-(x1-px),8+(y2-py),8-(z1-pz)]
        assert all(-16<=v<=32 for v in fr+to),(name,fr,to)
        faces={}
        for s in ('north','south','east','west','up','down'):
            t=front[0] if front and s=='north' else m; used.add(t)
            faces[s]={"uv":[0,0,16,16],"texture":"#"+t}
        els.append({"from":[round(v,3) for v in fr],"to":[round(v,3) for v in to],"faces":faces})
    tx={n:f"silbon:item/p_{n}" for n in used}; tx["particle"]=f"silbon:item/p_{boxes[0][6]}"
    w(f'{A}/models/item/{name}.json',{"textures":tx,"elements":els})
    w(f'{A}/items/{name}.json',{"model":{"type":"minecraft:model","model":f"silbon:item/{name}"}})
def ragged(x1,y,x2,z1,z2,m,n=4):
    s=(x2-x1)/n; return [(x1+i*s,y-random.uniform(1,3.5),z1,x1+i*s+s*.8,y,z2,m) for i in range(n)]
# head, pivot at neck top (0,45,1)
head=[(-4,46,-3,4,55,5,'bone','face'),(-.9,44,0,.9,46,2,'bone'),
 (-9,53.6,-8,9,54.6,10,'straw'),(-4.6,54.6,-3.6,4.6,55.8,5.6,'band'),(-4.4,55.8,-3.4,4.4,58.6,5.4,'straw')]
for i in range(9):
    head+=[(-9+i*2,53.6,10,-9+i*2+1,54.2,10+random.uniform(.4,2),'straw'),(-9+i*2,53.6,-8-random.uniform(.4,2),-9+i*2+1,54.2,-8,'straw')]
model('head',(0,45,1),head)
jaw=[(-3.4,43.6,-.5,3.4,45.2,4.6,'bone'),(-2.8,43.9,4.4,2.8,45.6,4.7,'dark')]+[(x,45,4.5,x+.6,46.2,4.9,'bone') for x in (-2.6,-1.4,.6,1.9)]
model('jaw',(0,45.5,0),jaw)
model('eyes',(0,45,1),[(-2.6,50.4,5.05,-1.6,51.4,5.2,'eye'),(1.6,50.4,5.05,2.6,51.4,5.2,'eye')])
# torso, pivot at hips (0,27,0)
torso=[(-5,26,-2.5,5,29,2.5,'pants'),(-1.2,28,-1.2,1.2,33,1,'bone'),(-6,32,-3,-1.6,44,3.2,'shirt'),(1.6,32,-3,6,44,3.2,'shirt'),
 (-1.6,32,-3,1.6,44,1,'rot'),(-.7,43,-.5,.7,45,1.5,'bone')]
for y in (33.5,35.7,37.9,40.1,42): torso+=[(-3.6,y,1,3.6,y+.9,2.2,'bone')]
torso+=[(-.5,33,1.4,.5,43,2.4,'bone')]+[(-6+i*1.2,43-i*1.1,3.2,-4.4+i*1.2,44.6-i*1.1,3.7,'wood') for i in range(10)]
torso+=ragged(-6,32,6,2.2,3.2,'shirt',6)+ragged(-6,32,6,-3,-2,'shirt',5)
model('torso',(0,27,0),torso)
for side,n in ((1,'l'),(-1,'r')):
    def X(a,b): return (min(a*side,b*side),max(a*side,b*side))
    def bx(a,y1,z1,b,y2,z2,m): x1,x2=X(a,b); return (x1,y1,z1,x2,y2,z2,m)
    arm=[bx(5.8,36,-1.8,9,44,2,'shirt'),bx(6.4,31,-.9,8,36,.9,'bone'),bx(6.1,30,-1.2,8.4,31.6,1.2,'rot'),
         bx(6.3,20,-.5,7.1,31,.3,'bone'),bx(7.4,20,-.1,8.2,31,.7,'bone'),bx(6.1,18,-1,8.4,20.2,1.2,'bone')]
    for k in range(4): arm.append(bx(5.8+k*.8,13+(k%2),.2,6.3+k*.8,18,.7,'bone'))
    if n=='r':
        arm+=[bx(6.6,21,1,8,22.5,2.4,'wood')]
    arm=[(a,43-(43-b)*.78,c,d_,43-(43-e)*.78,f,m) for a,b,c,d_,e,f,m in arm]
    model('arm'+n,(7.4*side,43,0),arm)
    model('thigh'+n,(3*side,27,0),[bx(1.2,14,-2,4.8,27.5,2,'pants')])
    shin=[bx(1.5,5,-1.7,4.5,14.3,1.7,'pants'),bx(2.3,1,-.7,3.7,6,.7,'bone'),bx(1.6,0,-1.4,4.4,1.4,4,'bone')]+[bx(1.6+k*1,0,4,2.2+k,1,5.6,'bone') for k in range(3)]
    model('shin'+n,(3*side,14,0),shin)
# cane: pivot at grip
model('cane',(0,22,0),[(-.8,0,-.8,.8,23,.8,'wood'),(-.9,23,-2.4,.9,24.6,1.6,'wood'),(-1,8,-1,1,9,1,'band'),(-1,0,-1,1,1,1,'dark')])
def sackbone(x,y,z): return [(x-.5,y,z-.5,x+.5,y+4,z+.5,'bone'),(x-1.4,y+3.6,z-.7,x-.2,y+5,z+.7,'bone'),(x+.2,y+3.6,z-.7,x+1.4,y+5,z+.7,'bone')]
sk=[(-7,0,-5,7,13,4,'sack'),(-5.5,13,-4,5.5,17,3,'sack'),(-3,17,-2.5,3,19,1.5,'band'),(-4,19,-3,4,21.5,2,'sack')]
for p in ((-3,18,-.5),(3.5,16,-1),(-6,7,-5.5),(5,4,-5.5),(1,10,-5.6),(7.4,9,0),(-7.4,3,-1)): sk+=sackbone(*p)
model('sack',(0,8,0),sk)
model('onebone',(0,0,0),sackbone(0,-2,0))
old=[(-5,0,-2,-1,13,2,'felt'),(1,0,-2,5,13,2,'felt'),(-7,13,-3.5,7,26,3.5,'poncho'),(-8,13,-4,8,17,4,'poncho'),
 (-4,26,-3.5,4,34,3.5,'skin','oldface'),(-3.5,22.5,3.2,3.5,28,4.6,'white'),(-4.4,30,-4,4.4,34.5,2,'white'),
 (-7.5,33.6,-7,7.5,34.8,7,'felt'),(-4,34.8,-4,4,38,4,'felt'),(8,0,3,9.4,21,4.4,'wood'),(6.5,19,1,9.5,22,5,'skin')]
model('oldman',(0,16,0),old)
# ---------- real items and blocks ----------
def art(draw):
    im=Image.new('RGBA',(16,16),(0,0,0,0)); draw(ImageDraw.Draw(im)); return im
RED=(196,30,20,255);RED2=(240,80,40,255);GRN=(60,130,40,255)
def pepper(d,x,y):
    d.line([(x,y),(x,y+3),(x-2,y+6)],fill=RED,width=3); d.point((x,y+1),fill=RED2); d.line([(x,y-2),(x,y)],fill=GRN)
def seeds(d):
    for p in ((4,6),(9,4),(7,10),(11,9),(3,11)): d.rectangle((p[0],p[1],p[0]+2,p[1]+1),fill=(232,206,120,255))
def string(d):
    d.line((8,0,8,15),fill=(222,214,190,255))
    for x,y in ((5,3),(11,4),(6,8),(11,10)): pepper(d,x,y-1)
def smallbone(d):
    d.line((4,11,11,4),fill=(230,222,196,255),width=2)
    for p in ((2,11),(4,13),(11,2),(13,4)): d.ellipse((p[0]-1,p[1]-1,p[0]+1,p[1]+1),fill=(240,233,210,255))
items=dict(chili=art(lambda d:pepper(d,10,4)),chili_seeds=art(seeds),chili_string=art(string),small_bone=art(smallbone))
for n,im in items.items():
    png(f'{A}/textures/item/{n}.png',im)
    w(f'{A}/items/{n}.json',{"model":{"type":"minecraft:model","model":f"silbon:item/{n}"}})
    w(f'{A}/models/item/{n}.json',{"parent":"minecraft:item/generated","textures":{"layer0":f"silbon:item/{n}"}})
for s in range(4):
    def crop(d,s=s):
        for x in (3,8,12):
            h=4+s*3; d.line((x,15,x,15-h),fill=GRN)
            for y in range(15-h,15,3): d.line((x-2,y,x+2,y+1),fill=(80,160,50,255))
            if s==3: pepper(d,x+1,7); 
    png(f'{A}/textures/block/chili_crop{s}.png',art(crop))
    w(f'{A}/models/block/chili_crop{s}.json',{"parent":"minecraft:block/crop","textures":{"crop":f"silbon:block/chili_crop{s}"}})
w(f'{A}/blockstates/chili_crop.json',{"variants":{f"age={a}":{"model":f"silbon:block/chili_crop{[0,0,1,1,2,2,2,3][a]}"} for a in range(8)}})
png(f'{A}/textures/block/chili_string.png',art(string))
w(f'{A}/models/block/chili_string.json',{"parent":"minecraft:block/cross","textures":{"cross":"silbon:block/chili_string"}})
w(f'{A}/blockstates/chili_string.json',{"variants":{"":{"model":"silbon:block/chili_string"}}})
w(f'{A}/lang/en_us.json',{"item.silbon.chili":"Chili","item.silbon.chili_seeds":"Chili Seeds","item.silbon.small_bone":"Small Bone",
 "item.silbon.chili_string":"Chili String","block.silbon.chili_string":"Chili String","block.silbon.chili_crop":"Chili Plant"})
w(f'{D}/recipe/chili_string.json',{"type":"minecraft:crafting_shaped","pattern":["SSS","CCC"],"key":{"S":"minecraft:string","C":"silbon:chili"},"result":{"id":"silbon:chili_string","count":2}})
w(f'{D}/recipe/chili_seeds.json',{"type":"minecraft:crafting_shapeless","ingredients":["silbon:chili"],"result":{"id":"silbon:chili_seeds","count":2}})
def pool(i,cond=None,n=1):
    p={"rolls":1,"entries":[{"type":"minecraft:item","name":i,"functions":[{"function":"minecraft:set_count","count":n}]}]}
    if cond: p["conditions"]=[cond]
    return p
ripe={"condition":"minecraft:block_state_property","block":"silbon:chili_crop","properties":{"age":"7"}}
w(f'{D}/loot_table/blocks/chili_crop.json',{"type":"minecraft:block","pools":[pool("silbon:chili_seeds"),pool("silbon:chili",ripe,3)]})
w(f'{D}/loot_table/blocks/chili_string.json',{"type":"minecraft:block","pools":[pool("silbon:chili_string")]})
# vanilla villages off: ours replace them
for b in ('plains','desert','savanna','snowy','taiga'):
    w(f'{R}/data/minecraft/tags/worldgen/biome/has_structure/village_{b}.json',{"replace":True,"values":[]})
# ---------- sounds ----------
sr=44100
def reverb(x,taps=((.19,.45),(.41,.28),(.67,.17),(1.03,.09))):
    x=np.concatenate([x,np.zeros(int(sr*1.3))]); y=x.copy()
    for d_,g in taps:
        k=int(sr*d_); y[k:]+=x[:-k]*g
    return y
def save(n,y):
    y=(y/np.abs(y).max()*.85*32767).astype(np.int16)
    f=wave.open('/tmp/s.wav','wb'); f.setnchannels(1); f.setsampwidth(2); f.setframerate(sr); f.writeframes(y.tobytes()); f.close()
    os.makedirs(A+'/sounds',exist_ok=True)
    subprocess.run(['ffmpeg','-v','error','-y','-i','/tmp/s.wav','-c:a','libvorbis','-q:a','3',f'{A}/sounds/{n}.ogg'],check=True)
def whistle(freqs,dur,gap,bend,det):
    out=[]; ph=0
    for f0 in freqs:
        n=int(sr*dur); t=np.arange(n)/sr
        f=f0*(1+.018*np.sin(2*np.pi*4.3*t))*(1-bend*(t/dur)**3)
        p=ph+2*np.pi*np.cumsum(f)/sr; ph=p[-1]
        env=np.minimum(1,t/.12)*np.minimum(1,(dur-t)/.16)
        breath=np.convolve(np.random.randn(n),np.ones(5)/5,'same')*.09
        out+=[(np.sin(p)+det*np.sin(p*1.012)+breath)*env,np.zeros(int(sr*gap))]
    return reverb(np.concatenate(out))
up=[880,988,1047,1175,1319,1397,1480]
save('whistle1',whistle(up,.55,.12,.02,.25)); save('whistle2',whistle(up[::-1],.7,.2,.05,.4))
save('whistle3',whistle([988,1047,988,1047,932],.9,.3,.09,.3)); save('whistle4',whistle(up[:4],1.1,.45,.12,.5))
def t_(s): return np.arange(int(sr*s))/sr
t=t_(1.8)
scream=sum(np.sign(np.sin(2*np.pi*np.cumsum(f*(1+.35*np.random.randn(len(t)).cumsum()/900)+420*np.exp(-t*3))/sr)) for f in (610,655,930))
scream=(scream*.4+np.random.randn(len(t))*.9)*np.minimum(1,t/.008)*np.exp(-t*1.3)+2.5*np.sin(2*np.pi*48*t)*np.exp(-t*5)
save('scare',np.tanh(scream))
c=[]
for i in range(6):
    n=t_(.09); c+=[(np.random.randn(len(n))*.6+np.sin(2*np.pi*random.choice((900,1250,1600))*n))*np.exp(-n*70),np.zeros(int(sr*random.uniform(.25,.4)))]
save('clack',reverb(np.concatenate(c)))
t=t_(3.5)
save('release',reverb(sum(np.sin(2*np.pi*f*t)*np.minimum(1,t/(.2+i*.4))*np.exp(-t*.6) for i,f in enumerate((262,330,392,523,659)))))
g=t_(1.6)
save('groan',reverb(np.sin(2*np.pi*np.cumsum(92-25*g/1.6+6*np.sin(2*np.pi*9*g))/sr)*np.sin(np.pi*g/1.6)+np.convolve(np.random.randn(len(g)),np.ones(40)/40,'same')*np.sin(np.pi*g/1.6)*2))
w(f'{A}/sounds.json',{n:{"sounds":[f"silbon:{n}"]} for n in ('whistle1','whistle2','whistle3','whistle4','scare','clack','release','groan')})
w(f'{R}/fabric.mod.json',{"schemaVersion":1,"id":"silbon","version":"${version}","name":"El Silbon","authors":["Senku_Plazz"],
 "description":"A night horror: when his whistle sounds far, he is near.","license":"MIT","environment":"*","entrypoints":{"main":["silbon.Silbon"]},
 "depends":{"fabricloader":">=0.20.1","minecraft":"~26.2","java":">=25","fabric-api":"*"}})
