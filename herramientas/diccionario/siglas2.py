# mete las siglas en el léxico: lex2.tsv + m3.* -> lex5.tsv + m5.*
import re,subprocess,numpy as np
from siglas import T,NORMAL,NOMBRE
DOS='TV CD PC IA QR PP IP DJ HP FM'.split()
f={}
FUERA='UPN DYA ELN UTI UBA DUA COI COE MLS TAD NES EAN COO CMO RSE SLU CSN COU EMA PMR TIN ERC SLP SLL COB CAM ISD SAD'.split()
SI='NASA RAE MIR ABC ASEAN NAFTA PP CTE DIN OLED PIN'.split()
txt=open('siglas.py').read()
for p,b in re.findall(r"^([\d.]+):'''(.*?)'''",txt,re.S|re.M):
    for w in b.split():
        if w.endswith('_') or not re.fullmatch('[A-Za-z]+',w) or (len(w)==2 and w not in DOS) or w in FUERA: continue
        f[w]=max(f.get(w,0),float(p))
L=[l.rstrip('\n').split('\t') for l in open('lex2.tsv')]; D={p[0]:p for p in L}
uni={l.split('\t')[0]:float(l.split('\t')[1]) for l in open('m3.uni')}
mal=set(subprocess.run(['hunspell','-i','utf-8','-d','../dic/hun/package/index','-l'],input='\n'.join(w.lower() for w in f),capture_output=True,text=True).stdout.split('\n'))
choca=[w for w in f if w.lower() in D and w.lower() not in mal and w not in SI]            # también son palabras corrientes
raras=[w for w in f if w.lower() in D and w.lower() in mal and D[w.lower()][1]==w.lower()]  # estaban en minúscula
top=sorted(uni,key=lambda w:-uni[w])[:120]
import itertools
def cerca(a,b):
    if abs(len(a)-len(b))>1 or a==b: return False
    if len(a)==len(b): return sum(x!=y for x,y in zip(a,b))==1 or sorted(a)==sorted(b) and sum(x!=y for x,y in zip(a,b))==2
    c,l=sorted((a,b),key=len); return any(l[:i]+l[i+1:]==c for i in range(len(l)))
print('chocan',len(choca),' '.join(choca)); print('minus',' '.join(raras))
r={w:[t for t in top if cerca(w.lower(),t)] for w in f if len(w)<=3 and w.lower() not in D}
print('parecen',{w:x for w,x in r.items() if x})
nuevas=[]
for w,p in f.items():
    if w in choca: continue
    b=w.lower()
    if b in D: D[b][1]=w
    else: D[b]=[b,w,'0','0','0']; nuevas.append(b)
for w in NORMAL:
    if w in D: D[w][1]=w
for w in NOMBRE:
    if w.lower() in D: D[w.lower()][1]=w
print('siglas',len(f),'nuevas',len(nuevas))
K=sorted(D,key=lambda s:s.encode()); assert [p[0] for p in L]==sorted((p[0] for p in L),key=lambda s:s.encode())
num={w:i+2 for i,w in enumerate(K)}; m=np.arange(2+len(L),dtype=np.uint64)
for i,p in enumerate(L): m[i+2]=num[p[0]]
open('lex5.tsv','w').writelines('\t'.join(D[k])+'\n' for k in K)
tot=sum(uni.values())
with open('m5.uni','w') as o:
    for k in K: o.write('%s\t%g\n'%(k,max(uni.get(k,0),next((p for w,p in f.items() if w.lower()==k and w not in choca),0)*tot/1e6*.5)))
t=np.dtype([('k','<u8'),('v','<f4')])
a=np.fromfile('m3.bi',t); a['k']=(m[a['k']>>np.uint64(32)]<<np.uint64(32))|m[a['k']&np.uint64(0xffffffff)]; a.tofile('m5.bi')
a=np.fromfile('m3.tri',t); q=np.uint64(0x1fffff); a['k']=(m[a['k']>>np.uint64(42)]<<np.uint64(42))|(m[(a['k']>>np.uint64(21))&q]<<np.uint64(21))|m[a['k']&q]; a.tofile('m5.tri')
