let callTimer=0
let options={},healthData=[],appsList=[],editing=-1,selectedSource=-1,vehicleClock=0
function saveOptions(){if(!Vehicle.savePrefs(JSON.stringify(options)))alert('保存失败')}
function illumination(value){
 const before=night
 // Vehicle.push wraps even one argument in a JSON array.
 if(Array.isArray(value))value=value[0]
 if(value==='night'||value==='day')options.lamp=value
 const theme=options.theme||'auto'
 night=theme==='auto'?String(options.lamp)==='night':theme==='night'
 main.classList.toggle('night',night)
 if(before!==night){renderRoads();if(!radio)setAnimation()}
}
function health(data){
 healthData=data
 const [bt,wifi,bound,status,packets,fixes,errors,problem,light,source,fft,auto,tuner]=data
 const diagnostic=$('#diagnostic')
 if(diagnostic){
  const text='蓝牙 '+(bt===2?'已连接':bt<0?'未知':'未连接')+'　Wi-Fi '+(wifi?'已连接':'未连接')+'　GPS '+(fix&&fix[0]!=null?'已定位':'等待')
  diagnostic.textContent=[text,'原厂服务 '+(bound?'在线':'未连接')+'　音源 '+source+'　灯光 '+light+(source===1&&tuner?'　收音机 '+tuner:''),'媒体包 '+packets+'　定位次数 '+fixes+'　频谱 '+(fft?'运行':'未启用'),'接口错误 '+errors+'　'+problem,status].join('\n')
 }
 if($('#mapStatus'))$('#mapStatus').textContent=status
 if($('#autoMap'))$('#autoMap').textContent='每周自动更新路网和限速 · '+(auto?'开':'关')
}
let appIndex=new Map(),defaultIds=[],appPage=0,inventoryReady=false
const iconCache=new Map(),pendingIcons=new Set()
function launcherReady([items,defaults,refreshIcons]){
 if(refreshIcons)iconCache.clear()
 if(!refreshIcons&&inventoryReady&&JSON.stringify(defaultIds)===JSON.stringify(defaults)&&JSON.stringify(items)===JSON.stringify(appsList)){
  pendingIcons.clear();loadIcons();return
 }
 defaultIds=defaults
 appsReady(items)
}
function appsReady(items){
 inventoryReady=true
 appsList=items
 appIndex=new Map(items.map(row=>[row[0],row]))
 pendingIcons.clear()
 normalizeDock()
 realDock()
 if($('#library'))drawApps()
 if($('#dockSlots'))drawSlots($('#dockSlots').pinTarget)
}
function appIconReady([id,png]){
 pendingIcons.delete(id)
 if(!png||!appIndex.has(id))return
 const src='data:image/png;base64,'+png
 iconCache.set(id,src)
 if(iconCache.size>32)iconCache.delete(iconCache.keys().next().value)
 for(const el of document.querySelectorAll('[data-component]')){
  if(el.dataset.component===id)showIcon(el,src)
 }
}
function showIcon(tile,src){
 const img=new Image()
 img.alt='';img.draggable=false;img.src=src
 tile.textContent='';tile.append(img)
}
function loadIcons(){
 if(!Vehicle.icons)return
 const ids=[]
 for(const tile of document.querySelectorAll('[data-component]')){
  const id=tile.dataset.component
  if(iconCache.has(id)||pendingIcons.has(id)||!appIndex.has(id))continue
  pendingIcons.add(id);ids.push(id)
 }
 for(let i=0;i<ids.length;i+=15)Vehicle.icons(JSON.stringify(ids.slice(i,i+15)))
}
function appTile(b,id,label){
 b.textContent='';b.setAttribute('aria-label',label)
 const tile=document.createElement('span'),text=document.createElement('span')
 tile.className='tile nativeIcon';tile.dataset.component=id
 text.textContent=label
 b.append(tile,text)
 if(iconCache.has(id))showIcon(tile,iconCache.get(id))
 else tile.textContent=Array.from(label)[0]||'·'
}
function shortcut(i){
 const item=options['item'+i]
 return item&&(!inventoryReady||appIndex.has(item[0]))?item:null
}
function slot(i){
 if(options['item'+i]===false)return [null,'添加']
 const saved=shortcut(i)
 const id=saved?.[0]||defaultIds[i]
 return [id,saved?(appIndex.get(id)?.[1]||saved[1]):names[i]]
}
function owner(id,except){
 return id?[0,1,2,3,4].find(i=>i!==except&&slot(i)[0]===id):undefined
}
function normalizeDock(){
 // Preserve explicit choices first, then fill vacant defaults without duplicates.
 const used=new Set(),vacant=[]
 for(const i of [0,1,2,3,4].sort((a,b)=>Number(!!shortcut(b))-Number(!!shortcut(a)))){
  const id=slot(i)[0]
  if(!id)continue
  if(!used.has(id))used.add(id)
  else vacant.push(i)
 }
 for(const i of vacant){
  const id=[defaultIds[i],...defaultIds].find(x=>appIndex.has(x)&&!used.has(x))
  if(!id){options['item'+i]=false;continue}
  used.add(id)
  options['item'+i]=id===defaultIds[i]?null:appIndex.get(id).slice(0,2)
 }
}
function bindPress(b,tap,hold){
 let timer=0,held=false,x,y
 function cancel(){clearTimeout(timer)}
 b.onpointerdown=e=>{
  if(e.button!==0||!e.isPrimary)return
  cancel();held=false;x=e.clientX;y=e.clientY
  timer=setTimeout(()=>{if(b.isConnected){held=true;hold()}},500)
 }
 b.onpointermove=e=>{if(Math.abs(x-e.clientX)+Math.abs(y-e.clientY)>14)cancel()}
 b.onpointerleave=b.onpointerup=b.onpointercancel=cancel
 b.oncontextmenu=e=>e.preventDefault()
 b.onclick=()=>{if(held){held=false;return}tap()}
}
function realDock(){
 dock()
 document.querySelectorAll('.dock .app').forEach((b,i)=>{
  b.classList.toggle('selected',i<5&&(selectedSource===1?slot(i)[0]===defaultIds[3]:selectedSource===8&&slot(i)[0]===defaultIds[1])&&!!slot(i)[0])
  if(i>=5)return
  const [id,label]=slot(i)
  if(id&&(shortcut(i)||appIndex.has(id)))appTile(b,id,label)
  if(options['item'+i]===false)b.textContent='＋ 添加'
  bindPress(b,()=>app(i),()=>pickSlot(i))
 })
 loadIcons()
}
function liveCard(){
 clearTitles()
 media()
 if(radio){
  mountRadio()
  return
 }
 document.querySelectorAll('.controls button').forEach((b,i)=>b.onclick=()=>Car.transport(['prev','toggle','next'][i]))
 $('.scrub').outerHTML='<div class="scrub"><div class="progress"><div></div></div></div>'
 receive(lastPacket,true)
}
function audioSource(v){
 const code=v[0];if(selectedSource===code)return
 selectedSource=code
 radio=code===1;realDock();liveCard();setAnimation()
}
function callEvent([state,name]){
 if(state===calling&&(!state||$('#call .who')?.firstChild.textContent===(name||'未知来电')))return
 calling=state;duration=0
 clearInterval(callTimer)
 if(state===2)callTimer=setInterval(()=>{if($('#call small'))$('#call small').textContent='通话中　'+clock(++duration)},1000)
 const c=$('#call')
 c.innerHTML=''
 if(state){
  window.homeAction()
  const el=document.createElement('div');el.className='row call'+(state===2?' live':'')
  el.innerHTML='<div class="who"></div><button class="hang" aria-label="挂断">'+svg(handset,27)+'</button>'
  const who=el.querySelector('.who');who.textContent=name||'未知来电'
  const desc=document.createElement('small');desc.textContent=state===1?'蓝牙来电':state===2?'通话中':'正在拨号';who.append(desc)
  el.querySelector('button').onclick=()=>Vehicle.action('hang')
  if(state===1){let accept=document.createElement('button');accept.innerHTML=svg(handset,27);accept.onclick=()=>Vehicle.action('answer');el.append(accept)}
  c.append(el)
 }
 syncLyric();setAnimation();renderRoads()
}
function pickSlot(i){
 editing=i
 systemPage('apps')
}
function chooseApp(item){
 const key='item'+editing
 const id=item?item[0]:defaultIds[editing],other=owner(id,editing)
 const updated={...options,[key]:item?item.slice(0,2):null}
 if(other!==undefined){
  const [old,label]=slot(editing)
  updated['item'+other]=!old?false:old!==defaultIds[other]?[old,label]:null
 }
 if(!Vehicle.savePrefs(JSON.stringify(updated))){alert('保存失败');return}
 options=updated;normalizeDock();editing=-1;closeSheet();realDock()
}
function drawSlots(item=null){
 const list=$('#dockSlots');list.textContent=''
 for(let i=0;i<5;i++){
  const b=document.createElement('button'),[id,label]=slot(i)
  if(id)appTile(b,id,label)
  else{b.innerHTML=icon(i,'slot');b.append(label)}
  b.onclick=()=>{if(item){editing=i;chooseApp(item)}else pickSlot(i)};list.append(b)
 }
 loadIcons()
}
function appMenu(item){
 const [id,label,canRemove]=item
 const layer=document.createElement('div')
 layer.id='appActions'
 layer.innerHTML='<div role="dialog" aria-modal="true"><header></header></div>'
 const panel=layer.firstChild
 const dismiss=()=>layer.remove()
 layer.onclick=e=>{if(e.target===layer)dismiss()}
 appTile(panel.firstChild,id,label)
 entry(panel,'应用详情',()=>{dismiss();Vehicle.manage(id,false)},'appDetails')
 entry(panel,'添加到快捷栏',()=>{
  dismiss();systemPage('dock',item)
 },'appPin')
 if(canRemove)entry(panel,'卸载',()=>{dismiss();Vehicle.manage(id,true)},'appUninstall')
 entry(panel,'取消',dismiss)
 $('#sheet').append(layer);loadIcons()
}
function drawApps(){
 const grid=$('#library'),pages=$('#appPages')
 grid.textContent='';pages.textContent=''
 const count=Math.ceil(appsList.length/10)
 if(!count){grid.textContent=inventoryReady?'没有可启动的应用':'正在读取应用';return}
 appPage=Math.max(0,Math.min(count-1,appPage))
 const current=editing>=0?slot(editing)[0]:null
 for(const item of appsList.slice(appPage*10,appPage*10+10)){
  const b=document.createElement('button')
  appTile(b,item[0],item[1])
  if(item[0]===current)b.className='assigned'
  if(editing>=0){
   const other=owner(item[0],editing)
   if(other!==undefined)b.dataset.swap='互换 '+(other+1)
   b.onclick=()=>chooseApp(item)
  }
  else bindPress(b,()=>{closeSheet();Vehicle.launch(item[0])},()=>appMenu(item))
  grid.append(b)
 }
 for(let i=0;i<count;i++){
  const dot=document.createElement('button')
  dot.setAttribute('aria-label','第 '+(i+1)+' 页')
  if(i===appPage)dot.className='current'
  dot.onclick=()=>{appPage=i;drawApps()};pages.append(dot)
 }
 loadIcons()
}
function openApps(){
 const host=$('#sheet')
 host.innerHTML='<div class="overlay appOverlay"><div class="appPanel"><header><strong></strong><button id="unlink">删除关联</button><button id="exitApps" aria-label="关闭">×</button></header><div id="library"></div><div id="appPages"></div></div></div>'
 const picking=editing>=0
 if(!picking)host.firstChild.classList.add('allApps')
 host.querySelector('strong').textContent=picking?'选择应用':'全部应用'
 $('#exitApps').onclick=closeSheet
 $('#unlink').hidden=!picking||options['item'+editing]==null
 $('#unlink').onclick=()=>chooseApp(null)
 const grid=$('#library')
 let start=null,swiped=false
 grid.onpointerdown=e=>{start=[e.clientX,e.clientY];swiped=false}
 grid.onpointercancel=()=>{start=null}
 grid.onpointerup=e=>{
  if(!start)return
  const dx=e.clientX-start[0],dy=e.clientY-start[1]
  start=null
  if(Math.abs(dx)<40||Math.abs(dx)<Math.abs(dy))return
  swiped=true;appPage+=dx<0?1:-1;drawApps()
 }
 grid.addEventListener('click',e=>{if(swiped){e.stopPropagation();swiped=false}},true)
 appPage=picking?Math.max(0,Math.floor(appsList.findIndex(row=>row[0]===slot(editing)[0])/10)):0
 drawApps();if(!inventoryReady||!Vehicle.icons)Vehicle.apps()
}
function entry(parent,label,fn,id){
 const b=document.createElement('button');b.textContent=label;b.onclick=fn;if(id)b.id=id;parent.append(b)
}
function systemPage(page,pinned=null){
 closeSheet()
 if(page==='apps'){openApps();return}
 const s=$('#sheet')
 s.innerHTML='<div class="overlay"><div class="glass sheet sys"><header><span></span><button>×</button></header><div class="sysbody"></div></div></div>'
 s.querySelector('header button').onclick=closeSheet
 s.querySelector('header span').textContent=({settings:'桌面设置',apps:'全部应用',dock:'选择要替换的入口',map:'澳大利亚离线地图',info:'本次运行诊断'})[page]
 const list=s.querySelector('.sysbody')
 if(page==='settings'){
  entry(list,'律动参数',()=>{closeSheet();openMix()})
  entry(list,'车辆设置',()=>Car.open(5))
  entry(list,'快捷栏',()=>systemPage('dock'))
  entry(list,'离线地图',()=>systemPage('map'))
  entry(list,'日夜 · '+({auto:'随车灯',night:'夜间',day:'日间'})[options.theme||'auto'],()=>{options.theme=({auto:'day',day:'night',night:'auto'})[options.theme||'auto'];saveOptions();illumination('manual');systemPage('settings')})
  entry(list,'运行诊断',()=>systemPage('info'))
  entry(list,'选择默认桌面',()=>Vehicle.action('homes'))
  entry(list,'打开车载设置',()=>{
   const target=appsList.find(item=>item[1]==='车载设置')
   if(target)Vehicle.launch(target[0])
   else Vehicle.action('carSettings')
  },'carSettings')
  entry(list,'应用权限',()=>Vehicle.action('permissions'))
  entry(list,'定位设置',()=>Vehicle.action('location'))
 }else if(page==='dock'){
  list.id='dockSlots';list.pinTarget=pinned;drawSlots(pinned)
 }else if(page==='map'){
  list.innerHTML='<div class="wide">内置大阿德路网和参考限速。首次下载约 2.65 GB，建议预留 4 GB。仅在前台使用非计费 Wi-Fi，可断点续传。<br>全澳路网含塔州。大陆限速含首都领地，不含塔州。Geofabrik 数据仅覆盖部分道路，临时、学校及可变限速请以现场标志为准。<br>© OpenStreetMap contributors · ODbL · openstreetmap.org/copyright<br>Mapsforge 0.25.0 · LGPL · github.com/mapsforge/mapsforge</div><div id="mapStatus" class="wide"></div>'
  entry(list,'下载或更新全澳路网和大陆限速',()=>Vehicle.action('update'))
  entry(list,'每周自动更新路网和限速',()=>Vehicle.action('auto'),'autoMap')
  list.appendChild(list.firstElementChild)
 }else list.innerHTML='<div class="wide" id="diagnostic"></div>'
 if(healthData.length)health(healthData)
}
function vehicleInit(){
 try{options=JSON.parse(Vehicle.getPrefs())||{}}catch{}
 setupMap();illumination('unknown')
 app=i=>{
  closeSheet()
  if(i===5)systemPage('settings')
  else if(i===6){editing=-1;systemPage('apps')}
  else if(options['item'+i]===false)pickSlot(i)
  else if(shortcut(i)||((i===2||i===4)&&appIndex.has(defaultIds[i])))Vehicle.launch(slot(i)[0])
  else Car.open(i)
 }
 realDock()
 $('.time').onclick=()=>{options.theme=night?'day':'night';saveOptions();illumination('manual')}
 window.homeAction=()=>{if($('#appActions')){$('#appActions').remove();return}const cancel=document.querySelector('#carMix .mixActions button:nth-child(2)');if(cancel)cancel.click();closeSheet();centerMap()}
}


function mountRadio(){
 const panel=$('.fm')
 panel.innerHTML=`<div class="fmhead row"><span class="row">${svg('M12 20V11 M9 20h6 M8 6a6 6 0 0 0 0 9 M16 6a6 6 0 0 1 0 9 M5 3a10 10 0 0 0 0 15 M19 3a10 10 0 0 1 0 15',25,false)} 收音机</span><button id="band">波段</button></div>
 <div class="freq row"><strong></strong><small></small></div>
 <div class="ruler"><div class="ticks"></div><i></i><div class="marks"></div></div>
 <div class="stationTray"><div class="presets"></div><div class="stationRail" hidden><i></i></div></div>
 <div class="row controls"><button aria-label="向下搜台">${svg('M12 5L5 12L12 19 M20 5L13 12L20 19',32,false)}</button>
 <button class="primary">打开收音机</button><button aria-label="向上搜台">${svg('M4 5L11 12L4 19 M12 5L19 12L12 19',32,false)}</button></div>`
 $('#band').onclick=()=>Vehicle.action('radioBand')
 panel.querySelectorAll('.controls button').forEach((b,i)=>b.onclick=()=>i===1?Car.open(3):Vehicle.action(i?'radioNext':'radioPrev'))
 attachStations($('.presets'))
 radioData([-1,0,[]])
}
function radioData([band,value,stations,status]){
 if(!radio||!$('#band'))return
 const am=band===2,valid=n=>am?n>=500&&n<=1800:n>=6500&&n<=11000
 const format=n=>am?String(n):(n/100).toFixed(2)
 const known=valid(value)
 const hasBand=known||stations.some(valid)
 $('#band').textContent=(['FM1','FM2','AM'][band]||'波段')+' ↻'
 $('.freq strong').textContent=known?format(value):'—'
 $('.freq small').textContent=am?'kHz':band>=0||known?'MHz':''
 const lo=am?Math.min(522,value||522):known&&value<8750?Math.min(7600,value):8750
 const hi=am?Math.max(1620,value||0):known?Math.max(10800,value):10800
 const needle=$('.ruler i')
 needle.hidden=!known
 if(known)needle.style.left=100*(value-lo)/(hi-lo)+'%'
 const marks=$('.marks')
 marks.innerHTML=!hasBand?'':Array.from({length:5},(_,i)=>'<span>'+(am?Math.round(lo+(hi-lo)*i/4):((lo+(hi-lo)*i/4)/100).toFixed(1))+'</span>').join('')

 if(!hasBand){
  const label=document.createElement('span')
  label.textContent=status||'等待频率回传'
  marks.append(label)
 }
 const row=$('.presets'),list=[...new Set(stations.filter(valid))]
 const signature=band+'|'+list.join(',')+'|'+!!known
 const changed=row.dataset.list!==signature
 const moved=row.dataset.current!==String(value)
 if(changed){
  const keep=row.dataset.band===String(band)?row.scrollLeft:0
  row.dataset.band=band;row.dataset.list=signature
  row.textContent=''
  if(list.length){
   for(const n of list){
    const cell=document.createElement('button')
    cell.className='station';cell.dataset.freq=n
    cell.onclick=()=>Vehicle.action('station:'+n)
    cell.textContent=format(n)
    row.append(cell)
   }
  }else{
   entry(row,'上一预设',()=>Vehicle.action('presetPrev'))
   entry(row,known?'刷新台表':'重新读取',()=>Vehicle.action('radioRetry'),'radioRetry')
   entry(row,'下一预设',()=>Vehicle.action('presetNext'))
  }
  row.scrollLeft=keep
  const rail=$('.stationRail')
  rail.hidden=list.length<=6
  if(!rail.hidden)rail.firstChild.style.width=600/list.length+'%'
 }
 if(changed||moved){
  const old=row.querySelector('.tuned')
  if(old)old.classList.remove('tuned')
  const active=known&&row.querySelector('[data-freq="'+value+'"]')
  if(active){
   active.classList.add('tuned')
   if(moved||!old&&changed&&row.dataset.found!=='yes'){
    const x=active.offsetLeft
    if(x<row.scrollLeft-1||x+active.offsetWidth>row.scrollLeft+row.clientWidth+1)
     row.scrollLeft=x
   }
  }
  row.dataset.found=active?'yes':'no'
  row.dataset.current=value
  row.onscroll()
 }
}
function attachStations(row){
 const rail=$('.stationRail')
 row.onscroll=()=>{
  if(!rail.hidden)rail.firstChild.style.transform='translateX('+100*row.scrollLeft/row.clientWidth+'%)'
 }
 // Touch uses native horizontal scrolling. Support mouse drags in the PC preview too.
 let start=null,dragged=false
 row.onpointerdown=e=>{
  dragged=false
  if(e.pointerType==='mouse'&&e.button===0)start=[e.clientX,row.scrollLeft]
 }
 row.onpointermove=e=>{
  if(!start)return
  const dx=e.clientX-start[0]
  if(!dragged&&Math.abs(dx)<5)return
  if(!dragged){row.setPointerCapture(e.pointerId);row.style.scrollSnapType='none';dragged=true}
  row.scrollLeft=start[1]-dx*row.clientWidth/row.getBoundingClientRect().width
 }
 row.onpointercancel=row.onpointerup=()=>{
  if(start&&dragged){
   const step=(row.clientWidth+4)/6
   row.scrollLeft=Math.round(row.scrollLeft/step)*step
   row.style.scrollSnapType=''
  }
  start=null
 }
 row.onpointerleave=()=>{if(!dragged)start=null}
 row.addEventListener('click',e=>{if(dragged)e.stopPropagation()},true)
}
