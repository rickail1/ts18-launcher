const drawBars=(()=>{
 const preset=/* DRIVE */{}
 const props={},values={...preset}
 function apply(changes){for(const k in changes)values[k]=changes[k].value}
 apply(props)
 let lastCanvas,lastNight,gradient,peak=26,n=0
 let phase=0,at=null,blue=null,blueRadius=-1
 // Rebuild the cached center only on radius or palette changes.
 function center(radius){
   if(blueRadius===radius)return
   if(!blue){
     blue=document.createElement('canvas')
     blue.width=blue.height=176
   }
   blueRadius=radius
   const c=blue.getContext('2d'),r=radius-5
   c.clearRect(0,0,176,176)
   const g=c.createRadialGradient(88,88,0,88,88,r*1.22)
   g.addColorStop(0,night?'#07172f':'#ffffff');g.addColorStop(.68,night?'#112f55':'#f3faff')
   g.addColorStop(.82,night?'#2976ac':'#d3e9ff');g.addColorStop(1,night?'rgba(23,102,149,0)':'rgba(211,233,255,0)')
   c.globalAlpha=night?0.8:1;c.fillStyle=g;c.fillRect(0,0,176,176)
   c.beginPath();c.arc(88,88,r,0,Math.PI*2)
   c.strokeStyle=night?'#73caff':'#1768be';c.lineWidth=1.4;c.stroke()
 }
 const heights=new Float32Array(128),dx=new Float32Array(128),dy=new Float32Array(128)
 return (el,frame,retain=0)=>{
  if(!el)return
  const ctx=el.getContext('2d'),p=values
  if(el!==lastCanvas||lastNight!==night){
   if(lastNight!==night){lastNight=night;blueRadius=-1}
   lastCanvas=el
   gradient=night?ctx.createLinearGradient(-58,-68,67,67):ctx.createLinearGradient(-63,-48,63,48)
   gradient.addColorStop(0,night?'#86fff1':'#102f89')
   gradient.addColorStop(.48,night?'#93e1ff':'#0055c6')
   gradient.addColorStop(1,night?'#c7b4ff':'#0087c9')
  }
  if(n!==p.audiocount){
   n=p.audiocount
   for(let i=0;i<n;i++){
    const a=2*Math.PI*i/n
    dx[i]=Math.sin(a);dy[i]=-Math.cos(a)
   }
  }
  if(frame)peak=Math.max(20,peak*.98,...frame)
  ctx.clearRect(0,0,176,176)
  const now=performance.now(),base=p.ringradius
  if(frame&&at!==null&&p.autobarsrotate&&now-at<350)
   phase=(phase+(now-at)*p.autobarsrotatespeed*Math.PI/180000)%(2*Math.PI)
  at=frame?now:null
  center(base)
  ctx.globalAlpha=1;ctx.drawImage(blue,0,0)
  ctx.save();ctx.translate(88,88);ctx.rotate(phase)
  ctx.strokeStyle=gradient;ctx.lineCap='round';ctx.globalAlpha=p.baropacity/100
  ctx.lineWidth=Math.min(p.barwidth*.44,Math.min(304,base*5.85)/n)
  ctx.beginPath()
  for(let i=0;i<n;i++){
   const bin=Math.floor(126*Math.min(i,n-i)/n)
   const level=frame?Math.sqrt(Math.min(1,(frame[bin]||0)/peak)):0
   const h=heights[i]=frame?heights[i]+(level-heights[i])*(.07+.008*p.resposive):heights[i]*retain
   const r=base+2+Math.min(81-base,h*p.barheight*.49)
   ctx.moveTo(base*dx[i],base*dy[i]);ctx.lineTo(r*dx[i],r*dy[i])
  }
  ctx.stroke();ctx.restore()
 }
})()
// No continuous animation loop. One draw for the newest sample only.
// On the head unit requestAnimationFrame follows display vsync. Keep PC previews at 30.
const frameBudget=1000/(/Android/i.test(navigator.userAgent)?60:30)
function frameSlot(time){return Math.floor(time/frameBudget)}
let barRAF=0,fftAt=0,lastBar=-1000,barDraws=0
function barsLive(){
 return play&&!calling&&!radio&&!document.hidden&&fftFrame?.length&&performance.now()-fftAt<350
}
// A finite release keeps the last spectrum shape and never restarts audio capture.
let releaseTimer=0,releaseEnd=0,releaseLevel=0
function paint(){
 clearTimeout(releaseTimer);releaseTimer=0
 const live=barsLive(),now=performance.now()
 let retain=0
 if(live){
  releaseEnd=0;releaseLevel=1
 }else if(releaseLevel&&!calling&&!radio&&!document.hidden){
  // The first eligible frame already advances one 80 ms step.
  if(!releaseEnd)releaseEnd=now+480
  const remaining=Math.max(0,(releaseEnd-now)/560)
  const level=remaining*remaining
  retain=level/releaseLevel
  releaseLevel=level
  if(level)releaseTimer=setTimeout(paint,80)
 }else{
  releaseEnd=releaseLevel=0
 }
 drawBars($('#media canvas'),live?fftFrame:null,retain)
}
function barTick(time=performance.now()){
 barRAF=0
 if(!barsLive())return
 // A single outstanding callback consumes only the latest FFT sample.
 if(frameSlot(time)<=frameSlot(lastBar)){
  barRAF=requestAnimationFrame(barTick)
  return
 }
 lastBar=time;barDraws++;paint()
}
function setAnimation(){
 if(document.hidden||radio||calling){clearTimeout(releaseTimer);releaseTimer=releaseLevel=releaseEnd=0}
 if(barsLive()){
  if(!barRAF&&!streaming(performance.now()))barRAF=requestAnimationFrame(barTick)
  return
 }
 cancelAnimationFrame(barRAF);barRAF=0
 if(!radio&&!document.hidden)paint()
}
document.addEventListener('visibilitychange',setAnimation)

// One vsync callback presents both layers. Capture can replace the pending FFT
// without blocking the next display frame or queuing old samples.
let streamUntil=0
function spectrumReady(){
 streamUntil=performance.now()+200
 requestDriveFrame()
}
function streaming(now){
 return now<streamUntil&&play&&!calling&&!radio&&!document.hidden
}
function drawSpectrum(time){
 const data=Car.takeSpectrum()
 if(data){
  const next=JSON.parse(data)
  if(!next.length){streamUntil=0;useFFT(null);return}
  fftFrame=next;fftAt=performance.now();streamUntil=fftAt+200
 }
 // The renderer advances rotation and eases heights toward the newest sample.
 if(barsLive()){
  cancelAnimationFrame(barRAF)
  barTick(time)
 }
}
