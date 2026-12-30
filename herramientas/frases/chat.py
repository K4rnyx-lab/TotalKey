# palabras de chat que no salen en los textos: por millón de palabras
C={}
def m(p,t):
    for w in t.split(): C[w]=p
m(400,'jajaja'); m(250,'jajajaja jaja'); m(60,'jajajajaja jejeje jeje'); m(20,'jajajajajaja jijiji jiji jijijiji jejejeje jojojo jojo'); m(8,'jujuju jajajajajajaja jejejejeje')
m(120,'ok vale'); m(60,'porfa okey foto fotos'); m(40,'finde uff ey tb xq q WhatsApp audio'); m(25,'porfi insti tranqui peli pelis cumple tele profe uf puf buah holi pq x tmb k emoji emojis Bizum Telegram captura')
m(12,'wasap wasaps guasap ajam aham eyy muac muacs selfi selfie sticker stickers spoiler TikTok flipar flipo flipas flipante mogollón guay bici cole prefe tq tqm bss dnd msj wasapear resi depre'.replace('prefe ',''))
m(6,'graciñas insta face pls plis okis okok oki valep holaa ains ainss yuju yupi pfff buf bufff ufff mmm hmm ehh ahh ohh uyy ayy mua muaa besis besitos besazo abrazote apk'.replace('valep ',''))
m(3,'guitarrico guitarrillo bandurrias laudista rondalla jotero jotera joteros picaeta dulzainero tablet tablets portátil touchpad smartphone notebook altavoz')
m(3,'pendrive pendrives Word Excel PowerPoint Drive Dropbox OneDrive iCloud Gmail Outlook Chrome Firefox Windows Linux Android iPhone iPad Samsung Xiaomi Huawei Oppo Lenovo Chuwi Surface Brother Epson Canon Gboard TotalTeca TotalAtril TotalKey VLC PDF JPG PNG ZIP DOCX MIDI HDMI LCD LED DVD USB SMS PIN QR NFC GPS APK')
m(2,'launcher widget widgets router firmware backup login password email emails mail mails spam hashtag influencer influencers streaming streamer podcast podcasts playlist youtuber youtubers gamer click clic feedback software hardware hotspot smartwatch ebook ebooks scroll zoom word words keep app apps link links post posts story stories reels reel like likes follow follower followers crush random cringe hype outfit look shopping marketing coach fitness runner running trail spinning crossfit hobby ticket tickets parking hall lobby office home work music play stop start game over show shows live chat chats bot bots online offline update updates driver drivers bluetooth touch pen pad desktop laptop mini max pro plus lite ultra')
if __name__=='__main__':
    L={}
    for l in open('lex.tsv'):
        p=l.rstrip('\n').split('\t'); L[p[0]]=p
    n=0
    for w in C:
        b=w.lower()
        if b not in L: L[b]=[b,w,'0','0','0']; n+=1
        elif w!=b: L[b][1]=w
    # nombres que en los textos salen a veces sin mayúscula
    for w in '''Marta Enrique Ramón Juan Gilbert Pepe Jorge Rita Susana James Jane Simón Víctor Jeremías Rodrigo Pascal Paula Helena Bruno
        Henry Rebeca Cristina Serbia Suiza Noruega Armenia Dante Patricia Carla Diana Claudia Lucía Tom Ed Ben Pete Judas Tito Mateo Mariano Mariana
        Irán China Bruce Galileo Palestina Pascua Bluetooth Ártico Mediterráneo Navarro Serrano Weber Tesla Honda Adobe Víctor Luis'''.split():
        if w.lower() in L: L[w.lower()][1]=w
    open('lex2.tsv','w').writelines('\t'.join(L[k])+'\n' for k in sorted(L))
    ya={l.split('\t')[0]:float(l.split('\t')[1]) for l in open('m1.uni')}
    with open('chat.txt','w') as f:
        for w,p in C.items():
            falta=max(0,p*150-ya.get(w.lower(),0)*.7)
            f.writelines([w.lower()+' .\n']*int(falta/5))   # con peso 5
    print('nuevas',n,len(L))
