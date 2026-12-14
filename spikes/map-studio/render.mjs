import {validate} from './model.mjs';
const esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;').replaceAll("'",'&apos;');
export function svg(m){
 const items=validate(m).items;
 const ps=items.flatMap(x=>x.points);
 const minX=Math.min(0,...ps.map(p=>p[0]))-25,minY=Math.min(0,...ps.map(p=>p[1]))-25;
 const w=Math.max(320,...ps.map(p=>p[0]))-minX+25,h=Math.max(220,...ps.map(p=>p[1]))-minY+60;
 const body=items.map(x=>{
 const p=x.points.map(p=>p.join(',')).join(' '),[a,b]=x.points[0],label=esc(x.label);
 if(x.kind==='wall'||x.kind==='door'||x.kind==='route')return '<polyline points="'+p+'" fill="none" stroke="'+(x.kind==='wall'?'#222':x.kind==='door'?'#825b20':'#176a42')+'" stroke-width="'+(x.kind==='wall'?4:2)+'" '+(x.kind==='route'?'stroke-dasharray="6 3"':'')+'/><text x="'+a+'" y="'+(b-7)+'" font-size="10">'+label+'</text>';
 return '<circle cx="'+a+'" cy="'+b+'" r="6" fill="#fff" stroke="#222" stroke-width="2"/><text x="'+(a+9)+'" y="'+(b+4)+'" font-size="10">'+label+'</text>';
 }).join('');
 return '<svg xmlns="http://www.w3.org/2000/svg" viewBox="'+[minX,minY,w,h].join(' ')+'" width="100%" role="img"><title>Synthetic mapping prototype</title><rect x="'+minX+'" y="'+minY+'" width="'+w+'" height="'+h+'" fill="white"/>'+body+'<text x="'+(minX+10)+'" y="'+(minY+h-12)+'" font-size="11">SYNTHETIC — NOT A VALIDATED EVACUATION PLAN</text></svg>';
}
