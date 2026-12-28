"""pages.txt → pages.json, 그리고 앱에 넣는 assets/pages.json
한 편은 네 부분이다: 머리(id | 원전 | 책) / 자리 / 원문 / 번역 넷, 그리고 있으면 해설 넷.
자리에 @번호 만 적으면 책에 맞는 이름을 네 언어로 만든다."""
import json
from pathlib import Path
D=Path(__file__).parent; L=('ko','en','ja','zh'); W=json.loads((D/'works.json').read_text('utf8'))
AN={1:'학이 学而 学而',2:'위정 為政 为政',3:'팔일 八佾 八佾',4:'이인 里仁 里仁',5:'공야장 公冶長 公冶长',6:'옹야 雍也 雍也',7:'술이 述而 述而',8:'태백 泰伯 泰伯',9:'자한 子罕 子罕',11:'선진 先進 先进',12:'안연 顔淵 颜渊',13:'자로 子路 子路',14:'헌문 憲問 宪问',15:'위령공 衛霊公 卫灵公',16:'계씨 季氏 季氏',17:'양화 陽貨 阳货',19:'자장 子張 子张'}
def place(at,w,s):
    if not s.startswith('@'): r=[x.strip() for x in s.split('|')]; assert len(r)==4,s; return r
    n=s[1:]
    if w=='analects':
        b=int(at[2:]); k,j,z=AN[b].split(); return [f'{k}편 {n}장',f'Book {b}, {n}',f'{j} {n}',f'{z}篇 第{n}章']
    if w=='laozi': return [f'{n}장',f'Chapter {n}',f'第{n}章',f'第{n}章']
    if w=='caigen': return [f'전집 {n}',f'Part I, {n}',f'前集 {n}',f'前集 {n}']
    if w=='stray': return [f'{n}번',f'No. {n}',f'{n}番',f'第{n}首']
    if w=='epictetus': return [f'{n}장',f'Section {n}',f'第{n}節',f'第{n}节']
    if w=='pascal': return [f'단장 {n}',f'Fragment {n}',f'断章 {n}',f'断章 {n}']
    if w=='meditations': a,c=n.split('.'); return [f'{a}권 {c}',f'Book {a}, {c}',f'第{a}巻 {c}',f'第{a}卷 {c}']
    raise SystemExit(f'{w}: @번호를 쓸 수 없는 책')
def read():
    P=[]
    for b in (D/'pages.txt').read_text('utf8').strip().split('\n\n'):
        r=b.split('\n'); assert len(r) in (7,11),(r[0],len(r))
        i,at,w=[x.strip() for x in r[0].split('|')]; assert w in W,i
        p=dict(id=i,at=at,work=w,no=r[1][1:] if r[1][0]=='@' else None,src=r[2],loc=dict(zip(L,place(at,w,r[1]))),**dict(zip(L,r[3:7])))
        if len(r)==11: p['note']=dict(zip(L,r[7:11]))
        P.append(p)
    return P
if __name__=='__main__':
    P=read()
    for p in P:
        for l in L:
            for s in p[l].split('/'):
                if (len(s) if l!='en' else len(s)/2.1)>17: print('줄이 김',p['id'],l,s)
    (D/'pages.json').write_text(json.dumps(P,ensure_ascii=False,indent=1),'utf8',newline='\n')
    A=D.parent/'android/app/src/main/assets'; A.mkdir(parents=True,exist_ok=True)
    (A/'pages.json').write_text(json.dumps(dict(works=W,pages=[{k:v for k,v in p.items() if k not in('at','no')} for p in P]),ensure_ascii=False,separators=(',',':')),'utf8',newline='\n')
    from collections import Counter; print(len(P),'편',dict(Counter(p['work'] for p in P)))
