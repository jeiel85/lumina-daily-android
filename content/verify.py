"""앱에 싣는 원문이 공개된 원전에 글자 그대로 있는지 대조한다.
   python content/verify.py          받아 둔 원전으로 대조(없으면 받는다)
   python content/verify.py 말        그 말이 든 줄을 원전에서 찾는다"""
import html,json,re,sys,time,unicodedata,urllib.parse,urllib.request
from pathlib import Path
sys.stdout.reconfigure(encoding='utf8')
D=Path(__file__).parent; C=D.parent/'build/sources'; C.mkdir(parents=True,exist_ok=True)
S=json.loads((D/'sources.json').read_text('utf8'))
def text(key):
    f=C/f'{key}.txt'
    if f.exists(): return f.read_text('utf8')
    kind,name=S[key].split(':',1)
    url=f'https://www.gutenberg.org/cache/epub/{name}/pg{name}.txt' if kind=='g' else f'https://{kind}.wikisource.org/w/index.php?action='+('render' if kind=='ko' else 'raw')+'&title='+urllib.parse.quote(name)
    for wait in (2,15,30):
        time.sleep(wait)
        try:
            t=urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'text-check/1.0'}),timeout=30).read().decode('utf8')
            f.write_text(t,'utf8'); return t
        except urllib.error.HTTPError as e:
            if e.code!=429: raise SystemExit(f'{key}: {e} {url}')
    raise SystemExit(f'{key}: 요청 제한')
def norm(s):
    s=html.unescape(s); s=re.sub(r'\[\d+\]','',s); s=re.sub(r'<ref.*?</ref>|<!--.*?-->|<[^>]+>','',s,flags=re.S)
    s=re.sub(r'-\{(.*?)\}-',r'\1',s); s=re.sub(r"\{\{\*\|.*?\}\}",'',s)
    s=re.sub(r'\{\{另\|([^|}]*)\|[^}]*\}\}',r'\1',s)   # 이체자는 앞의 것
    s=unicodedata.normalize('NFKC',s).lower()
    return ''.join(c for c in s if unicodedata.category(c)[0] in 'LN')
CN='〇一二三四五六七八九'
def han(t):
    if '十' in t: a,b=t.split('十'); return (CN.index(a) if a else 1)*10+(CN.index(b) if b else 0)
    return int(''.join(str(CN.index(c)) for c in t))
def roman(t):
    v=[dict(I=1,V=5,X=10,L=50)[c] for c in t]; return sum(-a if a<b else a for a,b in zip(v,v[1:]+[0]))
def number(p):
    """원문이 원전의 몇 번째 자리에 있는지. 번호로 자리를 적은 글만 본다."""
    t=text(p['at']).replace('\r\n','\n'); w=p['work']
    cut={'analects':r'<div id="[^"]*?之([一二三四五六七八九十]+)"','laozi':r'==([一二三四五六七八九十]+)章==','stray':r'\n\s*(\d{1,3})\s*\n','pascal':r'\n\n(\d{1,3})\n\n','epictetus':r'\n\s*([IVXL]+)\s*\n'}
    if w=='caigen':
        parts=re.split(r'\n#',t.split('==前集==')[1]); return [i for i,x in enumerate(parts) if norm(p['src']) in norm(x)]
    if w=='meditations':
        # 권은 'IV.' 한 줄, 장은 문단 머리의 '43. '
        t=t[t.index('\nI.\n'):]; b,out,part=0,[],[]
        for x in re.split(r'\n\s*\n',t):
            h=re.match(r'\s*([IVX]+)\.\s*(?:$|\n)',x); n=re.match(r'\s*(\d{1,2})\. ',x)
            if h and roman(h[1])==b+1: b+=1; part.append([f'{b}.1','']); x=x[h.end():]
            if n and part: part.append([f'{b}.{n[1]}',''])
            if part: part[-1][1]+=x+'\n'
        return [k for k,x in part if norm(p['src']) in norm(x)]
    if w=='pascal': t=t[t.rindex('SECTION I\n'):]; t=re.sub(r'\[\d+\]','',t)
    m=list(re.finditer(cut[w],t)); out=[]
    for a,b in zip(m,m[1:]+[None]):
        if norm(p['src']) in norm(t[a.end():b.start() if b else len(t)]): out.append(int(a[1]) if a[1].isdigit() else roman(a[1]) if a[1].isascii() else han(a[1]))
    return out
if __name__=='__main__':
    if len(sys.argv)>1:
        for k in S:
            for i,l in enumerate(text(k).split('\n')):
                if sys.argv[1].lower() in l.lower(): print(k,i,l.strip()[:300])
        sys.exit()
    P=json.loads((D/'pages.json').read_text('utf8')); N={k:norm(text(k)) for k in {p['at'] for p in P}}
    bad=[p for p in P if norm(p['src']) not in N[p['at']]]
    for p in P:
        if p not in bad and p['work'] in ('analects','laozi','caigen','stray','pascal','epictetus','meditations'):
            n=number(p); no=p['no'] or '.'.join(re.findall(r'\d+',p['loc']['en'])[-2 if p['work']=='meditations' else -1:])
            if no not in map(str,n): print('번호가 다름',p['id'],no,'→',n); bad.append(p)
    for p in bad: 
        if norm(p['src']) not in N[p['at']]: print('원전에 없음',p['id'],p['at'],p['src'])
    for p in P:
        for l in ('ko','en','ja','zh'):
            assert p[l] and p['loc'][l] and p.get('note',{l:1})[l],(p['id'],l)
    assert len({p['id'] for p in P})==len(P)
    print(f'{len(P)}편 가운데 {len(P)-len(bad)}편이 원문과 번호까지 원전과 일치'); sys.exit(bool(bad))
