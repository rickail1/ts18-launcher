// Local coordinates are metres east and south of the last loaded block.
let geometry=null,fix=null,panX=0,panY=0,resetPan,heading=0,scaleMode=0
let roadBounds=[],roadCache=null
const textWidths=new Map()
// Four existing paths, one stroke per road class.
const dayRoads=['','#95a8bc','#718fac','#4779a5','#d88220']
const nightRoads=['','#485d77','#607895','#849ab4','#be905a']
if(document.fonts)document.fonts.ready.then(()=>textWidths.clear())
function roadData(data){
 geometry=data;roadCache=null;textWidths.clear()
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
 const paths=Array.from({length:5},()=>new Path2D()),visible=[]
 const reach=radius+140
 for(const {w,l,r,t,b} of roadBounds){
  if(l>east+reach||r<east-reach||t>south+reach||b<south-reach)continue
  visible.push(w)
  const path=paths[w[0]]
  if(!w[0]||!path)continue
  path.moveTo(w[3],w[4])
  for(let i=5;i<w.length;i+=2)path.lineTo(w[i],w[i+1])
 }
 roadCache={e:east,s:south,radius:reach,paths,visible}
 return roadCache
}
function position(data){
 const prev=fix
 fix=data
 const sign=$('.speed .limit'),value=data[6]
 const valid=data[0]!=null&&Number.isInteger(value)&&value>=10&&value<=130&&value%5===0
 if(sign.textContent!==(valid?String(value):''))sign.textContent=valid?String(value):''
 sign.style.visibility=valid?'visible':'hidden'
 sign.setAttribute('aria-label',valid?'离线参考限速 '+value+' km/h':'限速未知')
 if(data[3]!=null)heading=data[3];else if(data[0]==null)heading=0
 if(prev&&data[0]!=null&&prev[0]!=null&&prev[2]===data[2]&&prev[3]===data[3]&&prev[0]===data[0]&&prev[1]===data[1])return
 if(prev&&data[2]===0&&prev[2]===0&&data[0]!=null&&prev[0]!=null&&Math.abs(data[0]-prev[0])+Math.abs(data[1]-prev[1])<.00003&&performance.now()-lastRoadDraw<4000)return
 renderRoads()
}
let lastRoadDraw=-5000
function centerMap(){panX=panY=0;clearTimeout(resetPan);renderRoads()}
function setupMap(){
 $('#map').innerHTML='<canvas id="roads" width="1280" height="720"></canvas><small class="credit">© OpenStreetMap contributors · Mapsforge</small>'
 const canvas=$('#roads')
 let drag,dragTimer=0
 canvas.onpointerdown=e=>{drag=[e.clientX,e.clientY,panX,panY];clearTimeout(resetPan);canvas.setPointerCapture(e.pointerId)}
 canvas.onpointermove=e=>{
  if(!drag)return
  const scale=1280/canvas.getBoundingClientRect().width
  panX=Math.min(520,Math.max(-520,drag[2]+(e.clientX-drag[0])*scale));panY=Math.min(350,Math.max(-350,drag[3]+(e.clientY-drag[1])*scale))
  if(!dragTimer)dragTimer=setTimeout(()=>{
   dragTimer=0;renderRoads()
  },Math.max(0,125-(performance.now()-lastRoadDraw)))
 }
 canvas.onpointerup=canvas.onpointercancel=()=>{drag=null;resetPan=setTimeout(centerMap,6500)}
 $('.road').textContent='回到当前位置';$('.road').onclick=centerMap
 $('.compass').onclick=()=>{north=!north;options.north=north;saveOptions();centerMap()}
 $('.limit').style.visibility='hidden'
 north=!!options.north
 renderRoads()
}
function renderRoads(){
 lastRoadDraw=performance.now()
 const cv=$('#roads');if(!cv)return
 const c=cv.getContext('2d'),[lat,lon,speed,bearing]=fix||[]
 const dark=night
 $('.compass').style.visibility='visible'
 const angle=north?0:-heading,rad=angle*Math.PI/180,cos=Math.cos(rad),sin=Math.sin(rad)
 main.classList.toggle('north',north)
 $('#needle').style.transform='rotate('+angle+'deg)'
 $('#N').setAttribute('transform','translate(0 -30) rotate('+(-angle)+')')
 $('.compass').title=north?'正北朝上':'车头朝上'
 $('.compass').setAttribute('aria-label',$('.compass').title)
 const speedText=speed==null?'–':String(speed)
 if($('.num').textContent!==speedText)$('.num').textContent=speedText
 c.clearRect(0,0,1280,720)
 const x=397+panX,y=316+panY
 $('.road').style.display=panX||panY?'':'none'
 if(geometry&&(lat!=null||(fix&&fix[7]!=null))){
  const [lat0,lon0]=geometry
  const east=((lat==null?fix[8]:lon)-lon0)*111320*Math.cos(lat0*Math.PI/180),south=(lat0-(lat==null?fix[7]:lat))*111320
  if(speed!=null){
   if(speed>=86)scaleMode=2
   else if(speed<38)scaleMode=0
   else if(speed>=46&&(speed<76||scaleMode!==2))scaleMode=1
  }
  const zoom=[1.05,.71,.47][scaleMode],labels=[]
  if(Math.abs(east)<700&&Math.abs(south)<700){
   const {paths,visible}=nearby(east,south,zoom,x,y)
   const ax=x-zoom*(east*cos-south*sin),ay=y-zoom*(east*sin+south*cos)
   for(const w of visible){
    const rank=w[0],name=w[1],ref=w[2]
    if(!rank){
     labels.push([5,name,ax+zoom*(w[3]*cos-w[4]*sin),ay+zoom*(w[3]*sin+w[4]*cos)])
     continue
    }
    if(!name&&!ref)continue
    let best=0,mid=null
    for(let i=5;i<w.length;i+=2){
     const vx=w[i-2]-w[i],vy=w[i-1]-w[i+1],len=vx*vx+vy*vy
     if(!len)continue
     const dx=w[i]-east,dy=w[i+1]-south
     if(len>best){
      const a=dx+vx*.5,b=dy+vy*.5
      const mx=x+(a*cos-b*sin)*zoom,my=y+(a*sin+b*cos)*zoom
      if(mx>35&&mx<756&&my>25&&my<590){best=len;mid=[mx,my]}
     }
    }
    if(mid&&ref)labels.push([6,ref,...mid])
    if(mid&&name&&(rank>1||scaleMode<2))labels.push([rank,name,...mid])
   }
   c.save()
   c.beginPath();c.rect(0,0,840,632);c.clip()
   c.setTransform(zoom*cos,zoom*sin,-zoom*sin,zoom*cos,ax,ay)
   c.lineCap='round';c.lineJoin='round'
   for(let k=1;k<=4;k++){
    c.lineWidth=[0,6,10,15,20][k]*(scaleMode===2?.76:1)/zoom
    c.strokeStyle=(dark?nightRoads:dayRoads)[k]
    c.stroke(paths[k])
   }
   c.restore()
   const busy=[[0,0,350,132],[0,490,125,611],[x-39,y-39,x+39,y+39]]
   if(panX||panY)busy.push([230,516,570,610])
   if(calling)busy.push([350,0,800,130])
   const used=new Set()
   c.textAlign='center';c.textBaseline='middle'
   for(const [k,s,u,v] of labels.sort((a,b)=>b[0]-a[0])){
    if(!s||used.has(s))continue
    c.font='600 '+(k===5?25:k>=3?22:19)+'px DriveLatin,DriveHan,sans-serif'
    const key=k+s
    let w=textWidths.get(key),h=k===5?19:17
    if(w===undefined){w=c.measureText(s).width/2+9;textWidths.set(key,w)}
    if(u-w<5||u+w>790||v<h||v+h>589||busy.some(([l,t,r,b])=>u+w>l&&u-w<r&&v+h>t&&v-h<b))continue
    busy.push([u-w,v-h,u+w,v+h]);used.add(s)
    if(k===6){c.fillStyle='#13694e';c.fillRect(u-w,v-14,w*2,28);c.fillStyle='#ffe697'}
    else{c.lineWidth=4;c.strokeStyle=dark?'#172131':'#f7faff';c.strokeText(s,u,v);c.fillStyle=dark?'#f1f6ff':k===5?'#304766':'#172d48'}
    c.fillText(s,u,v)
   }
  }
 }
 if(lat==null&&fix&&fix[7]!=null){
  c.save();c.fillStyle=dark?'#172131':'#ffffff';c.fillRect(234,500,326,40)
  c.font='18px sans-serif';c.textAlign='center';c.fillStyle=dark?'#e0ebfa':'#43546d'
  c.fillText(fix[4],397,527);c.restore()
 }
 if(lat!=null){
  c.save();c.translate(x,y);c.rotate((north?heading:0)*Math.PI/180)
  c.beginPath();c.arc(0,0,33,0,Math.PI*2);c.fillStyle='#087aff';c.fill();c.strokeStyle='white';c.lineWidth=4;c.stroke()
  c.fillStyle='white';c.beginPath()
  if(bearing==null)c.arc(0,0,9,0,Math.PI*2)
  else{c.moveTo(0,-20);c.lineTo(17,16);c.lineTo(0,10);c.lineTo(-17,16)}
  c.fill();c.restore()
 }
}
