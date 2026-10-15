// Consume output of the demo-only Java probe (real OnlineRanking, no scoring reimplementation).
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {root,catalog,fixtures}=require('./demo-utils.cjs');
const text=fs.readFileSync(path.join(root,'backups/phase10f/step4b-ranking.log'),'utf8');
const line=text.split(/\r?\n/).find(l=>l.includes('DEMO_RANKING_PROBE '));
assert(line,'Run Mode Probe first');
const probe=JSON.parse(line.split('DEMO_RANKING_PROBE ')[1]);
const products=catalog(),a=fixtures().find(p=>p.persona==='a');
const top=probe.diverse.slice(0,12),topIds=new Set(top.map(p=>p.record.productId));
const threshold=Number(top[11].finalScore)/probe.maxSessionBoost;
const eligible=probe.diverse.map((p,i)=>({...products.find(x=>x.productId===p.record.productId),...p.record,beforeRank:i+1,finalScore:p.finalScore}))
  .filter(p=>!topIds.has(p.productId)&&Number(p.baseScore)>=threshold);
const categories=[...new Set(eligible.map(p=>p.categoryId))].map(id=>{
  const items=eligible.filter(p=>p.categoryId===id).sort((a,b)=>Number(b.baseScore)-Number(a.baseScore)||a.productId.localeCompare(b.productId));
  return {categoryId:id,category:items[0].category,preferred:a.preferences.preferredCategoryIds.includes(id),items};
}).filter(g=>g.items.length>=2).sort((a,b)=>Number(b.category==='Quần jeans nam')-Number(a.category==='Quần jeans nam')||Number(a.preferred)-Number(b.preferred)||Number(b.items[0].baseScore)-Number(a.items[0].baseScore));
const chosen=categories[0]?.items.slice(0,3)||[];
const result={maxSessionBoost:probe.maxSessionBoost,rank12Final:top[11].finalScore,necessaryThreshold:threshold,
  qualifierCount:eligible.length,eligible,chosen,diverseTop12:top,plainTop12:probe.plain.slice(0,12),
  caveat:'Necessary upper bound only, not sufficient: actual boost<1.5, similarity and competing boosts/diversity matter. Candidate selection is fixture choice, not score tuning.'};
fs.writeFileSync(path.join(root,'backups/phase10f/step4b-intent-fixture.json'),JSON.stringify(result,null,2));
console.log(JSON.stringify({threshold,maxSessionBoost:probe.maxSessionBoost,qualifiers:eligible.length,chosen},null,2));
