"""Keep the last original Record export intact. Apply scoped edits to a new page."""
from pathlib import Path
import os, sys, hashlib, json
root=Path(__file__).resolve().parents[2]
os.chdir(root)
sys.path.insert(0,str(root/'work'))
from build_android import build
desk=Path('work/desk')
def read(name):return (desk/name).read_text(encoding='utf8')
bar_ranges=dict(audiocount=[24,128],barwidth=[1,12],barheight=[0,100],baropacity=[10,100],resposive=[0,100],ringradius=[28,64],autobarsrotatespeed=[-60,60])
beat_defaults=dict(kickSize=12,kickDecay=135,kickGate=2)
beat_ranges=dict(kickSize=[0,14],kickDecay=[40,450],kickGate=[0,30])
def defaults():
    d=json.loads(read("drive.json"))
    if (desk/"mix-default.json").is_file():
        saved=json.loads(read("mix-default.json"))
        bounds=json.loads(read("workshop/ranges.json"))
        profile=json.loads(read("workshop/profile.json"))
        bounds.update(bar_ranges)
        bounds.update(beat_ranges)
        profile.update(beat_defaults)
        profile["ringradius"]=52
        for k,v in saved.items():
            if k not in profile or type(v)!=type(profile[k]) or (k in bounds and not bounds[k][0]<=v<=bounds[k][1]):
                raise ValueError(f"Invalid mixer setting: {k}={v}")
        d.update(saved)
    result={k:d[k] for k in ('audiocount','barwidth','barheight','baropacity','resposive')}
    result.update(ringradius=d.get('ringradius',52),autobarsrotate=d.get('autobarsrotate',True),autobarsrotatespeed=d.get('autobarsrotatespeed',18))
    result.update({key:d.get(key,value) for key,value in beat_defaults.items()})
    return json.dumps(result)
def visualizer():
    return read('visualizer.js').replace('/* DRIVE */{}',defaults())
def record():

    original=Path('outputs/TS18-Record.html')
    assert hashlib.sha256(original.read_bytes().replace(b'\r\n',b'\n')).hexdigest()==ORIGINAL_HASH, 'Review new Record export before applying patches'
    return original.read_text(encoding='utf8')
ORIGINAL_HASH='aff986cf561347abc2c4bfc6f5fac76ff52d0d9607db70df351381b63679554a'
def typography():
    from base64 import b64encode
    css=read("type.css")
    for key,font in [("INTER","Inter"),("HAN","NotoSansSC")]:
        css=css.replace(key+"_DATA",b64encode((desk/"fonts"/(font+".woff2")).read_bytes()).decode())
        css+="/*"+read("fonts/"+font.lower()+"-OFL.txt")+"*/"
    return css
def page(mixer=True):
    s=record()
    def patch(a,b):
        nonlocal s
        assert s.count(a)==1,a
        s=s.replace(a,b)
    patch(next(line for line in s.splitlines() if 'dataset.verse' in line)," fitLine((song===0&&verse===tracks[0][3][1])?verse.join('　'):verse[Math.floor(sec/4)%2],play,String(song))")
    # Keep the compass but avoid building the throwaway mock road SVG on Android.
    patch('function map(){','function map(){if(!inCar){')
    patch("$('.compass').innerHTML=", "}\n$('.compass').innerHTML=")
    patch('</style>',typography()+read('record.css')+read('system.css')+'</style>')
    patch(s[s.index('let artOn='):s.index('const [name,artist,len]=tracks[song]')],read('language.js')+'\n'+visualizer()+'\nconst still=false\n'+read('display.js')+'\n'+read('navigation.js')+'\n'+read('system.js')+'\nfunction media(){\n')
    patch('<div class="title">${name}<small>', '<div class="title"><b>${name}</b><small>')
    patch('${record()}','<div class="deck"><canvas width="176" height="176"></canvas></div>')
    patch(s[s.index("if($('.record')){"):s.index('updateProgress()\n}\nfunction skip')],'setAnimation()\n')
    patch("""+'</div><div>'+btn(artOn?'有封面':'无封面','artOn=!artOn;app(1)',artOn)""",'')
    patch('fit();map();orient(false);media();dock();toolbar()','if(inCar)play=false;fit();map();if(!inCar)orient(false);media();if(!inCar){dock();toolbar()}if(inCar)applyCar()')
    patch('updateProgress()\n}\nfunction skip','if(!inCar)updateProgress()\n}\nfunction skip')
    patch('setInterval(()=>{if(calling===2)','if(!inCar)setInterval(()=>{if(calling===2)')
    patch('}蓝牙</div></div>', '}'+chr(36)+"{lang('蓝牙','Bluetooth')}</div></div>")
    for zh,en in [('上一曲','Previous track'),('下一曲','Next track'),('播放或暂停','Play or pause')]:
        s=s.replace('aria-label="'+zh+'"','aria-label="'+chr(36)+"{lang('"+zh+"','"+en+"')}"+'"')
    if mixer:
        groups="const groups=[['鼓点',{kickSize:'放大幅度 (px)',kickDecay:'回落时间 (ms)',kickGate:'触发门槛'}],['频谱条',{audiocount:'条数',barwidth:'条宽',barheight:'条高',baropacity:'不透明度',resposive:'响应速度'}],['内圈与旋转',{ringradius:'内圈半径 (px)',autobarsrotate:'自动旋转',autobarsrotatespeed:'转速 (°/秒)'}]]"
        ranges={**bar_ranges,**beat_ranges}
        setup=read('mixer.js').replace('/* GROUPS */',groups).replace('/* RANGES */{}',json.dumps(ranges))
        patch(' apply(props)',setup)
        patch('</style>',read('mixer.css')+'</style>')
    return s
if __name__=='__main__':
    result=page()
    Path('outputs/TS18-Desk.html').write_text(result,encoding='utf8')
    live=result.replace('<span class="num">58</span>','<span class="num">–</span>').replace('<div class="limit" aria-label="示例限速 60">60','<div class="limit" style="visibility:hidden" aria-label="限速">')
    live=live.replace('<script>',"""<script>
document.querySelector("main").style.visibility="hidden";
setTimeout(()=>{if(!window.deskLoaded)document.body.innerHTML=(typeof Vehicle!=="undefined"&&Vehicle.english&&Vehicle.english())?'<p>Launcher failed to start.</p><button onclick="Vehicle.action(&quot;homes&quot;)">Choose default launcher</button>':'<p>桌面启动失败，请使用系统默认桌面设置返回原厂桌面。</p><button onclick="Vehicle.action(&quot;homes&quot;)">打开默认桌面设置</button>'},8000)
""",1).replace("if(inCar)applyCar()","if(inCar&&typeof Vehicle!=='undefined'){applyCar();window.deskLoaded=true;main.style.visibility='visible'}")
    from region import prepare
    region=prepare()
    build('desk','TS18-Desk',[*desk.glob('*.java'),'work/probe/CloudCaption.java',region],live)