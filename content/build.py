"""pages.txt → pages.json, 그리고 앱에 넣는 assets/pages.json"""
import json
from pathlib import Path
D=Path(__file__).parent; L=('ko','en','ja','zh'); W=json.loads((D/'works.json').read_text('utf8')); P=[]
for b in (D/'pages.txt').read_text('utf8').strip().split('\n\n'):
    r=b.split('\n'); assert len(r)==11,(r[0],len(r))
    i,at,w=[x.strip() for x in r[0].split('|')]; loc=[x.strip() for x in r[1].split('|')]; assert len(loc)==4 and w in W,i
    P.append(dict(id=i,at=at,work=w,src=r[2],loc=dict(zip(L,loc)),**dict(zip(L,r[3:7])),note=dict(zip(L,r[7:11]))))
    for l in L:
        for s in P[-1][l].split('/'):
            n=len(s) if l!='en' else len(s)/2.1
            if n>17: print('줄이 김',i,l,s)
j=lambda x:json.dumps(x,ensure_ascii=False,indent=1)
(D/'pages.json').write_text(j(P),'utf8')
A=D.parent/'android/app/src/main/assets'; A.mkdir(parents=True,exist_ok=True)
(A/'pages.json').write_text(json.dumps(dict(works=W,pages=[{k:v for k,v in p.items() if k!='at'} for p in P]),ensure_ascii=False,separators=(',',':')),'utf8')
print(len(P),'편')
