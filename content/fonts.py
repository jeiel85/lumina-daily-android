"""앱에 넣을 글꼴을 쓰는 글자만 남겨 만든다. Noto Serif 는 OFL 1.1 이라 넣고 줄여도 된다.
   python content/fonts.py <NotoSerifKR-VF.ttf 와 NotoSerifJP-VF.ttf 가 있는 폴더>"""
import io,re,sys
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools import subset
R=Path(__file__).parent.parent; O=R/'android/app/src/main/assets/fonts'; O.mkdir(parents=True,exist_ok=True)
used=set((R/'android/app/src/main/assets/pages.json').read_text('utf8'))|set((R/'android/app/src/main/java/com/jeiel85/luminadaily/Words.kt').read_text('utf8'))
used|=set(map(chr,range(32,127)))|set('월화수목금토일요년一二三四五六七八九十月火水木金土曜日年…‘’“”·—한국어日本語简体中文')
hangul=set(bytes([a,b]).decode('euc-kr') for a in range(0xb0,0xc9) for b in range(0xa1,0xff))   # 예전 기록에 쓰일 수 있는 흔한 한글
for name,file,wght,chars in [(f'{l}_{n}',f'NotoSerif{l.upper().replace("KO","KR").replace("JA","JP")}-VF.ttf',w,used|(hangul if l=='ko' else set())) for l in('ko','ja') for n,w in(('regular',400),('semibold',600))]:
    f=TTFont(Path(sys.argv[1])/file); print(name,f['name'].getDebugName(13))
    o=subset.Options(); o.layout_features=['*']; o.name_IDs=['*']; o.hinting=False
    s=subset.Subsetter(o); s.populate(unicodes=map(ord,chars)); s.subset(f)
    instantiateVariableFont(f,{'wght':wght},inplace=True); f.save(O/f'{name}.ttf'); print((O/f'{name}.ttf').stat().st_size//1024,'KB')
