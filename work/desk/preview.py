from pathlib import Path
from version import tag
s=Path('outputs/TS18-Desk.html').read_text(encoding='utf8')
data=Path('work/maps/road-test.json').read_text(encoding='utf8')
header="""<script>
let demoBand=0,demoIndex=0
function demoRadio(key=''){
 if(!radio)return
 if(key==='radioBand'){demoBand=(demoBand+1)%3;demoIndex=0}
 const list=[[8800,8870,9030,9190,9270,9370,9490,9660,9810,10010,10230,10710,10790],[9490,9660,9810,10010,10230,10710,10790],[576,639,729,891,972]][demoBand]
 if(key.endsWith('Next'))demoIndex=(demoIndex+1)%list.length
 if(key.endsWith('Prev'))demoIndex=(demoIndex+list.length-1)%list.length
 if(key.startsWith('station:'))demoIndex=list.indexOf(+key.slice(8))
 radioData([demoBand,list[demoIndex],list])
}
let testTrack=0,testPlay=true,trialMode=false,waiting=false
const demoApps=['地图','蓝牙','电话','收音机','音效','车载设置'].map((name,i)=>[String(i),name,i===0||i===4])
window.Vehicle={
getPrefs:()=>localStorage.getItem('preview14')||'{}',savePrefs:x=>{localStorage.setItem('preview14',x);return true},
apps:()=>launcherReady([demoApps.slice(),['0','1','2','3','4']]),
manage:(id,remove)=>{
 const index=demoApps.findIndex(item=>item[0]===id)
 if(index<0)return
 const [,label,allowed]=demoApps[index]
 if(!remove){alert(label+' · '+(allowed?'用户应用':'系统应用')+'（电脑示例）\\n车机上会打开 Android 应用详情，可查看权限和存储。');return}
 if(allowed&&confirm('模拟卸载「'+label+'」？仅从本次预览移除，重新打开后恢复。')){
  demoApps.splice(index,1);Vehicle.apps()
 }
},
icons:ids=>{for(const id of JSON.parse(ids)){
 const shell=document.createElement('div');shell.innerHTML=icon(+id,'demo')
 const svg=shell.querySelector('svg');svg.setAttribute('xmlns','http://www.w3.org/2000/svg')
 const img=new Image()
 img.onload=()=>{const c=document.createElement('canvas');c.width=c.height=128;c.getContext('2d').drawImage(img,0,0,128,128);appIconReady([id,c.toDataURL().split(',')[1]])}
 img.src='data:image/svg+xml;charset=utf-8,'+encodeURIComponent(svg.outerHTML)
}},

launch:id=>{closeSheet();Car.open(+id)},
action:key=>{if(/^(radio|station|preset)/.test(key))demoRadio(key);else if(key==='answer')callEvent([2,'测试来电']);else if(key==='hang')callEvent([0,'']);else alert('电脑回放中不执行车机指令')}
}
window.Car={
open:i=>{if(i===1||i===3){audioSource([i===1?8:1]);demoRadio()}else if(i===2)callEvent([1,'测试来电']);else if(i===0)centerMap();else alert('电脑回放中不启动原厂应用')},
transport:k=>{if(k==='toggle')testPlay=!testPlay;else{testTrack+=k==='next'?1:-1;ts=0}mockMedia()},
loadMix:()=>localStorage.getItem('previewMix')||'{}',saveMix:x=>{localStorage.setItem('previewMix',x);return true}}
</script>"""
tail="""
<script>
document.title='TS18 RELEASE_TAG · 阿德莱德离线回放'
document.body.classList.remove('vehicle')
const limits=LIMIT_SAMPLES
let driving=true,signal=true,distance=0,ts=58
const route=[[-44,554],[-48,496],[-56,336],[-61,260],[-65,193],[-72,175],[-81,161],[-121,101],[-130,77],[-135,0],[-133,-49],[-118,-84],[-97,-127],[-89,-148],[-91,-196],[-95,-265],[-104,-421],[-110,-530]]
function replayFix(){
 if(!signal){position([null,null,null,null,'等待 GPS 定位']);return}
 let y=536-distance*16.1,j=1;while(j<route.length-1&&y<route[j][1])j++
 let [a,b]=route[j-1],[g,h]=route[j],x=a+(g-a)*(y-b)/(h-b)
 position([-34.9285-y/111320,138.6007+x/(111320*Math.cos(-34.9285*Math.PI/180)),driving?40:0,Math.atan2(g-a,b-h)*180/Math.PI,'等待路网',6,driving?limits[distance]:0])
}
function mockMedia(){
 if(waiting){receive(null);return}
 let [t,a,l,lines]=tracks[(testTrack%3+3)%3]
 receive([t,a,lines[Math.floor(ts/5)%3].join('　'),1000*(ts%l),1000*l,testPlay&&!calling])
}
// Synthetic spectrum exists only in this desktop replay.
setInterval(()=>{if(!waiting&&testPlay&&!radio&&!calling)useFFT(Array.from({length:64},(_,i)=>Math.round(14+13*Math.sin(i*.31+performance.now()/180))))},80)
toolbar=()=>{
 $('nav').innerHTML='<b>限速回放 · Adelaide CBD</b>'
 for(const [t,fn] of [[driving?'停车':'行驶',()=>driving=!driving],[signal?'失去定位':'恢复定位',()=>signal=!signal],['昼夜',()=>{options.theme='auto';illumination(night?'day':'night')}],['来电',()=>callEvent([calling?0:1,'测试来电'])],[waiting?'恢复音乐':'断开蓝牙',()=>{waiting=!waiting;audioSource([8]);mockMedia()}],['音源',()=>{audioSource([radio?8:1]);demoRadio()}],['设置',()=>app(5)]]){
 const b=document.createElement('button');b.textContent=t;b.onclick=()=>{fn();replayFix();toolbar()};$('nav').append(b)}
}
function size(){const k=Math.min(innerWidth/1280,1,(innerHeight-$('nav').offsetHeight-6)/720);$('section').style.width=1280*k+'px';$('section').style.height=720*k+'px';main.style.transform='scale('+k+')'}
$('footer').style.display='none'
Vehicle.apps();toolbar();audioSource([8]);roadData(ROAD_DATA);replayFix();mockMedia();onresize=size;size()
setInterval(()=>{if(driving&&signal)distance=(distance+1)%limits.length;replayFix();if(testPlay&&!radio&&!calling)ts++;mockMedia();health([2,true,true,'离线回放',ts,ts,0,'',night?'night':'day',selectedSource,true,false])},1000)
</script>""".replace("RELEASE_TAG",tag).replace('ROAD_DATA',data).replace('LIMIT_SAMPLES',Path('work/maps/limit-samples.json').read_text(encoding='utf8'))
Path('outputs/TS18-Adelaide.html').write_text(s.replace('<script>',header+'<script>',1).replace('</html>',tail+'</html>'),encoding='utf8')

