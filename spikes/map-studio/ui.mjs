import {empty,add,move,remove,encode,decode} from './model.mjs';
import {svg} from './render.mjs';
const $=id=>document.getElementById(id);
let m=empty(),history=[],zoom=1,seq=0;
function draw(){
 $('map').innerHTML=svg(m);
 $('map').firstElementChild.style.width=(zoom*100)+'%';
 const old=$('object').value;$('object').replaceChildren(...m.items.map(x=>new Option(x.label||x.kind,x.id)));
 if(m.items.some(x=>x.id===old))$('object').value=old;
}
function change(fn){try{const next=fn();history.push(m);if(history.length>100)history.shift();m=next;draw();$('status').textContent='Updated (memory only)';}catch(e){$('status').textContent=e.message;}}
$('add').onclick=()=>change(()=>{let id;do{id='item-'+(++seq)}while(m.items.some(x=>x.id===id));const raw=$('points').value.split(';').map(p=>p.split(',').map(x=>x.trim()));if(raw.some(p=>p.length!==2||p.some(x=>!x)))throw Error('Enter coordinate pairs');return add(m,{id,kind:$('kind').value,label:$('label').value,points:raw.map(p=>p.map(Number))});});
for(const [id,x,y] of [['left',-5,0],['right',5,0],['up',0,-5],['down',0,5]])$(id).onclick=()=>change(()=>move(m,$('object').value,x,y));
$('remove').onclick=()=>change(()=>remove(m,$('object').value));
$('undo').onclick=()=>{if(history.length){m=history.pop();draw();}};
$('zoomIn').onclick=()=>{zoom=Math.min(3,zoom+.25);draw();};
$('zoomOut').onclick=()=>{zoom=Math.max(.5,zoom-.25);draw();};
$('export').onclick=()=>{const u=URL.createObjectURL(new Blob([encode(m)],{type:'application/json'}));const a=document.createElement('a');a.href=u;a.download='synthetic-map.json';a.click();setTimeout(()=>URL.revokeObjectURL(u),1000);};
$('import').onchange=async()=>{const f=$('import').files[0];if(!f)return;if(f.size>2000000){$('status').textContent='File too large';return;}try{const s=await f.text();change(()=>decode(s));}catch(e){$('status').textContent=e.message;}};
$('print').onclick=()=>{const prior=zoom;zoom=1;draw();window.print();zoom=prior;draw();};draw();
