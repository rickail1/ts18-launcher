let callTimer=0
let options={},healthData=[],appsList=[],editing=-1,selectedSource=-1,vehicleClock=0
function saveOptions(){if(!Vehicle.savePrefs(JSON.stringify(options)))alert(lang('保存失败','Save failed'))}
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
 if(diagnostic&&EN){
  diagnostic.textContent=['Bluetooth '+(bt===2?'connected':bt<0?'unknown':'disconnected')+' · Wi-Fi '+(wifi?'connected':'offline')+' · GPS '+(fix&&fix[0]!=null?'locked':'waiting'),
   'Factory service '+(bound?'online':'offline')+' · Source '+source+' · Lights '+light,
   'Media packets '+packets+' · GPS fixes '+fixes+' · Spectrum '+(fft?'on':'off'),
   'Errors '+errors+' · '+localStatus(problem),source===1?localStatus(tuner):'',localStatus(status)].filter(Boolean).join('\n')
 }else if(diagnostic){
  const text='蓝牙 '+(bt===2?'已连接':bt<0?'未知':'未连接')+'　Wi-Fi '+(wifi?'已连接':'未连接')+'　GPS '+(fix&&fix[0]!=null?'已定位':'等待')
  diagnostic.textContent=[text,'原厂服务 '+(bound?'在线':'未连接')+'　音源 '+source+'　灯光 '+light+(source===1&&tuner?'　收音机 '+tuner:''),'媒体包 '+packets+'　定位次数 '+fixes+'　频谱 '+(fft?'运行':'未启用'),'接口错误 '+errors+'　'+problem,status].join('\n')
 }
 const empty=$('#emptyMap')
 if(empty)empty.hidden=data.length<18||!!(data[13]?data[17]:data[14])
 if($('#mapStatus')){
  const state=mapState()
  if($('#mapStatus').dataset.state!==state)drawMapSettings($('#mapStatus').parentNode)
  $('#mapStatus').textContent=localStatus(status)
 }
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
 if(options['item'+i]===false)return [null,lang('添加','Add')]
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
  if(options['item'+i]===false)b.textContent=lang('＋ 添加','＋ Add')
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
 if(state===calling&&(!state||$('#call .who')?.firstChild.textContent===(name||lang('未知来电','Unknown caller'))))return
 calling=state;duration=0
 clearInterval(callTimer)
 if(state===2)callTimer=setInterval(()=>{if($('#call small'))$('#call small').textContent=lang('通话中　','In call · ')+clock(++duration)},1000)
 const c=$('#call')
 c.innerHTML=''
 if(state){
  window.homeAction()
  const el=document.createElement('div');el.className='row call'+(state===2?' live':'')
  el.innerHTML='<div class="who"></div><button class="hang" aria-label="挂断">'+svg(handset,27)+'</button>'
  const who=el.querySelector('.who');who.textContent=name||lang('未知来电','Unknown caller')
  const desc=document.createElement('small');desc.textContent=state===1?lang('蓝牙来电','Incoming call'):state===2?lang('通话中','In call'):lang('正在拨号','Dialing');who.append(desc)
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
 if(!Vehicle.savePrefs(JSON.stringify(updated))){alert(lang('保存失败','Save failed'));return}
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
 entry(panel,lang('应用详情','App info'),()=>{dismiss();Vehicle.manage(id,false)},'appDetails')
 entry(panel,lang('添加到快捷栏','Add to dock'),()=>{
  dismiss();systemPage('dock',item)
 },'appPin')
 if(canRemove)entry(panel,lang('卸载','Uninstall'),()=>{dismiss();Vehicle.manage(id,true)},'appUninstall')
 entry(panel,lang('取消','Cancel'),dismiss)
 $('#sheet').append(layer);loadIcons()
}
function drawApps(){
 const grid=$('#library'),pages=$('#appPages')
 grid.textContent='';pages.textContent=''
 const count=Math.ceil(appsList.length/10)
 if(!count){grid.textContent=inventoryReady?lang('没有可启动的应用','No apps available'):lang('正在读取应用','Loading apps');return}
 appPage=Math.max(0,Math.min(count-1,appPage))
 const current=editing>=0?slot(editing)[0]:null
 for(const item of appsList.slice(appPage*10,appPage*10+10)){
  const b=document.createElement('button')
  appTile(b,item[0],item[1])
  if(item[0]===current)b.className='assigned'
  if(editing>=0){
   const other=owner(item[0],editing)
   if(other!==undefined)b.dataset.swap=lang('互换 ','Swap ')+(other+1)
   b.onclick=()=>chooseApp(item)
  }
  else bindPress(b,()=>{closeSheet();Vehicle.launch(item[0])},()=>appMenu(item))
  grid.append(b)
 }
 for(let i=0;i<count;i++){
  const dot=document.createElement('button')
  dot.setAttribute('aria-label',lang('第 ','Page ')+(i+1)+lang(' 页',''))
  if(i===appPage)dot.className='current'
  dot.onclick=()=>{appPage=i;drawApps()};pages.append(dot)
 }
 loadIcons()
}
function openApps(){
 const host=$('#sheet')
 host.innerHTML='<div class="overlay appOverlay"><div class="appPanel"><header><strong></strong><button id="unlink">'+lang('删除关联','Unlink')+'</button><button id="exitApps" aria-label="'+lang('关闭','Close')+'" >×</button></header><div id="library"></div><div id="appPages"></div></div></div>'
 const picking=editing>=0
 if(!picking)host.firstChild.classList.add('allApps')
 host.querySelector('strong').textContent=picking?lang('选择应用','Choose an app'):lang('全部应用','All apps')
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
 s.querySelector('header span').textContent=({settings:lang('桌面设置','Launcher settings'),apps:lang('全部应用','All apps'),dock:lang('选择要替换的入口','Replace a shortcut'),map:lang('离线地图','Offline maps'),info:lang('本次运行诊断','Session diagnostics')})[page]
 const list=s.querySelector('.sysbody')
 if(page==='settings'){
  list.classList.add('settingsList')
  entry(list,lang('律动参数','Visualizer'),()=>{closeSheet();openMix()})
  entry(list,lang('车辆设置','Vehicle settings'),()=>Car.open(5))
  entry(list,lang('快捷栏','Dock shortcuts'),()=>systemPage('dock'))
  entry(list,lang('离线地图','Offline maps'),()=>systemPage('map'))
  entry(list,lang('日夜 · ','Theme · ')+({auto:lang('随车灯','Headlights'),night:lang('夜间','Night'),day:lang('日间','Day')})[options.theme||'auto'],()=>{options.theme=({auto:'day',day:'night',night:'auto'})[options.theme||'auto'];saveOptions();illumination('manual');systemPage('settings')})
  entry(list,lang('运行诊断','Diagnostics'),()=>systemPage('info'))
  entry(list,lang('选择默认桌面','Default launcher'),()=>Vehicle.action('homes'))
  entry(list,lang('打开车载设置','Car settings'),()=>{
   const target=appsList.find(item=>item[1]==='车载设置')
   if(target)Vehicle.launch(target[0])
   else Vehicle.action('carSettings')
  },'carSettings')
  entry(list,lang('应用权限','App permissions'),()=>Vehicle.action('permissions'))
  entry(list,lang('定位设置','Location settings'),()=>Vehicle.action('location'))
  entry(list,EN?'Language · English  /  中文':'语言 · 中文  /  English',()=>Vehicle.action('language'),'language')
 }else if(page==='dock'){
  list.id='dockSlots';list.pinTarget=pinned;drawSlots(pinned)
 }else if(page==='map'){
  drawMapSettings(list)
 }else list.innerHTML='<div class="wide" id="diagnostic"></div>'
 if(healthData.length)health(healthData)
}
function mapState(){
 return JSON.stringify([healthData[11],...healthData.slice(13),options.miles])
}
function drawMapSettings(list){
 const [online,hasMap,hasGrid,busy,installed]=healthData.slice(13)
 list.textContent=''
 const add=(id,zh,en,action,disabled=false)=>{
  entry(list,lang(zh,en),()=>Vehicle.action(action),id)
  $('#'+id).disabled=!!disabled
 }
 const status=document.createElement('div')
 status.id='mapStatus';status.className='wide';status.dataset.state=mapState()
 status.textContent=localStatus(healthData[3]||'')
 list.append(status)
 if(online){
  add('updateMap',installed?'检查更新':'下载地图',installed?'Check for updates':'Download map','update',busy)
  add('autoMap','每周自动更新 · '+(healthData[11]?'开':'关'),'Weekly updates · '+(healthData[11]?'On':'Off'),'auto')
  add('removeSource','卸载','Uninstall','removeSource')
 }else{
  add('roadFile',hasMap?'替换路网地图':'导入路网地图',hasMap?'Replace map':'Import map','roadFile',busy)
  add('limitFile',hasGrid?'替换限速数据':'导入限速数据',hasGrid?'Replace speed limits':'Import speed limits','limitFile',busy)
  if(hasMap)add('removeRoad','删除路网地图','Remove map','removeRoad',busy)
  if(hasGrid)add('removeLimits','删除限速数据','Remove speed limits','removeLimits',busy)
 }
 entry(list,lang('速度单位 · ','Speed units · ')+(options.miles?'mph':'km/h'),()=>{
  options.miles=!options.miles;saveOptions();unitChanged();drawMapSettings(list)
 },'speedUnit')
 const info=document.createElement('div');info.className='wide mapNote'
 info.textContent=(online?lang('地图来源 AU · 仅使用非计费 Wi-Fi','Source: AU · Unmetered Wi-Fi only'):
 lang('路网使用 Mapsforge (.map)，限速使用 OpenStreetMap (.osm.pbf)。可分开导入，完成后可拔出 U 盘。','Use a Mapsforge .map for roads and an OpenStreetMap .osm.pbf for speed limits. Import separately. You can unplug the drive after import.'))+
 '\n© OpenStreetMap contributors · ODbL · openstreetmap.org/copyright\nMapsforge 0.25.0 · LGPL · github.com/mapsforge/mapsforge'
 if(!online)$('#speedUnit').classList.add('wide')
 list.append(info)
}
function vehicleInit(){
 try{options=JSON.parse(Vehicle.getPrefs())||{}}catch{}
 if(EN)names.splice(0,7,'Maps','Bluetooth','Phone','Radio','EQ','Settings','Apps')
 setupMap();unitChanged();illumination('unknown')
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
 panel.innerHTML=`<div class="fmhead row"><span class="row">${svg('M12 20V11 M9 20h6 M8 6a6 6 0 0 0 0 9 M16 6a6 6 0 0 1 0 9 M5 3a10 10 0 0 0 0 15 M19 3a10 10 0 0 1 0 15',25,false)} ${lang('收音机','Radio')}</span><button id="band">${lang('波段','Band')}</button></div>
 <div class="freq row"><strong></strong><small></small></div>
 <div class="ruler"><div class="ticks"></div><i></i><div class="marks"></div></div>
 <div class="stationTray"><div class="presets"></div><div class="stationRail" hidden><i></i></div></div>
 <div class="row controls"><button aria-label="${lang('向下搜台','Seek down')}">${svg('M12 5L5 12L12 19 M20 5L13 12L20 19',32,false)}</button>
 <button class="primary">${lang('打开收音机','Open radio')}</button><button aria-label="${lang('向上搜台','Seek up')}">${svg('M4 5L11 12L4 19 M12 5L19 12L12 19',32,false)}</button></div>`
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
 $('#band').textContent=(['FM1','FM2','AM'][band]||lang('波段','Band'))+' ↻'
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
  label.textContent=localStatus(status)||lang('等待频率回传','Waiting for frequency')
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
   entry(row,lang('上一预设','Previous'),()=>Vehicle.action('presetPrev'))
   entry(row,known?lang('刷新台表','Refresh'):lang('重新读取','Retry'),()=>Vehicle.action('radioRetry'),'radioRetry')
   entry(row,lang('下一预设','Next'),()=>Vehicle.action('presetNext'))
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
