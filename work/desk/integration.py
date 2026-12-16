from pathlib import Path
import json
import zipfile
s=zipfile.ZipFile('outputs/TS18-Desk.apk').read('assets/index.html').decode('utf8')
roads=Path('work/maps/road-test.json').read_text(encoding='utf8')
mock="""<script>
window.errors=[];window.onerror=(m,url,line)=>{errors.push(m);document.title='ERROR '+line+' '+errors[0]}
let commands=[],prefs='{}';window.Vehicle={getPrefs:()=>prefs,savePrefs:v=>{prefs=v;return true},apps:()=>appsReady([['demo/demo.A','测试入口'],['demo/demo.B','<button>']]),launch:id=>commands.push(id),action:key=>commands.push(key)}
window.Car={open:i=>commands.push(i),transport:key=>commands.push(key),loadMix:()=>'{}',saveMix:()=>true}
</script>"""
test="""
<script>
const check=(v,key)=>{if(!v)throw Error(key)}
const sample=ROADS
function replay(){
 function fits(el){
  const box=el.getBoundingClientRect()
  return box.width>0&&box.left>=-1&&box.top>=-1&&box.bottom<=innerHeight+1&&box.right<=innerWidth+1
 }
 check(fits($('.dock'))&&fits($('.time'))&&fits($('#media')),'usable viewport')
 check($('.num').textContent==='–','stale')
 audioSource([8])
 receive(['沿海公路','北岸乐队','我们沿着夏天的风一路向南',102000,243000,true])
 $('.primary').click();check(commands.pop()==='toggle','bt')
 audioSource([1]);check(!$('.lyric')&&$('.ruler i').hidden&&$('.freq strong').textContent==='—','radio unavailable')
 radioData([-1,0,[],'已请求，暂无回传'])
 check($('.marks').textContent==='已请求，暂无回传','radio diagnostic')
 $('#radioRetry').click();check(commands.pop()==='radioRetry','radio retry')
 radioData([0,0,[],'等待频率']);check($('.marks').textContent==='等待频率','band alone is not frequency')
 radioData([-1,0,[8800,9030]]);check($('.presets').children.length===2,'station events before band')
 radioData([0,8800,[8800,8870,9030,9190,9270,9370]])
 check($('.freq strong').textContent==='88.00'&&$('.tuned').textContent==='88.00'&&fits($('.fm .primary')),'fm')
 $('.station').click();check(commands.pop()==='station:8800','preset')
 const many=Array.from({length:18},(_,i)=>8800+100*i)
 radioData([0,8800,[0,...many,8800,0]])
 const stations=$('.presets')
 check(stations.children.length===18&&stations.scrollWidth>stations.clientWidth*2.9,'all stations')
 check(Math.abs(stations.children[5].offsetLeft+stations.children[5].offsetWidth-stations.clientWidth)<2,'six across')
 stations.lastChild.click();check(commands.pop()==='station:10500','final station')
 radioData([0,10500,many]);check(stations.scrollLeft>0&&stations.lastChild.classList.contains('tuned'),'follow current')
 radioData([0,8800,[8800,8870,0]]);check(stations.children.length===2&&$('.stationRail').hidden,'no padding after rescan')
 $('#band').click();check(commands.pop()==='radioBand','change band')
 radioData([2,891,[]]);check($('.freq small').textContent==='kHz','am')
 receive(['Track','Artist','line',10,20,true]);$('.controls button').click();check(commands.pop()==='radioPrev','station')
 callEvent([1,'<test>']);check($('.who').firstChild.textContent==='<test>','caller')
 $('.call button:last-child').click();check(commands.pop()==='answer','answer')
 callEvent([2,'电话']);$('.hang').click();check(commands.pop()==='hang','end');callEvent([0,''])
 const entries=Array.from({length:32},(_,i)=>['demo/demo.A'+i,i===1?'<button>':'应用'+(i%10),i>0])
 const requests=[]
 Vehicle.icons=ids=>{
  for(const id of JSON.parse(ids)){
   requests.push(id);appIconReady([id,'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII='])
  }
 }
 Vehicle.apps=()=>launcherReady([entries,entries.slice(0,5).map(x=>x[0])])
 app(6);check($('#library').children.length===10&&$('#appPages').children.length===4,'drawer')
 check(fits($('#appPages'))&&fits($('#library button:last-child')),'drawer fits')
 check(requests.length===10&&$('#library img')&&!$('#library button button'),'only visible icons')
 Vehicle.manage=(id,remove)=>commands.push([id,remove])
 appMenu(entries[0]);check(!$('#appUninstall'),'system protected')
 $('#appDetails').click();check(commands.pop().join()==='demo/demo.A0,false','app info')
 appMenu(entries[1]);$('#appUninstall').click();check(commands.pop().join()==='demo/demo.A1,true','request uninstall')
 appMenu(entries[1]);$('#appPin').click();$('#dockSlots button').click()
 check(options.item0[0]===entries[1][0]&&slot(1)[0]===entries[0][0],'pin swaps occupied slot')
 options=JSON.parse(prefs);check(new Set([0,1,2,3,4].map(i=>slot(i)[0])).size===5,'unique persisted')
 options.item2=options.item0;normalizeDock();check(new Set([0,1,2,3,4].map(i=>slot(i)[0])).size===5,'repair legacy duplicate')
 options=JSON.parse(prefs)
 const originalDefaults=defaultIds
 defaultIds=['same','same','2','3','4'];options={};normalizeDock()
 check(slot(1)[0]===null&&slot(1)[1]==='添加','no arbitrary app on missing alternative')
 defaultIds=originalDefaults;options=JSON.parse(prefs)
 launcherReady([entries.slice(2),[]]);check(!shortcut(0),'missing app fallback')
 Vehicle.apps();pickSlot(0);$('#unlink').click()
 app(5);$('#carSettings').click();check(commands.pop()==='carSettings','settings action')
 app(6)
 const grid=$('#library')
 for(const [type,x] of [['pointerdown',700],['pointerup',240]])grid.dispatchEvent(new PointerEvent(type,{clientX:x,clientY:300}))
 check(appPage===1,'swipe to next page')
 grid.dispatchEvent(new PointerEvent('pointerdown'))
 $('#appPages button:last-child').click()
 check($('#library').children.length===2,'partial last page')
 $('#library button').click();check(commands.pop()==='demo/demo.A30','launch exact component')
 for(let i=0;i<5;i++){
  systemPage('dock');document.querySelectorAll('#dockSlots button')[i].click()
  $('#appPages button:nth-child(2)').click();$('#library button:nth-child(2)').click()
  const tile=document.querySelectorAll('.dock .app')[i]
  check(tile.querySelector('img')&&tile.firstChild.dataset.component==='demo/demo.A11','native shortcut')
  check(JSON.parse(prefs)['item'+i][0]==='demo/demo.A11'&&!prefs.includes('base64'),'stored component only')
  options=JSON.parse(prefs);iconCache.clear();realDock()
  check(document.querySelectorAll('.dock .app')[i].querySelector('img'),'cold dock restore')
  app(i);check(commands.pop()==='demo/demo.A11','custom')
  pickSlot(i);check($('#library .assigned')&&!$('#unlink').hidden,'selection')
  $('#unlink').click();app(i);check(commands.pop()===([2,4].includes(i)?entries[i][0]:i),'reset')
 }
 app(5);$('.sysbody button').click();check($('#carMix label')!==null,'mixer');homeAction()
 check(!$('#signals'),'no status banner')
 illumination(['night']);check(night,'lamp');illumination(['day']);check(!night,'day')
 options.theme='day';illumination(['night']);check(!night,'manual day')
 options.theme='auto';illumination('manual');check(night,'resume auto');illumination(['day'])
 // A short east-west road with a known midpoint. Check its projected
 // centerline, both sides, and the position marker independently of the cache.
 {
  const oldNorth=north,ctx=$('#roads').getContext('2d')
  const alpha=(x,y)=>{
   const c=ctx.canvas,w=c.wide?1280:840,h=c.wide?720:632
   return ctx.getImageData(Math.floor(x*c.width/w),Math.floor(y*c.height/h),1,1).data[3]
  }
  north=false
  roadData([-35,138.558,[[2,'Side','',0,60,0,60,20,60,60,60,100,60],[3,'Main','A1',20,-90,110,-90],[0,'Town','',120,135]]])
  position([-35,138.558,20,0,'',5,50])
  const names=roadCache.labels
  check(names.map(v=>v.s).join(',')==='A1,Town,Main,Side','label priority')
  check(names[3].mid.map(v=>v.x).join(',')==='40,80,10','longest segment first with stable ties')
  position([-35.00005,138.558,20,44,'',5,50])
  check(roadCache.labels===names,'reuse projected candidates')
  roadData([-35,138.558,[[1,'','',70,110,270,110]]])
  for(const [speed,z] of [[20,1.05],[60,.71],[90,.47]]){
   for(const [e,b] of [[0,0],[20,90],[45,171],[120,270],[205,322]]){
    position([-35,138.558+e/(111320*Math.cos(35*Math.PI/180)),speed,b,'',5,0])
    const a=b*Math.PI/180,sn=Math.sin(a),cs=Math.cos(a)
    const verifyLine=()=>{
     const x=397+panX+z*((170-e)*cs+110*sn),y=316+panY+z*(110*cs-(170-e)*sn)
     check(alpha(x,y)>180&&alpha(x+7*sn,y+7*cs)===0&&alpha(x-7*sn,y-7*cs)===0,'road projection '+[speed,e,b])
     check(alpha(397+panX,316+panY)===255,'car position')
     const cv=ctx.canvas,m=$('#map').getBoundingClientRect(),box=$('.compass').getBoundingClientRect()
     const cx=(box.left+box.width/2-m.left)*1280/m.width,cy=(box.top+box.height/2-m.top)*720/m.height
     check(Math.abs(cx-72)<1&&Math.abs(cy-548)<1,'compass hit target '+cx+','+cy)
     const [r,g]=ctx.getImageData(Math.floor((cx-11*sn)*cv.width/(cv.wide?1280:840)),Math.floor((cy-11*cs)*cv.height/(cv.wide?720:632)),1,1).data
     check(r>220&&g<100&&$('.compass').title==='车头朝上','north indicator '+b)
    }
    verifyLine()
    panX=28;panY=12;renderRoads();verifyLine();centerMap()
   }
  }
  roadData([-35,138.558,[]])
  check(!alpha(397+.47*(-35*Math.cos(322*Math.PI/180)+110*Math.sin(322*Math.PI/180)),316+.47*(110*Math.cos(322*Math.PI/180)+35*Math.sin(322*Math.PI/180))),'old road cleared')
  position([null,null,null,null,''])
  check(!alpha(397,316),'lost fix hides marker')
  const gps=(m,v,b,t,age=0,valid=true)=>position([-35+m/111320,138.558,v,b,'',5,60,null,null,t,age,valid])
  const close=(v,n)=>Math.abs(v-n)<.001
  gps(0,36,0,1000);gps(10,36,0,2000)
  check(follow&&followFrame&&follow.interval===frameBudget,'moving')
  const actual=fix.slice()
  const atTime=ms=>(cameraAt(follow.start+ms).lat+35)*111320
  check(close(atTime(500),15)&&close(atTime(3000),20),'bounded projection')
  check(fix.join()===actual.join()&&$('.limit').textContent==='60','real fix retained')
  follow.start-=1000
  gps(21,36,359,3000)
  check(close(atTime(0),20)&&close(atTime(500),26),'small correction')
  gps(31,36,1,4000)
  check(Math.abs(follow.turn)<=3,'shortest rotation')
  gps(42,54,75,5000)
  check(follow.accel===3&&follow.interval===frameBudget&&follow.correctMs===180,'turn and acceleration')
  follow.start-=1000  // Let the preceding turn finish before the next 1 Hz sample.
  gps(46,4,72,6000)
  check(follow.accel<0&&follow.horizon<200&&follow.interval===frameBudget,'bounded braking')
  gps(47,0,72,7000);gps(49,0,72,8000)
  check(!follow&&!followFrame&&close((fix[0]+35)*111320,47),'stop drift')
  gps(97,0,72,9000)
  check(pendingJump&&fix[9]===8000&&!$('.limit').textContent,'outlier held')
  gps(47,0,72,10000)
  check(!pendingJump&&fix[9]===10000,'normal recovery')
  gps(97,0,72,11000);gps(98,0,72,12000)
  check(fix[9]===12000&&!pendingJump,'confirmed jump')
  gps(102,22,0,13000,650);check(!follow,'stale fix')
  gps(108,22,0,14000,0,false);check(!follow,'stale heading')
  gps(114,22,0,15000);check(followFrame,'resume')
  centerMap();check(!follow&&!followFrame,'manual interrupt')
  gps(120,22,0,16000);position([null,null,null,null,''])
  check(!follow&&!followFrame&&!alpha(397,316),'dropout clears motion')
  north=oldNorth
 }
 audioSource([8]);roadData(sample)
 const path=sample[2].find(w=>w[1]==='Marion Road'&&w[2]==='A14'&&Math.abs(w[3])<350&&Math.abs(w[4])<350)
 const brg=Math.atan2(path[5]-path[3],path[4]-path[6])*180/Math.PI
 const a=[-35-path[4]/111320,138.558+path[3]/(111320*Math.cos(-35*Math.PI/180)),59,brg,'匹配中',8]
 position(a);check($('.num').textContent==='59','speed');check($('.road').style.display==='none','no road pill')
 panX=80;renderRoads();check($('.road').style.display!=='none','recenter');$('.road').click()
 check(!panX&&$('.road').style.display==='none','centered')
 position([...a,60]);check($('.limit').textContent==='60'&&getComputedStyle($('.limit')).visibility==='visible','sign')
 position([...a,110]);check($('.limit').textContent==='110','three')
 for(const [speed,limit] of [[0,0],[33,50],[99,100],[100,100],[110,110],[128,130],[188,120]]){
  position([a[0],a[1],speed,...a.slice(3),limit]);sizeReadouts()
  const box=q=>$(q).getBoundingClientRect(),card=box('.speed'),digits=box('.num'),unit=box('.unit'),sign=box('.limit')
  const scale=card.width/458
  check(digits.left-card.left>=24*scale&&digits.top-card.top>30*scale&&card.bottom-digits.bottom>30*scale,'speed padding '+speed)
  check(unit.left>digits.right&&sign.left-unit.right>18*scale&&card.right-sign.right>26*scale,'speed row '+speed)
  if(limit){
   const range=document.createRange();range.selectNodeContents($('.limit'))
   check(range.getBoundingClientRect().width<sign.width*.65,'limit padding '+limit)
  }
 }
 position([...a,0]);check(!$('.limit').textContent&&getComputedStyle($('.limit')).visibility==='hidden','unknown')
 position([...a,60])
 const old=north;$('.compass').click();check(north!==old&&dial.north===north&&(!north||dial.rad===0),'north');$('.compass').click()
 position([null,null,null,null,'等待定位']);check($('.num').textContent==='–','lost');check(!$('.limit').textContent&&getComputedStyle($('.limit')).visibility==='hidden','lost limit')
 position([null,null,null,null,'等待 GPS',null,0,sample[0],sample[1]]);check(roadCache&&$('.num').textContent==='–'&&!$('.limit').textContent,'static map')
 position(a);health([2,true,true,'回放样本',12,10,0,'','day',8,true,false])
 receive(['沿海公路','北岸乐队','我们沿着夏天的风一路向南',102000,243000,true])
 check($('.title').firstChild.textContent==='沿海公路'&&$('.title small').textContent==='北岸乐队','identity')
 check($('.stamp span').textContent==='01:42'&&$('.stamp span:last-child').textContent==='04:03','stamp')
 check(Math.abs(parseFloat($('.progress div').style.width)-100*102/243)<.3,'position')
 const longTrack=['长标题'.repeat(22),'多位歌手'.repeat(20),'短句',5000,200000,true]
 receive(longTrack);check(titleMoves.size===2,'title and artist overflow')
 const firstMove=titleMoves.values().next().value
 receive([...longTrack.slice(0,3),6000,200000,true]);check(titleMoves.values().next().value===firstMove,'keep scroll')
 receive([...longTrack.slice(0,5),false]);check(firstMove.playState==='running'&&firstMove.effect.getTiming().direction==='normal','forward scroll')
 const frames=firstMove.effect.getKeyframes()
 check(frames.length===4&&frames[2].transform===frames[3].transform&&frames[2].computedOffset<1,'hold end')
 receive(null);check($('.title small').textContent==='请在手机上播放音乐'&&titleMoves.get($('.title small'))?.playState==='running','waiting scroll')
 receive(['短歌','歌手','短句',5000,200000,true]);check(!titleMoves.size,'short labels stay still')
 const samples=Array(64).fill(20)
 useFFT(samples);check(!!barRAF,'bar scheduled')
 const queued=barRAF
 for(let i=0;i<40;i++)useFFT(samples)
 check(queued===barRAF,'coalesced spectrum')
 cancelAnimationFrame(queued);barTick()
 check(!barRAF&&barDraws===1,'no free-running redraw')
 useFFT(samples);check(barRAF&&frameBudget===1000/(/Android/i.test(navigator.userAgent)?60:30),'platform frame budget')
 cancelAnimationFrame(barRAF);barTick(lastBar)
 check(barRAF&&barDraws===1,'same slot coalesced')
 const pending=barRAF
 useFFT(samples);check(barRAF===pending,'one pending frame')
 cancelAnimationFrame(barRAF);barTick(lastBar+frameBudget+.01)
 check(barDraws===2&&!barRAF,'next slot draws')
 // Drive the same animation callback used by Android and check timestamps,
 // not just the average count. A skipped vsync must never cause catch-up work.
 {
  const count=barDraws
  Car.takeSpectrum=()=>JSON.stringify([...samples,80])
  position([...a,60,null,null,20000,0,true])
  position([a[0]+.00009,...a.slice(1),60,null,null,21000,0,true])
  check(follow&&followFrame,'drive active')
  const base=Math.max(lastBar,performance.now())+50
  for(const [i,slot] of [0,1,3,4,6].entries()){
   spectrumReady()
   const time=base+slot*frameBudget
   cancelAnimationFrame(followFrame);driveFrame(time)
   check(fftFrame.length===64&&fftFrame.onset===0,'native onset consumed once')
   check(lastRoadDraw===time&&lastBar===time&&barDraws===count+i+1,'paired drive frame '+i)
   cancelAnimationFrame(followFrame);driveFrame(time)
   check(barDraws===count+i+1,'no duplicate drive frame')
  }
  streamUntil=0;stopFollow();lastDriveSlot=-1;lastBar=performance.now()
  delete Car.takeSpectrum
  position(a)
 }
 const canvas=$('#media canvas'),ctx=canvas.getContext('2d')
 const pixel=(x,y)=>Array.from(ctx.getImageData(x,y,1,1).data)
 drawBars(canvas,null)
 const rimY=88-(36-5)
 const core=pixel(88,88),rim=pixel(88,rimY)
 check(core[0]>248&&core[3]===255&&rim[0]<core[0]&&rim[2]>rim[0],'porcelain center and blue rim')
 const treble=Array(64).fill(0)
 treble[42]=120
 drawBars(canvas,treble)
 check(pixel(88,rimY).join()===rim.join(),'treble leaves rim still')
 const nativeFrame=Array(64).fill(0)
 nativeFrame.onset=80
 drawBars(canvas,nativeFrame)
 check(nativeFrame.onset===0&&pixel(88,rimY-12)[0]<pixel(88,rimY)[0],'captured onset survives a quiet frame')
 drawBars(canvas,null)
 drawBars(canvas,nativeFrame)
 check(pixel(88,rimY).join()===rim.join(),'old onset cannot retrigger')
 drawBars(canvas,null)
 const kick=Array(64).fill(0)
 kick[7]=120
 drawBars(canvas,kick)
 check(pixel(88,rimY-12)[0]<pixel(88,rimY)[0],'kick expands rim')
 drawBars(canvas,null,.5)
 check(pixel(88,rimY-6)[0]<pixel(88,rimY)[0],'rim settles during pause')
 drawBars(canvas,null)
 check(pixel(88,rimY).join()===rim.join(),'resting rim restored')
 // Isolate manual radius changes from the active bass envelope.
 fftFrame=treble
 openMix()
 const control=k=>document.querySelector('#carMix label[title="'+k+'"] input')
 const mixAction=i=>document.querySelectorAll('#carMix .mixActions button')[i].click()
 const adjust=(key,value)=>{
  const field=control(key)
  field.value=value
  field.oninput()
 }
 check(control('kickSize').closest('details').open,'beat settings visible')
 check(+control('kickSize').value===12&&+control('kickDecay').value===135&&+control('kickGate').value===2,'beat defaults')
 adjust('kickSize',0)
 drawBars(canvas,kick)
 check(pixel(88,rimY).join()===rim.join(),'zero disables kick')
 adjust('kickDecay',210);adjust('kickGate',8)
 let savedOverrides
 Car.saveMix=data=>{savedOverrides=JSON.parse(data);return true}
 mixAction(2)
 check(savedOverrides.kickSize===0&&savedOverrides.kickDecay===210&&savedOverrides.kickGate===8,'persist beat controls')
 openMix();mixAction(0);mixAction(1)
 openMix()
 check(+control('kickSize').value===0&&+control('kickDecay').value===210&&+control('kickGate').value===8,'cancel reset')
 mixAction(0);mixAction(2)
 check(!Object.keys(savedOverrides).length,'reset clears overrides')
 openMix()
 check(control('autobarsrotate').checked&&+control('autobarsrotatespeed').value===25,'rotation defaults')
 const radius=control('ringradius')
 check(+radius.value===36,'radius default')
 radius.value=43;radius.oninput()
 check(pixel(88,50)[0]<pixel(88,rimY)[0],'manual radius')
 homeAction()
 check(pixel(88,rimY).join()===rim.join(),'cancel restores radius')
 fftFrame=kick;fftAt=performance.now();paint()
 check(pixel(88,rimY-12)[0]<pixel(88,rimY)[0],'live kick before pause')
 receive(['沿海公路','北岸乐队','暂停测试',102000,243000,false])
 useFFT(samples);check(!play&&!barRAF&&!fftFrame,'pause rejects audio')
 check(releaseTimer&&releaseLevel>0.7&&releaseLevel<0.75,'pause shrinks on first draw')
 releaseEnd=performance.now()+280;paint()
 check(releaseLevel>0.2&&releaseLevel<0.3,'half release')
 releaseEnd=performance.now()-1;paint()
 check(!releaseTimer&&!releaseLevel,'release sleeps')
 check(pixel(88,rimY).join()===rim.join(),'pause restores rim')
 illumination(['night'])
 const dark=pixel(88,88)
 check(dark[0]<20&&dark[2]>dark[0]&&dark[3]>150,'night navy when paused')
 illumination(['day'])
 check(pixel(88,88).join()===core.join()&&!barRAF,'restore day without audio')
 receive(['下一首','另一位','',0,200000,false])
 check($('.lyric').textContent===''&&$('.stamp span').textContent==='00:00'&&$('.title small').textContent==='另一位','switch')
 receive(['下一首','另一位','新词',8000,200000,true])
 check($('.lyric').textContent==='新词','lyric')
 useFFT(samples);stopSpectrum();useFFT(samples)
 check(!play&&!barRAF,'stalled clock')
 receive(null);useFFT(samples);check(!barRAF&&!play&&$('.stamp span').textContent==='--:--','disconnect')
 check(!errors.length,errors.join(','))
 document.title='PASS real roads and media'
}
replay()
</script>
""".replace('ROADS',roads)
Path('work/classes/replay.html').write_text(s.replace('<script>',mock+'<script>',1).replace('</body>', '')+test,encoding='utf8')

