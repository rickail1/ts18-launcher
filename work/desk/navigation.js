// Local coordinates are metres east and south of the last loaded block.
let geometry=null,fix=null,panX=0,panY=0,resetPan,heading=0,scaleMode=0
let roadBounds=[],roadCache=null
const textWidths=new Map()
let roadTile=null,labelSheet=null
function resetLabels(){textWidths.clear();labelSheet=null}
function paintLines(c,paths,zoom,dark){
 c.lineCap='round';c.lineJoin='round'
 for(let k=1;k<=4;k++){
  c.lineWidth=[0,6,10,15,20][k]*(scaleMode===2?.76:1)/zoom
  c.strokeStyle=(dark?nightRoads:dayRoads)[k]
  c.stroke(paths[k])
 }
}
// The furthest viewport corner is 545 px from the car. Leave room for
// motion and filtering. A panned view can extend past the tile, so draw it directly.
function paintRoads(c,paths,zoom,dark,east,south,x,y,cos,sin,ax,ay){
 c.save()
 c.beginPath();c.rect(0,0,840,632);c.clip()
 if(panX||panY){
  c.transform(zoom*cos,zoom*sin,-zoom*sin,zoom*cos,ax,ay)
  paintLines(c,paths,zoom,dark)
 }else{
  const half=640
  let t=roadTile
  if(!t||t.paths!==paths||t.dark!==dark||t.zoom!==zoom||
     Math.hypot(east-t.e,south-t.s)*zoom>90){
   const image=t?t.image:document.createElement('canvas')
   if(!t)image.width=image.height=half*2
   const g=image.getContext('2d')
   g.setTransform(1,0,0,1,0,0)
   g.clearRect(0,0,image.width,image.height)
   g.setTransform(zoom,0,0,zoom,half-east*zoom,half-south*zoom)
   paintLines(g,paths,zoom,dark)
   roadTile=t={image,paths,zoom,dark,e:east,s:south}
  }
  c.transform(cos,sin,-sin,cos,x,y)
  c.drawImage(t.image,(t.e-east)*zoom-half,(t.s-south)*zoom-half)
 }
 c.restore()
}
// Keep outlined text upright in one bounded atlas, including during rotation.
function paintName(c,key,s,k,u,v,w,dark){
 if(!labelSheet){
  const image=document.createElement('canvas')
  image.width=image.height=1024
  labelSheet={image,g:image.getContext('2d'),items:new Map(),x:0,y:0}
 }
 const a=labelSheet,g=a.g,id=(dark?'n':'d')+key
 let r=a.items.get(id)
 if(!r){
  const width=Math.ceil(w)*2
  if(a.x+width>1024){a.x=0;a.y+=48}
  if(a.y+48>1024){a.items.clear();a.x=a.y=0;g.clearRect(0,0,1024,1024)}
  r={x:a.x,y:a.y,width};a.items.set(id,r);a.x+=width
  const cx=r.x+width/2,cy=r.y+24
  g.font=c.font;g.textAlign='center';g.textBaseline='middle'
  g.lineWidth=4;g.strokeStyle=dark?'#172131':'#f7faff';g.strokeText(s,cx,cy)
  g.fillStyle=dark?'#f1f6ff':k===5?'#304766':'#172d48'
  g.fillText(s,cx,cy)
 }
 c.drawImage(a.image,r.x,r.y,r.width,48,Math.round(u)-r.width/2,Math.round(v)-24,r.width,48)
}
// Four existing paths, one stroke per road class.
const dayRoads=['','#95a8bc','#718fac','#4779a5','#d88220']
const nightRoads=['','#485d77','#607895','#849ab4','#be905a']
if(document.fonts)document.fonts.ready.then(resetLabels)
function roadData(data){
 if(!data)stopFollow()
 geometry=data;roadCache=null;roadTile=null;resetLabels()
 roadBounds=(data?data[2]:[]).map(w=>{
  let l=Infinity,r=-Infinity,t=Infinity,b=-Infinity
  for(let i=3;i<w.length;i+=2){
   l=Math.min(l,w[i]);r=Math.max(r,w[i]);t=Math.min(t,w[i+1]);b=Math.max(b,w[i+1])
  }
  return {w,l,r,t,b}
 })
 renderRoads()
}
// Cache in map metres, independent of heading, theme and screen coordinates.
// A padded circle covers the viewport and a further 140 m of movement.
function nearby(east,south,zoom,x,y){
 const radius=Math.hypot(Math.max(x,840-x),Math.max(y,632-y))/zoom
 if(roadCache&&radius+Math.hypot(east-roadCache.e,south-roadCache.s)<=roadCache.radius)return roadCache
 const paths=Array.from({length:5},()=>new Path2D()),labels=[]
 const reach=radius+140
 for(const {w,l,r,t,b} of roadBounds){
  if(l>east+reach||r<east-reach||t>south+reach||b<south-reach)continue
  // Rank and segment lengths are fixed until a new road block is needed.
  // Stable ordering preserves ties and the original label collision priority.
  const rank=w[0],name=w[1],ref=w[2]
  if(!rank){
   if(name)labels.push({k:5,s:name,xy:w})
  }else if(name||ref){
   const mid=[]
   for(let i=5;i<w.length;i+=2){
    const dx=w[i-2]-w[i],dy=w[i-1]-w[i+1],len=dx*dx+dy*dy
    if(len)mid.push({len,x:w[i]+dx*.5,y:w[i+1]+dy*.5})
   }
   mid.sort((a,b)=>b.len-a.len)
   if(ref)labels.push({k:6,s:ref,mid})
   if(name)labels.push({k:rank,s:name,mid})
  }
  const path=paths[w[0]]
  if(!w[0]||!path)continue
  path.moveTo(w[3],w[4])
  for(let i=5;i<w.length;i+=2)path.lineTo(w[i],w[i+1])
 }
 labels.sort((a,b)=>b.k-a.k)
 roadCache={e:east,s:south,radius:reach,paths,labels}
 return roadCache
}
// Display only. The Android road and limit lookups always receive the GPS fix.
let follow=null,followFrame=0,draggingMap=false,pendingJump=null
function stopFollow(){
 follow=null
 if(!streaming(performance.now())){cancelAnimationFrame(followFrame);followFrame=0}
}
function metres(a,b){
 return 111320*Math.hypot(a[0]-b[0],(a[1]-b[1])*Math.cos(a[0]*Math.PI/180))
}
function cameraAt(now){
 const f=follow
 if(!f)return null
 const dt=Math.min(f.horizon,Math.max(0,now-f.start))
 const t=dt/1000,d=t*(f.speed+.5*f.accel*t)
 const blend=Math.max(0,1-dt/f.correctMs)
 return {lat:f.lat+d*f.dy+f.errLat*blend,lon:f.lon+d*f.dx+f.errLon*blend,
         heading:f.heading+f.turn*blend}
}
function requestDriveFrame(){
 if(!followFrame&&!document.hidden)followFrame=requestAnimationFrame(driveFrame)
}
let lastDriveSlot=-1
function driveFrame(time){
 followFrame=0
 if(document.hidden){follow=null;return}
 const active=follow&&geometry&&lastRoadDraw<follow.start+follow.horizon
 const music=streaming(performance.now())
 const slot=frameSlot(time)
 if(slot>lastDriveSlot){
  lastDriveSlot=slot
  if(active)renderRoads(time)
  if(music)drawSpectrum(time)
 }
 if((follow&&geometry&&lastRoadDraw<follow.start+follow.horizon)||streaming(performance.now()))requestDriveFrame()
}
function startFollow(prev,from,now){
 stopFollow()
 const dt=prev&&(fix[9]-prev[9])/1000
 if(!prev||prev[0]==null||fix[0]==null||!(prev[9]>0&&dt>=.15&&dt<=1.6)||
    !(fix[10]>=0&&fix[10]<500)||!(fix[2]>0)||fix[3]==null||fix[5]>35||
    fix[11]===false||panX||panY||draggingMap||document.hidden||!geometry)return
 const speed=fix[2]/3.6,rad=heading*Math.PI/180
 const accel=prev[2]>0?Math.max(-6,Math.min(3,(fix[2]-prev[2])/(3.6*dt))):0
 // Never reverse when braking, or project beyond one second.
 const horizon=Math.min(1000-fix[10],accel<0?1000*speed/-accel:1000)
 if(horizon<50)return
 const turn=from?((from.heading-heading+540)%360)-180:0
 const smooth=from&&metres([from.lat,from.lon],fix)<=Math.min(12,3+speed*.4)
 const turning=Math.abs(turn)>12
 follow={start:now,horizon,speed,accel,lat:fix[0],lon:fix[1],heading,
  dx:Math.sin(rad)/(111320*Math.cos(fix[0]*Math.PI/180)),dy:Math.cos(rad)/111320,
  errLat:smooth?from.lat-fix[0]:0,errLon:smooth?from.lon-fix[1]:0,
  turn:Math.abs(turn)>110?0:turn,correctMs:turning?180:300,
  interval:frameBudget}
 requestDriveFrame()
}
document.addEventListener('visibilitychange',()=>{
 if(document.hidden)stopFollow()
 else if(fix)renderRoads()
})
function unitChanged(){
 $('.speed .unit').textContent=options.miles?'mph':'km/h'
 if(fix)showSign(fix)
 renderRoads()
}
function showSign(data){
 const sign=$('.speed .limit'),raw=data[6],mph=raw>150&&raw<=250
 const valid=data[0]!=null&&Number.isInteger(raw)&&(mph||raw>=10&&raw<=130&&raw%5===0)
 const value=mph?(options.miles?raw-150:Math.round((raw-150)*1.609344)):(options.miles?Math.round(raw/1.609344):raw)
 const text=valid?String(value):''
 if(sign.textContent!==text)sign.textContent=text
 sign.style.visibility=valid?'visible':'hidden'
 sign.setAttribute('aria-label',valid?lang('离线参考限速 ','Speed limit ')+text+(options.miles?' mph':' km/h'):lang('限速未知','Unknown speed limit'))
}
function position(data){
 const prev=fix,now=performance.now(),from=cameraAt(now)
 const sign=$('.speed .limit')
 if(data[0]!=null&&data[9]>0&&prev&&prev[0]!=null&&prev[9]>0){
  if(data[9]<prev[9])return
  const dt=(data[9]-prev[9])/1000
  const maxSpeed=Math.max(prev[2]||0,data[2]||0)/3.6
  const tolerance=Math.min(30,Math.max(12,(prev[5]||0)+(data[5]||0)))
  if(dt>0&&dt<=3&&metres(prev,data)>maxSpeed*dt+tolerance+4*dt){
   // Require a second consistent sample for a sudden jump.
   if(!pendingJump||data[9]<=pendingJump[9]||
      metres(pendingJump,data)>maxSpeed*(data[9]-pendingJump[9])/1000+tolerance+5){
    pendingJump=data
    sign.style.visibility='hidden';sign.textContent='';sign.setAttribute('aria-label',lang('限速未知','Unknown speed limit'))
    return
   }
  }
  if(prev[2]===0&&data[2]===0&&metres(prev,data)<4){
   data=data.slice();data[0]=prev[0];data[1]=prev[1];data[3]=prev[3]
  }
 }
 pendingJump=null
 fix=data
 showSign(data)
 if(data[3]!=null)heading=data[3];else if(data[0]==null)heading=0
 if(prev&&data[0]!=null&&prev[0]!=null&&prev[2]===data[2]&&prev[3]===data[3]&&prev[0]===data[0]&&prev[1]===data[1]&&(!data[2]||prev[9]===data[9]))return
 startFollow(prev,from,now)
 if(!follow)renderRoads()
}
let lastRoadDraw=-5000
function centerMap(){stopFollow();panX=panY=0;clearTimeout(resetPan);renderRoads()}
// Keep the accessible button and its original hit box. Draw the compass
// on the road surface so the compositor gets both updates together.
let dial=null
function drawMapCompass(c,rad,dark){
 const button=$('.compass')
 if(!dial||dial.dark!==dark||dial.button!==button){
  const face=document.createElement('canvas'),plate=document.createElement('canvas')
  face.width=face.height=176
  plate.width=plate.height=224
  const bg=plate.getContext('2d')
  bg.beginPath();bg.arc(112,112,92,0,Math.PI*2)
  bg.shadowColor=dark?'#03070e66':'#34446021';bg.shadowBlur=16;bg.shadowOffsetY=6
  bg.fillStyle=dark?'#212937de':'#ffffffd9';bg.fill()
  bg.shadowColor='transparent'
  bg.strokeStyle=dark?'#ffffff25':'#fffffff7';bg.lineWidth=2;bg.stroke()
  button.replaceChildren()
  button.style.background='transparent'
  button.style.boxShadow='none'
  const g=face.getContext('2d'),color=getComputedStyle(button).color
  g.translate(88,88);g.scale(176/84,176/84)
  g.strokeStyle=color;g.globalAlpha=.48
  for(let i=2;i<=34;i++){
   g.save();g.rotate(i*Math.PI/18);g.lineWidth=i%9?1:2
   g.beginPath();g.moveTo(0,-36);g.lineTo(0,i%9?-33:-30);g.stroke();g.restore()
  }
  g.globalAlpha=1
  for(const [point,fill] of [[-21,'#ff3b30'],[22,'#96a3b3']]){
   g.fillStyle=fill;g.beginPath();g.moveTo(0,point);g.lineTo(-8,0);g.lineTo(8,0);g.fill()
  }
  for(const [r,fill] of [[4,'white'],[2.2,'#454956']]){
   g.fillStyle=fill;g.beginPath();g.arc(0,0,r,0,2*Math.PI);g.fill()
  }
  const glyph=document.createElement('canvas')
  glyph.width=glyph.height=48
  const pen=glyph.getContext('2d')
  pen.font='700 33px sans-serif';pen.textAlign='center';pen.textBaseline='middle';pen.fillStyle=color
  pen.fillText('N',24,24)
  dial={button,plate,face,dark,color,glyph}
 }
 if(dial.north!==north){
  dial.north=north
  button.title=north?lang('正北朝上','North up'):lang('车头朝上','Heading up')
  button.setAttribute('aria-label',button.title)
 }
 dial.rad=rad
 c.save();c.translate(72,548);c.scale(.5,.5)
 c.drawImage(dial.plate,-112,-112)
 c.save();c.rotate(rad);c.drawImage(dial.face,-88,-88);c.restore()
 c.drawImage(dial.glyph,Math.round(63*Math.sin(rad))-24,Math.round(-63*Math.cos(rad))-24)
 c.restore()
}
// Keep projection in the original design coordinates. Rasterize the visible
// road area at screen resolution and expand it for the panned marker.
function roadSurface(cv){
 const wide=!!(panX||panY),w=wide?1280:840,h=wide?720:632
 const scale=Math.min(1,innerWidth/1280,innerHeight/720)
 const width=Math.ceil(w*scale),height=Math.ceil(h*scale)
 if(cv.width!==width||cv.height!==height||cv.wide!==wide){
  cv.wide=wide;cv.width=width;cv.height=height
  cv.style.width=w+'px';cv.style.height=h+'px'
 }
 const c=cv.getContext('2d')
 c.setTransform(width/w,0,0,height/h,0,0)
 return c
}
function setupMap(){
 $('#map').innerHTML='<canvas id="roads" width="1280" height="720"></canvas><small class="credit">© OpenStreetMap contributors · Mapsforge</small>'
 const empty=document.createElement('button')
 empty.id='emptyMap';empty.hidden=true
 empty.innerHTML=svg('M3 6l6-3 6 3 6-3v15l-6 3-6-3-6 3z M9 3v15 M15 6v15',44,false)+'<span>'+lang('离线地图','Offline maps')+'</span><small>'+lang('点击管理地图','Manage maps')+'</small>'
 empty.onclick=()=>systemPage('map')
 $('#map').append(empty)
 const canvas=$('#roads')
 canvas.style.transform='translateZ(0)'
 let drag,dragTimer=0
 canvas.onpointerdown=e=>{
  draggingMap=true
  if(follow){stopFollow();renderRoads()}
  drag=[e.clientX,e.clientY,panX,panY];clearTimeout(resetPan);canvas.setPointerCapture(e.pointerId)}
 canvas.onpointermove=e=>{
  if(!drag)return
  const scale=1280/$('#map').getBoundingClientRect().width
  panX=Math.min(520,Math.max(-520,drag[2]+(e.clientX-drag[0])*scale));panY=Math.min(350,Math.max(-350,drag[3]+(e.clientY-drag[1])*scale))
  if(!dragTimer)dragTimer=requestAnimationFrame(function drawDrag(time){
   if(frameSlot(time)<=frameSlot(lastRoadDraw)){dragTimer=requestAnimationFrame(drawDrag);return}
   dragTimer=0;renderRoads(time)
  })
 }
 canvas.onpointerup=canvas.onpointercancel=canvas.onlostpointercapture=()=>{if(!drag)return;draggingMap=false;drag=null;resetPan=setTimeout(centerMap,6500)}
 $('.road').textContent=lang('回到当前位置','Recenter');$('.road').onclick=centerMap
 $('.compass').onclick=()=>{north=!north;options.north=north;saveOptions();centerMap()}
 $('.limit').style.visibility='hidden'
 north=!!options.north
 renderRoads()
}
function renderRoads(time=performance.now()){
 lastRoadDraw=time
 const cv=$('#roads');if(!cv)return
 const c=roadSurface(cv),[lat,lon,speed,bearing]=fix||[]
 const dark=night
 $('.compass').style.visibility='visible'
 const camera=cameraAt(lastRoadDraw)
 const course=camera?camera.heading:heading
 const angle=north?0:-course,rad=angle*Math.PI/180,cos=Math.cos(rad),sin=Math.sin(rad)
 main.classList.toggle('north',north)
 const speedText=speed==null?'–':String(options.miles?Math.round(speed/1.609344):speed)
 if($('.num').textContent!==speedText)$('.num').textContent=speedText
 c.clearRect(0,0,1280,720)
 const x=397+panX,y=316+panY
 $('.road').style.display=panX||panY?'':'none'
 if(geometry&&(lat!=null||(fix&&fix[7]!=null))){
  const [lat0,lon0]=geometry
  const east=((lat==null?fix[8]:camera?camera.lon:lon)-lon0)*111320*Math.cos(lat0*Math.PI/180),south=(lat0-(lat==null?fix[7]:camera?camera.lat:lat))*111320
  if(speed!=null){
   if(speed>=86)scaleMode=2
   else if(speed<38)scaleMode=0
   else if(speed>=46&&(speed<76||scaleMode!==2))scaleMode=1
  }
  const zoom=[1.05,.71,.47][scaleMode]
  if(Math.abs(east)<700&&Math.abs(south)<700){
   const {paths,labels}=nearby(east,south,zoom,x,y)
   const ax=x-zoom*(east*cos-south*sin),ay=y-zoom*(east*sin+south*cos)
   paintRoads(c,paths,zoom,dark,east,south,x,y,cos,sin,ax,ay)
   const busy=[[0,0,350,132],[0,490,125,611],[x-39,y-39,x+39,y+39]]
   if(panX||panY)busy.push([230,516,570,610])
   if(calling)busy.push([350,0,800,130])
   const used=new Set()
   c.textAlign='center';c.textBaseline='middle'
   let fontSize=0
   candidate: for(const {k,s,xy,mid} of labels){
    if(used.has(s)||(k===1&&scaleMode===2))continue
    let u,v
    if(xy){
     u=ax+zoom*(xy[3]*cos-xy[4]*sin)
     v=ay+zoom*(xy[3]*sin+xy[4]*cos)
    }else{
     // The first visible midpoint is the longest eligible segment.
     for(const point of mid){
      const a=point.x-east,b=point.y-south
      const mx=x+(a*cos-b*sin)*zoom,my=y+(a*sin+b*cos)*zoom
      if(mx>35&&mx<756&&my>25&&my<590){u=mx;v=my;break}
     }
     if(u===undefined)continue
    }
    const size=k===5?25:k>=3?22:19
    if(size!==fontSize){
     c.font='600 '+size+'px DriveLatin,DriveHan,sans-serif'
     fontSize=size
    }
    const key=k+s
    let w=textWidths.get(key),h=k===5?19:17
    if(w===undefined){w=c.measureText(s).width/2+9;textWidths.set(key,w)}
    if(u-w<5||u+w>790||v<h||v+h>589)continue
    for(const rect of busy){
     if(u+w>rect[0]&&u-w<rect[2]&&v+h>rect[1]&&v-h<rect[3])continue candidate
    }
    busy.push([u-w,v-h,u+w,v+h]);used.add(s)
    if(k===6){c.fillStyle='#13694e';c.fillRect(u-w,v-14,w*2,28);c.fillStyle='#ffe697';c.fillText(s,u,v)}
    else paintName(c,key,s,k,u,v,w,dark)
   }
  }
 }
 if(fix&&(lat==null||!geometry)){
  c.save();c.fillStyle=dark?'#172131':'#ffffff';c.fillRect(234,500,326,40)
  c.font='18px sans-serif';c.textAlign='center';c.fillStyle=dark?'#e0ebfa':'#43546d'
  const hint=localStatus(fix[4])
  c.fillText(hint||'',397,527,312);c.restore()
 }
 if(lat!=null&&(!$('#emptyMap')||$('#emptyMap').hidden)){
  c.save();c.translate(x,y);c.rotate((north?course:0)*Math.PI/180)
  c.beginPath();c.arc(0,0,33,0,Math.PI*2);c.fillStyle='#087aff';c.fill();c.strokeStyle='white';c.lineWidth=4;c.stroke()
  c.fillStyle='white';c.beginPath()
  if(bearing==null)c.arc(0,0,9,0,Math.PI*2)
  else{c.moveTo(0,-20);c.lineTo(17,16);c.lineTo(0,10);c.lineTo(-17,16)}
  c.fill();c.restore()
 }
 drawMapCompass(c,rad,dark)
}
