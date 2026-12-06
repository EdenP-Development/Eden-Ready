import test from 'node:test';import assert from 'node:assert/strict';
import {empty,add,move,remove,encode,decode,toWorld} from './model.mjs';import {svg} from './render.mjs';
const wall={id:'w1',kind:'wall',points:[[0,0],[100,0]],label:'Wall'};
test('round trip and immutability',()=>{const m=add(empty(),wall);const n=move(m,'w1',5,10);assert.deepEqual(decode(encode(n)),n);assert.deepEqual(m.items[0].points,[[0,0],[100,0]]);assert.equal(remove(n,'w1').items.length,0)});
test('reject invalid input',()=>{const m=add(empty(),wall);assert.throws(()=>add(m,wall));assert.throws(()=>add(empty(),{...wall,points:[[0,0],[0,0]]}));assert.throws(()=>decode('{"version":2,"items":[]}'));assert.throws(()=>move(m,'w1',Infinity,0));assert.throws(()=>add(empty(),{...wall,points:[[NaN,0],[2,0]]}));});
test('viewport inversion',()=>assert.deepEqual(toWorld([30,50],{x:10,y:10,scale:2}),[10,20]));
test('safe SVG label escaping',()=>{const m=add(empty(),{...wall,label:'<script>&"'});assert.ok(svg(m).includes('&lt;script&gt;&amp;&quot;'));assert.ok(!svg(m).includes('<script>'));});
test('supported marker and route geometry',()=>{let m=empty();for(const kind of ['door','exit','route','rally','equipment'])m=add(m,{id:kind,kind,label:kind,points:['door','route'].includes(kind)?[[0,0],[10,10]]:[[5,5]]});assert.equal(decode(encode(m)).items.length,5);});
