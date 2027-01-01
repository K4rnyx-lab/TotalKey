# python3 -I haz.py fuentes.txt propias.txt categorias.txt ../../app/src/main/assets/frases/es.frases ../../app/src/main/assets/frases/siglas.txt
# Las que chocan con una palabra corriente o se le parecen mucho llevan «?»: se ofrecen, pero no se ponen solas.
import re,struct,sys
# palabras corrientes que se ofrecen también como sigla desde la 0.8.0
TAMBIEN=set('AVE ONCE ERE ESO SER TIC TEA ICE ETA CHA SOS COPE TAC OPA UPA CAI SIDA LED SEO UNIR PISA'.split())
# ni palabra ni sigla: se dejan como se escriban, «npi» o «NPI»
JERGA=set('NPI HDP HDLGP HPTA NTP TQM TKM TQI MSJ DND XFA XFI XK XQ XA PQ PK TB TMB TBN BN NS NSE KDMS QTAL QDMS BSS BSOS BS PLS PLIS KLK ALV PTM CTM CSM KK PD PS NTC NMMS SDDS NVM TBH SMH IRL GRAX VDD FDS TLF TFNO IDK ILY IMO IMHO BTW BRB GG LMAO XDD XDDD TMI BFF'.split())
def frases(f):
    b=open(f,'rb').read(); V,_,_,L=struct.unpack_from('<4i',b,4); of=struct.unpack_from(f'<{V+1}i',b,20); t=20+4*(V+1); u=(t+L+3)&~3
    d={}
    for i in range(2,V):
        p=b[t+of[i]:t+of[i+1]].decode().split('\t'); d[p[0]]=(p[-1],b[u+i])
    return d
D=frases(sys.argv[4])
def lee(f): return {w for l in open(f,encoding='utf8') if not l.startswith('#') for w in l.split()}
PROPIAS=lee(sys.argv[2]); S=lee(sys.argv[1])|PROPIAS
ya={e for e,_ in D.values() if len(e)>1 and e.isupper()}                 # las que ya salían de la 0.8.0
S={w.upper() for w in S|ya if re.fullmatch(r'[A-ZÑ]{2,9}',w)}
# en minúsculas es una palabra o un trozo de los que se escriben a todas horas
DE_DOS=set('TV CD PC IA QR PP IP DJ HP XD'.split())
FUERA=set('MI TU SU LA EL DE EN UN ES SE NO LO LE ME TE YA SI AL HA HE VA VE DA DI IR ID OS PH NS MD PD'.split())
# marcas y nombres que se escriben como una palabra
NOMBRES=set('RENFE SEAT ALSA OPEL IVECO INTERPOL MOSSAD MUFACE KIA ICTUS LEDS PYME WIFI OVNI SCOOP ZAR CORTV UNTREF NOOB FNAC DIA REAL LUZ KISS INVEST AIDA CONCORD CALIPSO MILF DEAL CHON EUPHORIA MEPIS TALGO CAISS FORTE CRIT RADIUS DESC FANI FANB GRASS SARON SQUID CARBS PIGS CUPS ATHLETE RIKEN LIBOR GIMP LUZ DABRA BLOB BANDAN BEG FEIN DUCA AMLO GNOME CORBA TRIAC GAFE FEO MENA'.split())
# están en el diccionario en minúsculas, pero no son palabras
SEGURAS=set('NASDAQ NYSE JPEG MPEG WWW ARN CNP ICAO OACI RFID RAID RSS LGBT IUCN COVID'.split())-{'COVID'}
# en los chats se escriben también en minúsculas
DE_CHAT=set('AKA ASAP IMHO NPI TMI FYI BFF'.split())
CORRIENTES=sorted((w for w in D if w.isalpha()),key=lambda w:D[w][1])
top=set(CORRIENTES[:400]); cien=set(CORRIENTES[:120])
letras='abcdefghijklmnñopqrstuvwxyzáéíóú'
def cerca(w):
    # «qeu», «uan», «pro»: más fácil que sea una errata de una palabra muy corriente
    if {w[:i]+w[i+1]+w[i]+w[i+2:] for i in range(len(w)-1)}&top: return True
    if len(w)>3: return False
    return bool(({w[:i]+c+w[i+1:] for i in range(len(w)) for c in letras}|{w[:i]+c+w[i:] for i in range(len(w)+1) for c in letras})&cien)
def dudosa(w):
    m=w.lower(); e=D.get(m)
    if w in ya: return False                                               # ya se cambiaban solas y han ido bien
    if w in TAMBIEN: return True
    if w in SEGURAS: return False
    if w in DE_CHAT or (len(w)==3 and w not in PROPIAS): return True         # las cortas y raras tapan erratas
    if len(w)==2: return w not in DE_DOS
    if e and e[0]!=w: return True                                           # es una palabra: «ave», «once», «salud»
    return cerca(m)
CATEGORIAS={w for w in lee(sys.argv[3]) if re.fullmatch(r'[A-ZÑ]{4,9}',w) and w.lower() not in D and not cerca(w.lower())}
def vale(w):
    # ofrecer una sigla quita el sitio a otra sugerencia: las dudosas, solo si son de las escogidas
    if w in ya or w in TAMBIEN: return True
    if len(w)==2 and w not in DE_DOS and w not in {'UE','EU','UN'} and set(w)&set('AEIOU'): return False
    return w in PROPIAS or not dudosa(w)
R=sorted({w for w in S|CATEGORIAS|TAMBIEN if vale(w)}-FUERA-NOMBRES-JERGA)
q=[w for w in R if dudosa(w)]
open(sys.argv[5],'w',encoding='utf8').write(''.join(('?' if w in set(q) else '')+w+'\n' for w in R)+''.join('='+w+'\n' for w in sorted(JERGA)))
print(len(R),'siglas;',len(q),'solo se ofrecen; nuevas:',len(set(R)-ya)); print('SOLAS NUEVAS',*[w for w in R if w not in ya and w not in q]); print('DUDOSAS',*q)
