import test from 'node:test';import assert from 'node:assert/strict';import {readFileSync} from 'node:fs';import {decode,encode} from './model.mjs';
const raw=readFileSync(new URL('./interchange.json',import.meta.url),'utf8');
test('shared fixture is accepted and stable',()=>{const m=decode(raw);assert.equal(m.items.length,6);assert.deepEqual(decode(encode(m)),m);assert.ok(m.items.some(x=>x.label==='Assembly & <test> 🥔'));assert.throws(()=>decode(raw.replace('"version":1','"version":2')));assert.throws(()=>decode(raw.replace('[10,20]','["10",20]')));});
