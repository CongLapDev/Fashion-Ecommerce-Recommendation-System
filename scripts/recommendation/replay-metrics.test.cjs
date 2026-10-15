const {test}=require('node:test');
const assert=require('node:assert/strict');
const {random,sample,metrics,summarize,boundary}=require('./replay-metrics.cjs');
test('macro metrics count three held-out products without duplicates',()=>{
  assert.deepEqual(metrics(['a','b','b'],['a','x','y']),{precision:1/12,recall:1/3,hitRate:1,hits:1});
  assert.equal(metrics(['z'],['a','b','c']).hitRate,0);
});
test('fixed seed and paired bootstrap are deterministic, CI covers constant sample',()=>{
  assert.deepEqual(sample([1,2,3,4],3,random(7)),sample([1,2,3,4],3,random(7)));
  const rows=Array.from({length:24},()=>({precision:0,recall:0,hitRate:0}));
  assert.deepEqual(summarize(rows).precision,{macro:0,ci95:[0,0]});
  assert.deepEqual(summarize(rows),summarize(rows));
});
test('boundary never follows first held-out action',()=>{
  assert.equal(boundary('2026-10-14T10:00:10Z'),'2026-10-14T06:00:00.000Z');
  assert(Date.parse(boundary('2026-10-14T06:00:00Z'))<=Date.parse('2026-10-14T06:00:00Z'));
});
