"""Hand-built local glTF toys; pure Python, no textures, no external models.
Coordinates are metres at unit scale. +X right, +Y up, +Z toward the viewer.
"""
from math import sin, cos, tau, sqrt
from struct import pack
from collections import defaultdict
from pathlib import Path
import json
OUT=Path(__file__).resolve().parent.parent/'app/src/main/assets'
triangles=defaultdict(list)
colors={
 'ink':'17253F','blue':'225381','cyan':'37E8E0','pine':'0E837D','snow':'FFF7E0',
 'gold':'F69B2A','glow':'FFED84','red':'E63348','berry':'961C40','honey':'B14C1F',
 'peach':'FF9569','pink':'FF6391','aqua':'8CFCFF','lilac':'BAA9FF'
}
def tri(a,b,c,mat):
    u=[y-x for x,y in zip(a,b)];v=[y-x for x,y in zip(a,c)]
    n=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]]
    length=sqrt(sum(x*x for x in n))
    if length<1e-10:return
    n=tuple(x/length for x in n)
    triangles[mat].extend([(p,n) for p in (a,b,c)])
def quad(a,b,c,d,m):
    tri(a,b,c,m);tri(a,c,d,m)
def box(x,y,z,w,h,d,m,spin=0):
    def pos(i,j,k):
        return x+(w*i*cos(spin)-h*j*sin(spin))*.5,y+(w*i*sin(spin)+h*j*cos(spin))*.5,z+k*d*.5
    corners=[pos(i,j,k) for k in [1,-1] for i,j in [(-1,-1),(1,-1),(1,1),(-1,1)]]
    for f in [(0,1,2,3),(7,6,5,4),(3,2,6,7),(4,5,1,0),(1,5,6,2),(4,0,3,7)]:
        quad(*(corners[q] for q in f),m)
def lathe(x,y,z,profile,axis='y',sides=16):
    def pt(i,h,r):
        a=tau*i/sides
        u,v=r*cos(a),r*sin(a)
        if axis=='x':return x+h,y+v,z+u
        if axis=='z':return x+v,y+u,z+h
        return x+u,y+h,z+v
    for (h,r,_),(k,s,m) in zip(profile,profile[1:]):
        for i in range(sides):
            mat=m[i%len(m)] if isinstance(m,list) else m
            quad(pt(i,h,r),pt(i,k,s),pt(i+1,k,s),pt(i+1,h,r),mat)
def disc(x,y,z,r,h,m,axis='z',n=16):
    lathe(x,y,z,[(-h/2,0,m),(-h/2,r,m),(h/2,r,m),(h/2,0,m)],axis,n)
def diamond(x,y,z,w,h,d,m):
    p=[(x+w/2,y,z),(x,y+h/2,z),(x-w/2,y,z),(x,y-h/2,z)]
    for i in range(4):
        tri(p[i],p[(i+1)%4],(x,y,z+d/2),m)
        tri(p[(i+1)%4],p[i],(x,y,z-d/2),m)
def save(name):
    blob=bytearray();access=[];views=[];prims=[];materials=[]
    def vec(rows):
        offset=len(blob)
        for row in rows:blob.extend(pack('<fff',*row))
        views.append(dict(buffer=0,byteOffset=offset,byteLength=len(blob)-offset,target=34962))
        access.append(dict(bufferView=len(views)-1,componentType=5126,count=len(rows),type='VEC3',
            min=[min(col) for col in zip(*rows)],max=[max(col) for col in zip(*rows)]))
        return len(access)-1
    for m,vertices in triangles.items():
        rgb=[(int(colors[m][i:i+2],16)/255)**2.2 for i in (0,2,4)]
        materials.append(dict(name=m,doubleSided=True,emissiveFactor=[.82*x for x in rgb],
            pbrMetallicRoughness=dict(baseColorFactor=rgb+[1],metallicFactor=.24,roughnessFactor=.54)))
        pos,norm=zip(*vertices)
        prims.append(dict(attributes={'POSITION':vec(pos),'NORMAL':vec(norm)},material=len(materials)-1,mode=4))
    doc=dict(asset=dict(version='2.0',generator='Toyverse Northbound / original geometry'),
             scenes=[dict(nodes=[0])],scene=0,nodes=[dict(name=name,mesh=0)],meshes=[dict(primitives=prims)],
             materials=materials,buffers=[dict(byteLength=len(blob))],accessors=access,bufferViews=views)
    meta=json.dumps(doc,separators=(',',':')).encode()
    meta+=b' '*(-len(meta)%4)
    (OUT/(name+'.glb')).write_bytes(pack('<4sII',b'glTF',2,28+len(meta)+len(blob))+
        pack('<I4s',len(meta),b'JSON')+meta+pack('<I4s',len(blob),b'BIN\0')+blob)
    print(name,sum(len(v)//3 for v in triangles.values()),'triangles')
    triangles.clear()

# A brass-edged polar express: boiler hoops, cabin, glowing windows and visible rods.
box(0,-.047,0,.285,.039,.115,'ink')
box(0,-.029,0,.29,.011,.12,'gold')
box(-.088,.026,0,.099,.11,.106,'pine')
for k in [-1,1]:
    for i in [-1,1]:
        box(-.087+i*.022,.041,.054*k,.035,.048,.003,'gold')
        box(-.087+i*.022,.041,.057*k,.026,.038,.004,'glow')
    box(-.086,.001,.057*k,.074,.006,.006,'cyan')
box(-.088,.085,0,.134,.019,.14,'red')
box(-.088,.097,0,.12,.007,.127,'snow')
disc(.035,.013,0,.046,.15,'pine','x')
for x in [-.025,.033,.094]:disc(x,.013,0,.049,.008,'cyan','x')
disc(.11,.013,0,.052,.012,'gold','x')
disc(.119,.013,0,.039,.009,'red','x')
disc(.13,.013,0,.024,.02,'glow','x')
lathe(.069,0,0,[(.054,.019,''),(.089,.018,'berry'),(.105,.031,'red'),(.113,.031,'gold'),(.113,0,'ink')])
disc(.003,.063,0,.019,.027,'gold','y')
disc(.003,.08,0,.014,.009,'glow','y')
for k in [-1,1]:
    for x in [-.092,-.001,.087]:
        z=k*.057
        disc(x,-.069,z,.04,.019,'ink')
        disc(x,-.069,z+k*.011,.034,.006,'gold')
        disc(x,-.069,z+k*.015,.028,.004,'red')
        for j in range(4):
            box(x,-.069,z+k*.018,.005,.051,.003,'berry',j*tau/8)
        disc(x,-.069,z+k*.021,.011,.004,'glow')
    box(-.003,-.076,.081*k,.18,.007,.004,'snow')
save('polar_express')

# Persimmon red bow on a faceted, flared brass bell.
lathe(0,0,0,[(-.082,0,''),(-.082,.096,'honey'),(-.074,.106,'gold'),(-.063,.106,'glow'),
             (-.053,.092,'gold'),(-.038,.079,'honey'),(-.028,.075,'glow'),
             (.038,.062,['gold','gold','gold','glow','gold','gold','gold','peach']),
             (.062,.054,'gold'),(.078,.032,'glow'),(.081,0,'gold')],sides=24)
disc(0,-.097,0,.022,.033,'red','y')
disc(0,-.113,0,.016,.008,'gold','y')
for k in [-1,1]:
    box(.049*k,.103,.004,.085,.045,.044,'red',.37*k)
    box(.05*k,.099,.027,.054,.015,.007,'berry',.37*k)
    box(.039*k,.069,.048,.062,.022,.009,'red',-.93*k)
    diamond(.08*k,.128,.004,.046,.041,.044,'red')
disc(0,.101,.039,.026,.045,'berry')
diamond(0,.102,.067,.035,.041,.014,'glow')
for j in range(10):
    a=j*tau/10
    diamond(.074*sin(a),-.009,.074*cos(a),.019,.031,.019,'snow')
save('noel_bell')

# Local half-metre-high aurora rail, hollow beneath. No enclosure, sky or wall.
for depth in [-.033,.033]:
    for i in range(34):
        u=(i+.5)/17-1
        x=.75*u;y=.109*(1-u*u)
        box(x,y,depth,.047,.009,.012,'cyan' if depth>0 else 'lilac',-.283*u)
        box(x,y-.035,depth,.047,.005,.01,'gold',-.283*u)
        if i%2==0:box(x,y-.017,depth,.007,.036,.007,'glow')
        if i%4==0:diamond(x,y-.057,depth,.026,.054,.016,'snow')
for i in range(25):
    u=(i-12)/12
    box(.75*u,.109*(1-u*u),0,.012,.013,.09,'pine',-.283*u)
save('star_bridge')
