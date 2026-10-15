// Run against the guarded demo HTTP server; no direct event/snapshot/catalog writes.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {root,run,sql,request,loginWithBackoff:login,pool,fixtures,catalog}=require('./demo-utils.cjs');
(async()=>{
  const replay=process.argv.includes('--replay');
  const products=catalog();
  const profiles=[{persona:'guest'},...fixtures().filter(p=>['a','b','c0'].includes(p.persona)).sort((a,b)=>a.persona.localeCompare(b.persona))];
  assert.equal(profiles.length,4);
  for(const p of profiles) if(p.email) p.token=await login(p.email);
  const measurements=[];
  for(let pass=1;pass<=3;pass++) {
    const rows=[];
    for(const p of profiles) {
      const response=await request('/v1/recommendations?k=12',p.token);
      const top=response.recommendations.map((item,i)=>({...products.find(x=>x.productId===item.productId),...item,rank:i+1}));
      const candidates=pool(p.id);
      const prefs=p.preferences||{};
      rows.push({persona:p.persona,source:response.source,top,
        preferredCategoryPercent: prefs.preferredCategoryIds?100*top.filter(x=>prefs.preferredCategoryIds.includes(x.categoryId)).length/top.length:null,
        preferredBrandPercent: prefs.preferredBrandIds?100*top.filter(x=>prefs.preferredBrandIds.includes(x.brandId)).length/top.length:null,
        distinctCategories:new Set(top.map(x=>x.categoryId)).size,distinctBrands:new Set(top.map(x=>x.brandId)).size,
        positiveItems:top.filter(x=>Number(x.baseScore)>0).length,poolSize:candidates.length,
        zeroCandidates:candidates.filter(x=>Number(x.baseScore)===0).length});
    }
    measurements.push(rows);
  }
  assert.deepEqual(measurements[0],measurements[1]);assert.deepEqual(measurements[0],measurements[2]);
  const overlaps=measurements[0].flatMap((a,i)=>measurements[0].slice(i+1).map(b=>({pair:`${a.persona}/${b.persona}`,common:a.top.filter(x=>b.top.some(y=>y.productId===x.productId)).length})));
  let chronological=null;
  if(replay) {
    chronological=sql(`SELECT jsonb_agg(to_jsonb(s)) FROM (SELECT DISTINCT ON (user_id) user_id,product_id,created_at t,
      date_trunc('day',created_at)+(floor(extract(hour FROM created_at AT TIME ZONE 'UTC')/6)*interval '6 hours') b
      FROM user_events WHERE metadata->>'seedRunId'='${run}' AND event_type IN ('ADD_TO_CART','ADD_TO_WISHLIST') ORDER BY user_id,created_at DESC,id DESC)s`);
    chronological=chronological.map(h=>{
      const p=profiles.find(p=>p.id===h.user_id),row=measurements[0].find(r=>r.persona===p.persona);
      const candidates=pool(h.user_id);
      assert(candidates.every(c=>Date.parse(c.computedAt)===Date.parse(h.b)),'Replay cache must use batch boundary, not now');
      assert(Date.parse(h.b)<=Date.parse(h.t));
      const hit=row.top.some(p=>p.productId===h.product_id)?1:0;
      return {...h,persona:p.persona,precisionAt12:hit/12,recallAt12:hit};
    });
  }
  const report={seedRunId:run,mode:replay?'chronological-replay':'current-batch',stableThreeRuns:true,profiles:measurements[0],overlaps,chronological,
    limitations:'Synthetic controlled fixture; 2 users / one held-out action each for replay. No generalization or demo acceptance claim.'};
  const out=path.join(root,'backups/phase10f');fs.mkdirSync(out,{recursive:true});
  fs.writeFileSync(path.join(out,replay?'quality-replay.json':'quality-baseline.json'),JSON.stringify(report,null,2));
  console.table(report.profiles.map(({persona,source,preferredCategoryPercent,preferredBrandPercent,distinctCategories,distinctBrands,positiveItems,poolSize,zeroCandidates})=>({persona,source,preferredCategoryPercent,preferredBrandPercent,distinctCategories,distinctBrands,positiveItems,poolSize,zeroCandidates})));
  console.table(overlaps);
  for(const p of report.profiles){console.log(`TOP12 ${p.persona}`);console.table(p.top.map(({rank,productId,category,brand,price,baseScore,finalScore,source})=>({rank,productId,category,brand,price,baseScore,finalScore,source})));}
  if(chronological) console.table(chronological);
  console.log('Three serving runs identical: true');
})().catch(error=>{console.error(error.message);process.exit(1)});
