// Synthetic engineering spike only; not an evacuation route validator.
export const VERSION=1;
const kinds=new Set(['wall','door','exit','route','rally','equipment']);
const pointsOk=p=>Array.isArray(p)&&p.length===2&&p.every(n=>Number.isFinite(n)&&Math.abs(n)<=100000);
export function validate(m){
 if(!m||m.version!==VERSION||!Array.isArray(m.items)||m.items.length>2000)throw Error('Invalid map');
 const ids=new Set();
 for(const x of m.items){
  if(!x||typeof x.id!=='string'||!/^[a-zA-Z0-9_-]{1,64}$/.test(x.id)||ids.has(x.id)||!kinds.has(x.kind)||!Array.isArray(x.points)||!x.points.every(pointsOk)||typeof x.label!=='string'||x.label.length>100)throw Error('Invalid item');
  const n=x.points.length;
  if((x.kind==='wall'||x.kind==='door')?n!==2:x.kind==='route'?n<2||n>100:n!==1)throw Error('Invalid geometry');
  if(n>1&&x.points.some((p,i)=>i>0&&p[0]===x.points[i-1][0]&&p[1]===x.points[i-1][1]))throw Error('Zero segment');
  ids.add(x.id);
 }
 return {version:VERSION,items:m.items.map(x=>({id:x.id,kind:x.kind,points:x.points.map(p=>[...p]),label:x.label}))};
}
export function add(m,item){return validate({...m,items:[...m.items,item]});}
export function move(m,id,dx,dy){
 if(!m.items.some(x=>x.id===id)||!Number.isFinite(dx)||!Number.isFinite(dy))throw Error('Invalid move');
 return validate({...m,items:m.items.map(x=>x.id===id?{...x,points:x.points.map(([a,b])=>[a+dx,b+dy])}:x)});
}
export function remove(m,id){return validate({...m,items:m.items.filter(x=>x.id!==id)});}
export function encode(m){return JSON.stringify(validate(m));}
export function decode(s){if(typeof s!=='string'||s.length>2000000)throw Error('Invalid input');return validate(JSON.parse(s));}
export function toWorld([x,y],v){if(!Number.isFinite(v.scale)||v.scale<=0||!Number.isFinite(v.x)||!Number.isFinite(v.y))throw Error('Invalid viewport');return [(x-v.x)/v.scale,(y-v.y)/v.scale];}
export const empty=()=>({version:VERSION,items:[]});
