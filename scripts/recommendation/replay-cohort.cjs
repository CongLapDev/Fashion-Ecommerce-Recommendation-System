const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const {root,run,sql,request,loginWithBackoff:login,pool}=require('./demo-utils.cjs');
const {random,sample,metrics,summarize,boundary}=require('./replay-metrics.cjs');
(async()=>{
  assert.notEqual(run,'phase10f-v1','Separate run mandatory; preserve A/B');
  const users=sql(`SELECT jsonb_agg(to_jsonb(t) ORDER BY email) FROM (SELECT id,email FROM users WHERE email LIKE 'demo-g%u%-${run}@example.test' AND full_name LIKE '[synthetic:${run}]%')t`);
  assert.equal(users.length,24);
  const eligible=sql(`SELECT jsonb_agg(p.id ORDER BY p.id) FROM products p WHERE p.status='ACTIVE' AND EXISTS(SELECT 1 FROM product_variants v JOIN inventory i ON i.variant_id=v.id WHERE v.product_id=p.id AND v.is_active AND i.quantity-i.reserved_quantity>0)`);
  const trending=await request('/v1/recommendations?k=12');
  const rows=[];let commonBoundary;
  for(const u of users) {
    const events=sql(`SELECT jsonb_agg(jsonb_build_object('productId',product_id,'type',event_type,'at',created_at) ORDER BY created_at,id) FROM user_events WHERE user_id='${u.id}' AND metadata->>'seedRunId'='${run}'`);
    assert.equal(new Set(events.map(e=>e.productId)).size,14);
    assert(new Set(events.map(e=>e.at.slice(0,10))).size>=6);
    const held=events.filter(e=>['ADD_TO_CART','ADD_TO_WISHLIST'].includes(e.type)).slice(-3);
    assert.equal(new Set(held.map(e=>e.productId)).size,3);
    const b=boundary(held[0].at);commonBoundary??=b;assert.equal(commonBoundary,b);
    const training=events.filter(e=>Date.parse(e.at)<=Date.parse(b));
    assert(training.every(e=>!held.some(h=>h.productId===e.productId)),'Held-out product leaked into own history');
    assert(events.filter(e=>Date.parse(e.at)>Date.parse(b)).every(e=>held.includes(e)),'Non-held post-boundary events');
    const snapshot=sql(`SELECT to_jsonb(s) FROM user_preference_snapshots s WHERE user_id='${u.id}'`);
    assert.equal(Date.parse(snapshot.last_computed_at),Date.parse(b));
    assert.equal(snapshot.interaction_count,training.length);
    const candidates=pool(u.id);assert.equal(candidates.length,150);assert(candidates.every(c=>Date.parse(c.computedAt)===Date.parse(b)));
    const token=await login(u.email),responses=[];
    for(let i=0;i<3;i++) responses.push(await request('/v1/recommendations?k=12',token));
    assert.deepEqual(responses[0],responses[1]);assert.deepEqual(responses[0],responses[2]);assert.equal(responses[0].source,'personalized');
    const current=responses[0].recommendations.map(p=>p.productId),trend=trending.recommendations.map(p=>p.productId);
    const randomTop=sample(eligible,12,random(1042026+rows.length));
    rows.push({userId:u.id,email:u.email,b,heldOut:held,trainingEvents:training.length,top12:{current,trending:trend,random:randomTop},
      metrics:Object.fromEntries(Object.entries({current,trending:trend,random:randomTop}).map(([k,v])=>[k,metrics(v,held.map(e=>e.productId))]))});
    console.log(`Measured ${rows.length}/24 ${u.email}`);
  }
  assert(pool().every(c=>Date.parse(c.computedAt)===Date.parse(commonBoundary)),'Trending must be built at same b');
  const summary=Object.fromEntries(['current','trending','random'].map(k=>[k,summarize(rows.map(r=>r.metrics[k]))]));
  const lift=summarize(rows.map(r=>Object.fromEntries(['precision','recall','hitRate'].map(k=>[k,r.metrics.current[k]-r.metrics.trending[k]]))));
  const result={seedRunId:run,users:24,targets:72,commonBoundary,randomSeed:1042026,bootstrapReplicates:1000,bootstrapUnit:'user; paired for lift',stableThreeServingRuns:true,
    activeAvailablePool:eligible.length,summary,absoluteLiftOverTrending:lift,rows,
    limitations:'Synthetic generator aligned with category/brand assumptions; unseen held-out products but same group assumptions. Global events <= b only; static catalog/rating/stock. No inference about real customer quality. No tuning.'};
  fs.writeFileSync(path.join(root,'backups/phase10f/step4b-replay.json'),JSON.stringify(result,null,2));
  console.log(JSON.stringify({users:result.users,targets:result.targets,b:commonBoundary,summary,lift},null,2));
})().catch(e=>{console.error(e.stack);process.exit(1)});
