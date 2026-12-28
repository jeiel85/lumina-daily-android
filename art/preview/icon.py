"""art/icon-1024.png → 앱 아이콘 (node art/preview/shoot.mjs <png> icon.html art/icon-1024.png 다음에)"""
from PIL import Image,ImageDraw
im=Image.open('art/icon-1024.png').convert('RGB');R='android/app/src/main/res/'
im.resize((432,432),Image.LANCZOS).save(R+'drawable-nodpi/ic_art.webp',quality=92)
vis=im.crop((171,171,853,853))      # 어댑티브 아이콘은 가운데 72/108 만 보인다
for d,n in dict(mdpi=48,hdpi=72,xhdpi=96,xxhdpi=144,xxxhdpi=192).items():
    for name in('ic_launcher','ic_launcher_round'):
        m=Image.new('L',(n*4,n*4),0);ImageDraw.Draw(m).rounded_rectangle((0,0,n*4-1,n*4-1),n*4*(.5 if 'round' in name else .2),255)
        o=vis.resize((n,n),Image.LANCZOS).convert('RGBA');o.putalpha(m.resize((n,n),Image.LANCZOS));o.save(R+f'mipmap-{d}/{name}.png')
