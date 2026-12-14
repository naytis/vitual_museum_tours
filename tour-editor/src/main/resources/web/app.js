const labels={DRAFT:'Черновик',REVIEW:'У куратора',ADMIN:'У администрации',APPROVED:'Выпуск разрешён',PUBLISHED:'Опубликовано',ARCHIVED:'Архив'}
let catalog,t,r,h,role='Редактор',timer
const button=(text,action,style='')=>'<button class="'+style+'" data-do="'+esc(action)+'">'+esc(text)+'</button>'
function notify(text){
  clearTimeout(timer)
  $('output').textContent=text
  $('output').hidden=false
  timer=setTimeout(()=>$('output').hidden=true,1100)
}
async function request(action,data={},file){
  const headers={'X-Museum':'1'}
  const ids={t:t?.id,r:r?.id,h:h?.id}
  if(file)Object.assign(headers,{'X-Hall':h.id,'X-Tour':t.id,'X-Revision':r.id})
  const response=await fetch('/api',{method:'POST',headers,body:file||JSON.stringify({action,...ids,...data})})
  if(!response.ok)throw Error(await response.text())
  const answer=await response.json()
  catalog=answer.catalog
  return answer.result
}
const tours=()=>catalog.museums.flatMap(m=>m.tours)
function home(){
  clearView()
  t=r=h=null
  $('header').innerHTML='<strong>Музейные экскурсии</strong><span class="grow"></span>'+button('Демо «От акулы до кита»','demo')+button('+ Музей','museum','primary')
  $('main').innerHTML='<div class="home"><h1>Экскурсии</h1>'+ (catalog.museums.map(m=>
    '<section class="panel"><div class="row"><strong class="grow">'+esc(m.name)+'</strong>'+button('+ Экскурсия','tour:'+m.id)+'</div>'+
    m.tours.map(x=>{
      const v=x.revisions.at(-1), pub=x.revisions.find(y=>y.status==='PUBLISHED')
      return '<div class="tour row"><div class="grow"><b>'+esc(x.title)+'</b><br><small>Редакция '+v.number+' · Залов '+v.halls.length+'</small></div><span class="badge">'+labels[v.status]+'</span>'+
      (pub?button('Смотреть','play:'+x.id):'')+button('Открыть','open:'+x.id,'primary')+'</div>'
    }).join('')+'</section>').join('')||'<section class="panel">Создайте музей или откройте демонстрационную экскурсию из трёх залов.</section>')+'</div>'
}
function options(items,current){
  return items.map(x=>'<option value="'+esc(x.id)+'" '+(current===x.id?'selected':'')+'>'+esc(x.name)+'</option>').join('')
}
function editor(tid=t.id,rid=r?.id,hid=h?.id,where){
  clearView()
  t=find(tours(),tid)
  r=find(t.revisions,rid)??t.revisions.at(-1)
  h=find(r.halls,hid)??find(r.halls,r.startHallId)??r.halls[0]
  const draft=r.status==='DRAFT'&&role==='Редактор'
  const roles=['Редактор','Куратор','Администрация'].map(name=>({id:name,name}))
  const versions=t.revisions.map(v=>({id:v.id,name:'№ '+v.number+' · '+labels[v.status]}))
  $('header').innerHTML=button('← Экскурсии','home')+'<strong class="grow">'+esc(t.title)+'</strong><select aria-label="Редакция" id="version">'+options(versions,r.id)+'</select><select id="role" aria-label="Роль">'+options(roles,role)+'</select>'+button('Предпросмотр','preview','primary')
  $('#version').onchange=e=>editor(t.id,e.target.value)
  $('#role').onchange=e=>{role=e.target.value;editor()}
  let side='<h2>Залы</h2>'+r.halls.map(x=>button((x.id===r.startHallId?'★  ':'')+x.name,'go:'+x.id,'hall '+(h===x?'active':''))).join('')
  if(draft)side+=button('+ Зал','hall')
  if(h&&draft){
    side+='<h3>Экспонаты</h3>'
    for(const x of r.exhibits.filter(x=>x.hallId===h.id))
      side+=button(x.title,'edit:'+x.id,'hall')
    side+=button('+ Экспонат','add')+'<h3>Метки и переходы</h3>'
    for(const p of [...r.points,...r.links].filter(p=>(p.fromHallId??p.hallId)===h.id)){
      const name=p.toHallId?'→ '+find(r.halls,p.toHallId)?.name:'ⓘ '+find(r.exhibits,p.exhibitId)?.title
      side+=button(name,'marker:'+p.id,'hall')
    }
  }
  side+='<h3>Выпуск</h3><div class="row">'+button('Проверить','validate')+button('История','history')
  if(draft)side+=button('Куратору','submit','primary')
  if(r.status==='REVIEW')side+=role==='Куратор'?button('Решение куратора','review','primary'):'<small>Выберите роль «Куратор»</small>'
  if(r.status==='ADMIN')side+=role==='Администрация'?button('Решение администрации','authorize','primary'):'<small>Выберите роль «Администрация»</small>'
  if(role==='Редактор'){
    if(r.status==='APPROVED')side+=button('Опубликовать','publish','primary')
    if(r.status==='PUBLISHED')side+=button('Экспорт','export')+button('Новая редакция','new')
  }
  side+='</div>'
  if(draft&&r.decisions.length)side+='<p>'+esc(r.decisions.at(-1).note)+'</p>'
  const tools=h&&draft?button('Панорама','upload')+button('Зал','settings')+button('+ Метка','point')+button('+ Переход','link'):''
  $('main').innerHTML='<div class="workspace"><aside>'+side+'</aside><section class="stage"><div class="bar"><strong class="grow">'+esc(h?.name)+'</strong>'+tools+'</div><div id="pano"></div><small id="hint">Потяните панораму, чтобы осмотреться. Нажмите на метку или стрелку перехода.</small></section></div>'
  showHall(r,h,id=>editor(t.id,r.id,id),where)
}

function form(title,fields,submit,extra='',label='Сохранить'){
  dlg.innerHTML='<form><h2>'+esc(title)+'</h2>'+fields+'<div class="row">'+extra+'</div><p class="danger"></p><footer><button type="button" id="cancel">Отмена</button><button class="primary">'+label+'</button></footer></form>'
  dlg.querySelectorAll('[data-do]').forEach(b=>b.type='button')
  $('#cancel').onclick=()=>dlg.close()
  $('form').onsubmit=async e=>{
    e.preventDefault()
    const data=Object.fromEntries(new FormData(e.target))
    e.submitter.disabled=true
    try{await submit(data);dlg.close()}catch(err){dlg.querySelector('p.danger').textContent=err.message}
    finally{e.submitter.disabled=false}
  }
  dlg.showModal()
}
const field=(key,label,value='',required=true)=>'<label>'+esc(label)+'<input name="'+key+'" value="'+esc(value)+'" '+(required?'required':'')+'></label>'
async function change(action,data={},file){
  const where=viewer?.isLoaded()?{pitch:viewer.getPitch(),yaw:viewer.getYaw()}:null
  const result=await request(action,data,file)
  if(['demo','tour'].includes(action)){role='Редактор';editor(result)}
  else if(action==='museum')home()
  else if(action==='new')editor(t.id,result)
  else if(action==='hall')editor(t.id,r.id,result)
  else editor(t.id,r.id,h?.id,where)
  notify('Сохранено')
}
function place(action,id){
  if(!viewer)throw Error('Сначала загрузите панораму')
  $('#pano').classList.add('placing')
  $('#hint').innerHTML='Нажмите на нужное место панорамы. '+button('Отмена','cancel')
  placing=pos=>{placing=null;change(action,{id,...pos}).catch(e=>{editor();message('Ошибка',e.message)})}
}
async function act(action,id){
  const x=find(r?.exhibits??[],id)
  switch(action){
    case 'home':return home()
    case 'open':role='Редактор';return editor(id)
    case 'cancel':return editor()
    case 'go':return editor(t.id,r.id,id)
    case 'play':{
      const tour=find(tours(),id)
      return play(tour.title,tour.revisions.find(v=>v.status==='PUBLISHED'),home)
    }
    case 'preview':return play(t.title,r,()=>editor())
    case 'demo':{
      const demo=tours().find(v=>v.title==='От акулы до кита')
      return demo?editor(demo.id):change('demo')
    }
    case 'museum':case 'tour':case 'hall':
      return form({museum:'Новый музей',tour:'Новая экскурсия',hall:'Новый зал'}[action],field('name','Название'),d=>change(action,{...d,id}))
    case 'settings':
      return form('Свойства зала',field('name','Название',h.name),d=>change('rename',d),button('Сделать стартовым','start')+button('Удалить зал','removeHall','danger'))
    case 'upload':
      return form('Панорама 360°','<label>JPEG или PNG, пропорции 2:1<input type="file" name="file" required accept="image/jpeg,image/png"></label>',d=>change('upload',{},d.file))
    case 'add':case 'edit':
      return form('Экспонат',field('name','Название',x?.title)+field('author','Автор',x?.author,false)+field('date','Датировка',x?.dating,false)+'<label>Описание<textarea rows="4" name="note" required>'+esc(x?.description)+'</textarea></label>',
        d=>change(action,{...d,id}),x?button('Удалить','delete:'+id,'danger'):'')
    case 'point':case 'link':{
      const items=action==='point'?r.exhibits.filter(x=>x.hallId===h.id).map(x=>({id:x.id,name:x.title})):r.halls.filter(x=>x.id!==h.id)
      if(!items.length)throw Error(action==='point'?'Добавьте экспонат':'Добавьте второй зал')
      return form(action==='point'?'Выберите экспонат':'Куда ведёт переход?','<select name="item">'+options(items)+'</select>',d=>place(action,d.item),'','Указать место')
    }
    case 'marker':return form('Метка','<p>Для перемещения выберите новое место на панораме.</p>',()=>place('move',id),button('Удалить','remove:'+id,'danger'),'Переместить')
    case 'removeHall':case 'delete':case 'remove':
      return form('Подтвердите удаление','<p>Связанные метки, переходы и содержимое удаляемого объекта также будут удалены.</p>',()=>change(action,{id}),'','Удалить')
    case 'history':return message('История решений',r.decisions.map(d=>new Date(d.at).toLocaleString('ru')+' · '+d.role+' · '+d.who+'\n'+(d.approved?'Согласовано':'Возврат')+' '+d.note).join('\n\n')||'Решений пока нет')
    case 'validate':return message('Проверка маршрута',await request(action)||'Маршрут готов к проверке куратором')
    case 'export':return message('Откройте файл экскурсии',await request(action))
    case 'review':case 'authorize':
      return form(role,field('name','Ваше имя')+'<label>Решение<select name="yes"><option value="true">Согласовать</option><option value="false">На доработку</option></select></label>'+field('note','Комментарий (обязателен при возврате)','',false),d=>change(action,d))
    default:return change(action)
  }
}
document.addEventListener('click',async e=>{
  const b=e.target.closest('[data-do]')
  if(!b)return
  dlg.close()
  b.disabled=true
  try{await act(...b.dataset.do.split(':'))}catch(err){message('Проверьте данные',err.message)}
  finally{b.disabled=false}
})
request('list').then(home).catch(e=>message('Ошибка',e.message))

