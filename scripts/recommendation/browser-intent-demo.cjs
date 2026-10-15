// Real Chrome UI probe. Does not edit points, call recompute, or inject session events.
const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const WebSocket=require('../../frontend/node_modules/ws');
const {root,fixtures,credentials,pool,sql}=require('./demo-utils.cjs');
const delay=ms=>new Promise(r=>setTimeout(r,ms));
const isBehaviorPost=r=>r.method==='POST'&&r.url.endsWith('/v1/events')&&typeof r.postData==='string';
const waitExpression=expression=>`Boolean(${expression})`;
const sessionHeader=headers=>Object.entries(headers).find(([key])=>key.toLowerCase()==='x-session-id')?.[1];
async function main(){
  const out=path.join(root,'backups/phase10f');
  const fixture=JSON.parse(fs.readFileSync(path.join(out,'step4b-intent-fixture.json'),'utf8'));
  assert(fixture.chosen.length>=2,'No two same-category candidates satisfy necessary bound');
  const a=fixtures().find(p=>p.persona==='a'),initialCache=pool(a.id),results=[];
  const tabs=await(await fetch('http://localhost:9224/json')).json();
  const ws=new WebSocket(tabs.find(t=>t.type==='page').webSocketDebuggerUrl);
  await new Promise(r=>ws.once('open',r));
  let serial=0;const pending=new Map(),exceptions=[],eventRequests=[];
  ws.on('message',raw=>{
    const m=JSON.parse(raw.toString());
    if(m.id){const p=pending.get(m.id);if(p){pending.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}}
    if(m.method==='Runtime.exceptionThrown') exceptions.push(m.params.exceptionDetails.text);
    if(m.method==='Network.requestWillBeSent'&&isBehaviorPost(m.params.request))
      eventRequests.push({requestId:m.params.requestId,event:JSON.parse(m.params.request.postData),sessionHeader:sessionHeader(m.params.request.headers),at:m.params.timestamp});
    if(m.method==='Network.responseReceived') {const e=eventRequests.find(e=>e.requestId===m.params.requestId);if(e)e.status=m.params.response.status;}
  });
  const send=(method,params={})=>new Promise((resolve,reject)=>{const id=++serial;pending.set(id,{resolve,reject});ws.send(JSON.stringify({id,method,params}));});
  const evaluate=async expression=>{const r=await send('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(r.exceptionDetails)throw Error(r.exceptionDetails.exception?.description||r.exceptionDetails.text);return r.result.value;};
  const wait=async expression=>{for(let i=0;i<200;i++){if(await evaluate(waitExpression(expression)))return;await delay(200);}throw Error(`Timeout: ${expression}`);};
  const home=async()=>{await send('Page.navigate',{url:'http://localhost:45175/'});await wait(`document.querySelector('[data-recommendation-source="personalized"] h3')`);};
  const rec=()=>evaluate(`(async()=>{const {api}=await import('/src/api/client.ts');return api('/v1/recommendations?k=12')})()`);
  const capture=async name=>{await evaluate(`window.scrollTo(0,document.querySelector('[data-recommendation-source]').getBoundingClientRect().top+scrollY-90)`);await delay(1200);const r=await send('Page.captureScreenshot',{format:'png'});fs.writeFileSync(path.join(out,name),Buffer.from(r.data,'base64'));};
  await send('Page.enable');await send('Runtime.enable');await send('Network.enable');
  await send('Emulation.setDeviceMetricsOverride',{width:1440,height:1000,deviceScaleFactor:1,mobile:false});
  try {
    for(let pass=1;pass<=3;pass++) {
      await send('Page.navigate',{url:'http://localhost:45175/login'});await wait(`document.querySelector('input[name="password"]')`);
      await evaluate('localStorage.clear();sessionStorage.clear()');
      await send('Page.reload');await wait(`document.querySelector('input[name="password"]')`);
      await evaluate(`(()=>{document.querySelector('[name="email"]').value=${JSON.stringify(a.email)};document.querySelector('[name="password"]').value=${JSON.stringify(credentials().DEMO_SEED_PASSWORD)};document.querySelector('form').requestSubmit()})()`);
      await wait(`sessionStorage.getItem('accessToken') && location.pathname!=='/login'`);
      await home();const before=await rec();await capture(`step6-intent-${pass}-before.png`);
      const eventStart=eventRequests.length;
      for(const p of fixture.chosen) {
        await send('Page.navigate',{url:`http://localhost:45175/products/${p.slug}`});
        await wait(`[...document.querySelectorAll('button')].some(b=>b.textContent.includes('Thêm vào giỏ'))`);
        await evaluate(`(()=>{const label=[...document.querySelectorAll('p')].find(p=>p.textContent.trim()==='Kích cỡ');if(label)label.parentElement.querySelector('button').click()})()`);
        await wait(`[...document.querySelectorAll('button')].some(b=>b.textContent.includes('Thêm vào giỏ')&&!b.disabled)`);
        await evaluate(`[...document.querySelectorAll('button')].find(b=>b.textContent.includes('Thêm vào giỏ')).click()`);
        await wait(`[...document.querySelectorAll('button')].some(b=>b.textContent.includes('Đã thêm vào giỏ'))`);
        await wait(`[...document.querySelectorAll('button')].some(b=>b.textContent.toLowerCase().includes('yêu thích')&&!b.disabled)`);
        // An existing wishlist is removed first, then added through the real UI. Removal emits no behavior.
        if(await evaluate(`[...document.querySelectorAll('button')].some(b=>b.textContent.includes('Bỏ yêu thích'))`)) {
          await evaluate(`[...document.querySelectorAll('button')].find(b=>b.textContent.includes('Bỏ yêu thích')).click()`);
          await wait(`![...document.querySelectorAll('button')].some(b=>b.textContent.includes('Bỏ yêu thích'))`);
          await delay(300);
        }
        await evaluate(`[...document.querySelectorAll('button')].find(b=>b.textContent.toLowerCase().includes('yêu thích')).click()`);
        await wait(`[...document.querySelectorAll('button')].some(b=>b.textContent.includes('Bỏ yêu thích'))`);
        await delay(300);
      }
      await home();const after=await rec();await capture(`step6-intent-${pass}-after.png`);
      assert.deepEqual(pool(a.id),initialCache,'Candidate cache changed: recompute is forbidden');
      const entered=fixture.chosen.filter(p=>after.recommendations.some(x=>x.productId===p.productId));
      const targets=fixture.chosen.map(p=>{const q=after.recommendations.find(x=>x.productId===p.productId);if(q)assert.equal(q.baseScore,p.baseScore);return{productId:p.productId,category:p.category,brand:p.brand,baseScore:p.baseScore,beforeRank:p.beforeRank,afterRank:q?after.recommendations.indexOf(q)+1:null,finalBefore:p.finalScore,finalAfter:q?.finalScore??null};});
      const sent=eventRequests.slice(eventStart).map(({event,status,sessionHeader})=>({event,status,sessionHeader}));
      for(const p of fixture.chosen)for(const type of ['VIEW_PRODUCT','ADD_TO_CART','ADD_TO_WISHLIST']) assert(sent.some(e=>e.event.productId===p.productId&&e.event.eventType===type&&e.status>=200&&e.status<300),`Missing successful UI ${type}`);
      const sessionId=await evaluate(`localStorage.getItem('behaviorSessionId')`);
      const persisted=sql(`SELECT jsonb_agg(jsonb_build_object('productId',product_id,'type',event_type,'at',created_at)) FROM user_events WHERE user_id='${a.id}' AND session_id='${sessionId}'`);
      results.push({pass,sessionId,entered:entered.map(p=>p.productId),targets,before,after,uiEvents:sent,persistedEvents:persisted,cacheUnchanged:true});
      fs.writeFileSync(path.join(out,'step6-intent.json'),JSON.stringify({fixture,results,uncaughtExceptions:exceptions},null,2));
      console.log(JSON.stringify({pass,entered:entered.map(p=>p.productId),targets,events:sent.length}));
      if(!entered.length) {console.log('STOP: necessary bound satisfied, but no target entered. Do not continue five-screen acceptance.');break;}
    }
    assert.deepEqual(exceptions,[]);
  } finally {await evaluate('localStorage.clear();sessionStorage.clear()').catch(()=>{});ws.close();}
}
module.exports={isBehaviorPost,waitExpression,sessionHeader};
if(require.main===module) main().catch(e=>{console.error(e.stack);process.exit(1)});
