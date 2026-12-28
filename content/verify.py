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
    s=html.unescape(s); s=re.sub(r'<ref.*?</ref>|<!--.*?-->|<[^>]+>','',s,flags=re.S)
    s=re.sub(r'-\{(.*?)\}-',r'\1',s); s=re.sub(r"\{\{\*\|.*?\}\}",'',s)
    s=re.sub(r'\{\{另\|([^|}]*)\|[^}]*\}\}',r'\1',s)   # 이체자는 앞의 것
    s=unicodedata.normalize('NFKC',s).lower()
    return ''.join(c for c in s if unicodedata.category(c)[0] in 'LN')
if __name__=='__main__':
    if len(sys.argv)>1:
        for k in S:
            for i,l in enumerate(text(k).split('\n')):
                if sys.argv[1].lower() in l.lower(): print(k,i,l.strip()[:300])
        sys.exit()
    P=json.loads((D/'pages.json').read_text('utf8')); N={k:norm(text(k)) for k in {p['at'] for p in P}}
    bad=[p for p in P if norm(p['src']) not in N[p['at']]]
    for p in bad: print('원전에 없음',p['id'],p['at'],p['src'])
    for p in P:
        for l in ('ko','en','ja','zh'):
            assert p[l] and p['loc'][l] and p['note'][l],(p['id'],l)
    assert len({p['id'] for p in P})==len(P)
    print(f'{len(P)}편 가운데 {len(P)-len(bad)}편이 원전과 일치'); sys.exit(bool(bad))
