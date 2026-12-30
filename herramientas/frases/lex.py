import subprocess,collections,re,unicodedata
D='../dic/'
sin=lambda w:w.translate(str.maketrans('áéíóúü','aeiouu'))
sub={}
for l in open(D+'es_full.txt'):
    w,c=l.split(' ')
    if re.fullmatch('[a-záéíóúüñç]+',w): sub[w]=int(c)
v=collections.defaultdict(lambda:[0,0])
for f in ('pc','wiki','tato'):
    for l in open(f+'.voc'):
        w,a,b=l.split('\t'); v[w][0]+=int(a); v[w][1]+=int(b)
viejo={}
for l in open(D+'viejo.combined'):
    m=re.match(r' word=([^,]+),f=(\d+)(.*)',l)
    if m: viejo[m[1]]=(int(m[2]),m[3])
vl=collections.defaultdict(int)
for w,(f,_) in viejo.items(): vl[w.lower()]=max(vl[w.lower()],f)
tod=set(w for w in v if v[w][0]>=4)|set(w for w in sub if sub[w]>=8)|set(w for w in vl if re.fullmatch('[a-záéíóúüñç]+',w))
tod=[w for w in tod if re.fullmatch('[a-záéíóúüñç]+',w) and len(w)<24]
def hun(ws):
    r=subprocess.run(['hunspell','-i','utf-8','-d',D+'hun/package/index','-L','-l'],input='\n'.join(ws),capture_output=True,text=True)
    r2=subprocess.run(['hunspell','-i','utf-8','-d',D+'hun/package/index','-l'],input='\n'.join(ws),capture_output=True,text=True)
    return set(ws)-set(r2.stdout.split('\n'))
ok=hun(tod); okM=hun([w.capitalize() for w in tod])
print(len(tod),len(ok),len(okM))
frec=lambda w:sub.get(w,0)/1.0+v[w][0]*3 if w in v else sub.get(w,0)
mejor={} # la forma con tilde válida más frecuente
for w in tod:
    if w in ok or w.capitalize() in okM:
        k=sin(w)
        if frec(w)>frec(mejor.get(k,'')) : mejor[k]=w
sale={}
for w in tod:
    s,(p,M)=sub.get(w,0),v[w] if w in v else (0,0)
    prop=M>p*.6 and p>5
    if w in ok and not (prop and s<200 and False):
        if s+p<3 and w not in vl: continue
        forma=w
        if prop and M>p*.85: forma=w.capitalize()
    elif w.capitalize() in okM: forma=w.capitalize()
    else:
        m=mejor.get(sin(w))
        if m and m!=w and frec(m)*0.5>frec(w): continue      # le falta o le sobra una tilde
        if m and m!=w and w!=sin(w) and frec(m)>frec(w)*.2: continue
        if w in vl:
            if s<15 and p<25 and vl[w]<90: continue
        elif not (p>=400 or (s>=1500 and p>=30)): continue
        if len(w)<=2 and w not in vl: continue
        if len(w)==1: continue
        forma=w.capitalize() if prop else w
    sale[w]=forma
for w in 'a e o u y'.split(): sale[w]=w
with open('lex.tsv','w') as f:
    for w,x in sorted(sale.items()):
        s,(p,M)=sub.get(w,0),v[w] if w in v else (0,0)
        f.write(f'{w}\t{x}\t{s}\t{p}\t{vl.get(w,0)}\n')
print(len(sale)); import random; random.seed(1)
nue=[w for w in sale if w not in vl]; print(len(nue),random.sample(nue,40)); fue=[w for w in vl if w not in sale and re.fullmatch('[a-záéíóúüñç]+',w)]; print(len(fue),random.sample(fue,60))
for w in 'tambien dia whatsapp apk móvil wifi tom rsta scsi eñ yate android drive pentagrama atril laúd madrid gboard teclado iba uba este éste bluetooth dropbox pdf pdfs vlc midi jajaja jaja vale guay porfa finde tío hola gmail youtube instagram facebook google ok'.split(): print(w,sale.get(w),end=' | ')
