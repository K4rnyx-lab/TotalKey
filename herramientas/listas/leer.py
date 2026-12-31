import zipfile,re,sys
import xml.etree.ElementTree as E
W='{http://schemas.openxmlformats.org/wordprocessingml/2006/main}'
z=zipfile.ZipFile(sys.argv[1]); print([n for n in z.namelist() if 'media' in n])
r=E.fromstring(z.read('word/document.xml'))
t=lambda e:' / '.join(''.join(x.text or '' for x in p.iter(W+'t')) for p in e.iter(W+'p'))
for row in r.iter(W+'tr'):
    c=[t(x) for x in row.findall(W+'tc')]
    if len(c)==3: print(c[0],'|',c[1][:70])
    else: print('    =>',c)
