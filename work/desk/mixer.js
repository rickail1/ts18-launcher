/* GROUPS */
const mixLimits=/* RANGES */{}
const mixKeys=groups.flatMap(g=>Object.keys(g[1]))
const factoryMix=Object.fromEntries(mixKeys.map(k=>[k,preset[k]]))
const validMix=(k,v)=>mixLimits[k]?Number.isInteger(v)&&v>=mixLimits[k][0]&&v<=mixLimits[k][1]:typeof v==='boolean'
let savedMix={...factoryMix}
try{
 const stored=JSON.parse(Car.loadMix())
 for(const k of mixKeys)if(validMix(k,stored[k]))savedMix[k]=stored[k]
}catch{}
for(const k of mixKeys)props[k]={value:savedMix[k]}
apply(props)
window.openMix=()=>{
 if(document.querySelector('#carMix'))return
 const box=document.createElement('aside')
 box.id='carMix';document.body.append(box)
 let draft={...savedMix}
 function update(k,v){
   if(!validMix(k,v))return
   draft[k]=v
   values[k]=v
   if(!radio)paint()
 }
 function sync(m){
   draft={...m}
   for(const k of mixKeys)values[k]=draft[k]
   if(!radio)paint()
 }
 function exit(){sync(savedMix);box.remove()}
 function store(){
   const diff=Object.fromEntries(mixKeys.filter(k=>draft[k]!==factoryMix[k]).map(k=>[k,draft[k]]))
   try{if(Car.saveMix(JSON.stringify(diff))){savedMix={...draft};box.remove();return}}catch{}
   box.querySelector('strong').textContent=lang('未保存，请重试','Save failed. Retry.')
 }
 box.innerHTML=EN?'<header><strong>Visualizer</strong><button>Factory settings ↗</button></header><div class="mixList"></div><div class="mixActions"><button>Reset</button><button>Cancel</button><button>Save</button></div>':'<header><strong>律动参数</strong><button>原厂设置 ↗</button></header><div class="mixList"></div><div class="mixActions"><button>恢复 APK 默认</button><button>取消</button><button>保存</button></div>'
 box.querySelector('header button').onclick=()=>{exit();Car.open(5)}
 const buttons=box.querySelectorAll('.mixActions button')
 buttons[0].onclick=()=>{sync(factoryMix);render()}
 buttons[1].onclick=exit;buttons[2].onclick=store
 function render(){
  const list=box.querySelector('.mixList');list.innerHTML=''
  const titles={鼓点:'Beat',频谱条:'Bars',内圈与旋转:'Ring & rotation'}
  const labels={kickSize:'Pulse (px)',kickDecay:'Decay (ms)',kickGate:'Threshold',audiocount:'Count',barwidth:'Width',barheight:'Height',baropacity:'Opacity',resposive:'Response',ringradius:'Radius',autobarsrotate:'Rotate',autobarsrotatespeed:'Speed (°/s)'}
  for(const [name,fields] of groups){
   const d=document.createElement('details');d.open=name==='鼓点'
   d.innerHTML='<summary>'+lang(name,titles[name])+'</summary>';list.append(d)
   for(const [k,label] of Object.entries(fields)){
    const row=document.createElement('label');d.append(row);row.title=k;row.textContent=lang(label,labels[k])
    const field=document.createElement('input');row.append(field)
    if(mixLimits[k]){
     const num=document.createElement('input');row.append(num)
     for(const [el,type] of [[field,'range'],[num,'number']]){
      el.type=type;el.min=mixLimits[k][0];el.max=mixLimits[k][1];el.step=1;el.value=draft[k]
     }
     field.oninput=()=>{num.value=field.value;update(k,+field.value)}
     num.oninput=()=>{if(num.value!==''&&num.validity.valid){field.value=num.value;update(k,+num.value)}}
     num.onchange=()=>num.value=draft[k]
    }else{
     field.type='checkbox';field.checked=draft[k];field.onchange=()=>update(k,field.checked)
    }
   }
  }
 }
 render()
}
