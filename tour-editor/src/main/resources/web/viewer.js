const $ = s => document.querySelector(s)
const esc = s => String(s??'').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;')
const dlg = $('dialog')
const find = (list,id) => list.find(x=>x.id===id)
let viewer, placing
function message(title,text){
  dlg.innerHTML='<h2>'+esc(title)+'</h2><p>'+esc(text)+'</p><footer><button autofocus>Закрыть</button></footer>'
  dlg.querySelector('button').onclick=()=>dlg.close()
  dlg.showModal()
}
function clearView(){
  viewer?.destroy()
  viewer=null
  placing=null
}
function showHall(rev,hall,go,where){
  const box=$('#pano')
  if(!hall?.panorama){
    box.classList.add('empty')
    box.textContent=hall?'Загрузите панораму 360° в формате JPEG или PNG 2:1':'Добавьте первый зал'
    return
  }
  const startYaw = {
    'teufelsberg_ground_1.jpg': -33, 'teufelsberg_ground_2.jpg': 131,
    'teufelsberg_inner.jpg': -122, 'teufelsberg_lookout.jpg': 12,
    'teufelsberg_roof.jpg': 99
  }[hall.panorama.source] ?? 0
  const spots=[]
  function pin(item,text,arrow,action){
    spots.push({yaw:item.yaw,pitch:item.pitch,cssClass:arrow?'pin arrow':'pin',
      createTooltipFunc:el=>{
        el.textContent=arrow?'↑':'i'
        el.title=text
        el.tabIndex=0
        el.setAttribute('role','button')
        el.setAttribute('aria-label',text)
        el.onclick=e=>{if(!placing){e.stopPropagation();action()}}
        el.onkeydown=e=>{if(e.key==='Enter')el.click()}
      }})
  }
  for(const p of rev.points.filter(p=>p.hallId===hall.id)){
    const x=find(rev.exhibits,p.exhibitId)
    if(x)pin(p,x.title,false,()=>message(x.title,[x.author,x.dating,x.description].filter(Boolean).join('\n')))
  }
  for(const l of rev.links.filter(l=>l.fromHallId===hall.id)){
    const target=find(rev.halls,l.toHallId)
    if(target)pin(l,target.name,true,()=>go(target.id))
  }
  viewer=pannellum.viewer('pano',{type:'equirectangular',panorama:hall.panorama.assetPath,
    autoLoad:true,showControls:true,hotSpots:spots,compass:false,hfov:105,yaw:where?.yaw??startYaw,pitch:where?.pitch??0,
    strings:{loadingLabel:'Загрузка…',loadButtonLabel:'Открыть панораму'}})
  box.addEventListener('click',e=>{
    if(!placing || !viewer.isLoaded() || e.target.closest('.pnlm-controls'))return
    const [pitch,yaw]=viewer.mouseEventToCoords(e)
    placing({pitch:Math.max(-90,Math.min(90,pitch)),yaw:((yaw+540)%360)-180})
  },true)
}
function play(title,rev,back,id=rev.startHallId){
  clearView()
  const hall=find(rev.halls,id)??rev.halls[0]
  if(!hall)return message('Маршрут пуст','Добавьте зал')
  const go=next=>play(title,rev,back,next)
  $('header').innerHTML=(back?'<button id="back">← Назад</button>':'')+'<strong class="grow">'+esc(title)+'</strong><select aria-label="Зал">'+rev.halls.map(h=>'<option value="'+esc(h.id)+'">'+esc(h.name)+'</option>').join('')+'</select><button id="first">К началу</button>'
  $('select').value=hall.id
  $('select').onchange=e=>go(e.target.value)
  $('#first').onclick=()=>go(rev.startHallId)
  if(back)$('#back').onclick=back
  $('main').innerHTML='<div class="play"><div id="pano"></div></div>'
  showHall(rev,hall,go)
}
