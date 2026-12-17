// Attach to the complete Record page after its original controls have been built.
const inCar=typeof Car!=='undefined'
let fftFrame=null,lastPacket=null,currentLine=null
function stopSpectrum(){
 useFFT(null)
 if(play&&lastPacket&&!calling&&!radio)receive([...lastPacket.slice(0,5),false],true)
}
function useFFT(frame){
 const hadFrame=!!fftFrame
 fftFrame=play&&!calling&&!radio&&frame?.length?frame:null
 fftAt=performance.now()
 if(!barRAF&&fftFrame)setAnimation()
 else if(!fftFrame&&(hadFrame||barRAF))setAnimation()
}
let lyricMotion=null,lyricPlaying=false,lyricNode=null,lyricTrack=''
const titleMoves=new Map()
function clearTitles(){
 for(const anim of titleMoves.values())anim.cancel()
 titleMoves.clear()
}
function fitTitle(el,text,force=false){
 if(!force&&el.firstElementChild&&el.textContent===text)return
 titleMoves.get(el)?.cancel()
 titleMoves.delete(el)
 const span=document.createElement('span')
 span.textContent=text;el.textContent='';el.append(span)
 const distance=span.offsetWidth-el.clientWidth
 if(distance<=0)return
 const steps=Math.ceil(distance/3),travel=steps*80,total=travel+2400
 const start='translateX(0px)',end='translateX(-'+distance+'px)'
 titleMoves.set(el,span.animate([
  {transform:start},{transform:start,offset:900/total,easing:'steps('+steps+',end)'},
  {transform:end,offset:(900+travel)/total},{transform:end}
 ],{duration:total,iterations:Infinity}))
}
function syncLyric(){
 for(const anim of titleMoves.values()){
  if(!calling&&!radio&&!document.hidden){
   if(anim.playState==='paused')anim.play()
  }else if(anim.playState!=='paused')anim.pause()
 }
 if(!lyricMotion||lyricMotion.playState==='finished')return
 if(lyricPlaying&&!calling&&!radio&&!document.hidden){
  if(lyricMotion.playState==='paused')lyricMotion.play()
 }else if(lyricMotion.playState!=='paused')lyricMotion.pause()
}
document.addEventListener('visibilitychange',syncLyric)
function fitLine(line,playing=play,track=String(song)){
 const el=$('.lyric')
 if(!el)return
 line=String(line||'').replace(/[\r\n]+/g,'　').trim()
 lyricPlaying=!!playing
 const same=currentLine===line&&lyricTrack===track
 if(same&&el===lyricNode){syncLyric();return}
 const elapsed=same&&lyricMotion?lyricMotion.currentTime||0:0
 if(lyricMotion)lyricMotion.cancel()
 lyricMotion=null;currentLine=line;lyricNode=el;lyricTrack=track
 el.classList.add('caption');el.textContent=''
 const txt=document.createElement('span');txt.textContent=line;el.appendChild(txt)
 el.classList.remove('moving')
 if(txt.offsetWidth<=el.clientWidth){syncLyric();return}
 el.classList.add('moving')
 const distance=txt.offsetWidth-el.clientWidth
 const duration=Math.max(1100,Math.min(6600,1000*distance/62))
 lyricMotion=txt.animate([{transform:'translateX(0px)'},{transform:'translateX(-'+distance+'px)'}],{duration,fill:'both',easing:'steps('+Math.max(1,Math.floor(duration/80))+',end)'})
 lyricMotion.currentTime=Math.min(elapsed,duration)
 syncLyric()
}
let staleTimer=0,clearTimer=0,anchor=-1,trackKey=''
function showProgress(){
 if(!lastPacket||radio)return
 const len=lastPacket[4]
 let pos=anchor

 if(len>0)pos=Math.min(pos,len)
 const bar=$('.progress div')
 if(!bar)return
 bar.style.width=(len>0&&pos>=0?100*pos/len:0)+'%'
 if(!$('.stamp span'))$('.stamp').innerHTML='<span></span><span></span>'
 const stamps=document.querySelectorAll('#media .stamp span')
 const times=[pos>=0?clock(pos/1000):'--:--',len>0?clock(len/1000):'--:--']
 stamps.forEach((el,i)=>{if(el.textContent!==times[i])el.textContent=times[i]})
}
function receive(packet,rebind=false){
 const [name,who,line,ms,len,advancing]=packet||[lang('等待蓝牙音乐','No music'),lang('请在手机上播放音乐','Play on phone'),'',-1,0,false]
 const key=JSON.stringify([name,who,len])
 const changed=trackKey!==key

 if(!rebind){
  clearTimeout(staleTimer);clearTimeout(clearTimer)
  if(packet){
   clearTimer=setTimeout(()=>receive(null),6500)
   if(advancing)staleTimer=setTimeout(()=>{
    if(lastPacket&&play)receive([...lastPacket.slice(0,5),false],true)
   },1800)
   if(lastPacket&&packet.every((v,i)=>v===lastPacket[i])&&play===advancing)return
  }
 }
 anchor=ms
 trackKey=key;lastPacket=packet
 const next=!!advancing&&ms>=0&&(!len||ms<len)
 if(changed||!next)fftFrame=null
 const toggle=play!==next
 play=next
 if(toggle||changed||rebind)setAnimation()
 if(radio)return
 const label=$('#media .title')
 const text=name||lang('未知曲目','Unknown track')
 fitTitle(label.firstChild,text)
 fitTitle(label.lastChild,who||'')
 fitLine(line,next,key)
 if(packet)showProgress()
 else{
  $('.progress div').style.width='0%'
  $('.stamp').innerHTML='<span>--:--</span><span>--:--</span>'
 }
 const button=$('.primary')
 if(button.dataset.play!==String(next)){
  button.dataset.play=String(next);button.innerHTML=svg(next?pause:go,32)
  button.setAttribute('aria-label',next?lang('暂停','Pause'):lang('播放','Play'))
 }
}
function applyCar(){
 document.body.classList.add('vehicle')
 $('.speed .num').textContent='–'
 $('.limit').style.visibility='hidden'
 $('.time').onclick=()=>mode(!night)
 const keys=['prev','toggle','next']
 document.querySelectorAll('.controls button').forEach((btn,i)=>{
   btn.onclick=()=>Car.transport(keys[i])
 })
 $('.scrub').outerHTML='<div class="scrub" style="cursor:default"><div class="progress"><div></div></div></div>'
 app=i=>{closeSheet();if(i===6)showSheet(i);else if(i===5)window.openMix();else Car.open(i)}
 const clockNow=()=>{
   const d=new Date()
   $('.clock').textContent=clock(d.getHours()*60+d.getMinutes())
   $('.date').innerHTML=EN?d.toLocaleDateString('en-GB',{day:'numeric',month:'short'})+'<small>'+d.toLocaleDateString('en-GB',{weekday:'short'})+'</small>':(d.getMonth()+1)+'月'+d.getDate()+'日<small>星期'+'日一二三四五六'[d.getDay()]+'</small>'
   setTimeout(clockNow,60000-Date.now()%60000+30)
 }
 fit=()=>{
   const k=Math.min(innerWidth/1280,innerHeight/720)
   $('section').style.width=1280*k+'px'
   $('section').style.height=720*k+'px'
   main.style.transform='scale('+k+')'
 }
 onresize=fit;fit();receive(null);if(typeof Vehicle!=="undefined")vehicleInit();clockNow()
}
if(document.fonts)document.fonts.ready.then(()=>{
 if(!lyricNode||!lyricNode.isConnected)return
 if(!radio)for(const el of document.querySelectorAll('#media .title b,#media .title small'))fitTitle(el,el.textContent,true)
 syncLyric()
 const text=currentLine
 lyricNode=null
 fitLine(text,lyricPlaying,lyricTrack)
})
function sizeReadouts(){
 for(const el of document.querySelectorAll('.speed .num,.speed .limit'))el.classList.toggle('three',el.textContent.trim().length>=3)
}
const readoutObserver=new MutationObserver(sizeReadouts)
for(const el of document.querySelectorAll('.speed .num,.speed .limit'))readoutObserver.observe(el,{childList:true,subtree:true,characterData:true})
sizeReadouts()
