# haz_dic.py modelo.tk viejo.combined salida.combined
import struct,sys,re
b=open(sys.argv[1],'rb').read(); V,nb,nt,L=struct.unpack_from('<4i',b,4)
of=struct.unpack_from(f'<{V+1}i',b,20); t=20+4*(V+1); al=lambda x:(x+3)&~3
uni=al(t+L)
mal={re.match(r' word=([^,]+)',l)[1] for l in open(sys.argv[2]) if 'offensive' in l}
W=[]
for i in range(2,V):
    s=b[t+of[i]:t+of[i+1]].decode(); w=s.split('\t')[-1]; f=max(2,round(255-b[uni+i]*8/12)); W.append((f,w))
W.sort(key=lambda x:(-x[0],x[1]))
with open(sys.argv[3],'w') as o:
    o.write('dictionary=main:es,date=1798600000,description=Español (TotalKey),locale=es,version=55\n')
    for f,w in W: o.write(f' word={w},f={f}'+(',possibly_offensive=true' if w.lower() in mal or w in mal else '')+'\n')
print(len(W),W[:8],W[len(W)//2],W[-1],sum(1 for f,w in W if w in mal))
