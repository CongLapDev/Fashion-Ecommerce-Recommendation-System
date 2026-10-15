const assert=require('node:assert/strict');
function random(seed) { let s=seed>>>0; return ()=>{s=(Math.imul(1664525,s)+1013904223)>>>0;return s/4294967296;}; }
function sample(items,n,rng) {
  const a=[...items];for(let i=a.length-1;i>0;i--){const j=Math.floor(rng()*(i+1));[a[i],a[j]]=[a[j],a[i]];}return a.slice(0,n);
}
function metrics(top,targets) {
  const relevant=new Set(targets),predicted=new Set(top.slice(0,12));
  assert(relevant.size>0);const hits=[...relevant].filter(id=>predicted.has(id)).length;
  return {precision:hits/12,recall:hits/relevant.size,hitRate:Number(hits>0),hits};
}
const mean=a=>a.reduce((s,x)=>s+x,0)/a.length;
function percentile(a,p) {const b=[...a].sort((x,y)=>x-y),at=p*(b.length-1),i=Math.floor(at);return b[i]+(b[Math.ceil(at)]-b[i])*(at-i);}
function summarize(rows,seed=1042026) {
  assert(rows.length>0);const rng=random(seed),keys=['precision','recall','hitRate'];
  const draws=Object.fromEntries(keys.map(k=>[k,[]]));
  for(let b=0;b<1000;b++) {
    const resampled=Array.from({length:rows.length},()=>rows[Math.floor(rng()*rows.length)]);
    for(const k of keys) draws[k].push(mean(resampled.map(r=>r[k])));
  }
  return Object.fromEntries(keys.map(k=>[k,{macro:mean(rows.map(r=>r[k])),ci95:[percentile(draws[k],.025),percentile(draws[k],.975)]}]));
}
function boundary(t) {return new Date(Math.floor(Date.parse(t)/(6*3600000))*6*3600000).toISOString();}
module.exports={random,sample,metrics,summarize,boundary};
