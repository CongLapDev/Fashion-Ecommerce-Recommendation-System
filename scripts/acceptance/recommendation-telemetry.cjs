// Live recommendation telemetry acceptance. Isolated PostgreSQL/Redis and RabbitMQ vhost; no payment provider/card entry.
const fs = require('node:fs'), path = require('node:path'), net = require('node:net');
const { spawn, execFileSync } = require('node:child_process');
const { randomUUID, randomBytes } = require('node:crypto');
const assert = require('node:assert/strict');
const { Client } = require('pg');
const root = path.resolve(__dirname, '../..'), out = path.join(root, 'backups/phase11e');
fs.mkdirSync(out, { recursive: true });
const runId = Date.now(), pgName = `phase11e-pg-${runId}`, redisName = `phase11e-redis-${runId}`, vhost = `/phase11e-${runId}`;
const rabbit = process.env.ACCEPTANCE_RABBIT_CONTAINER || 'fashion_ecommerce_rabbitmq';
const apiBase = 'http://localhost:45184/api', webBase = 'http://localhost:45185';
const password = randomBytes(24).toString('hex'), created = [], children = [], streams = [];
const report = { startedAt: new Date().toISOString(), result: 'RUNNING', scenarios: [], http: [], browserErrors: [], configuration: { scheduler: false, freshness: false, isolated: true, mockedApi: false, timezone: 'Asia/Ho_Chi_Minh' } };
let browser, db, vhostCreated = false;
const docker = (...args) => execFileSync('docker', args, { encoding: 'utf8', windowsHide: true }).trim();
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
async function waitFor(check, name, timeout = 90000) { const end = Date.now() + timeout; while (Date.now() < end) { try { if (await check()) return; } catch {} await delay(300); } throw new Error(`Timeout: ${name}`); }
async function freePort(port) { await new Promise((resolve, reject) => { const server = net.createServer(); server.once('error', reject); server.listen(port, 'localhost', () => server.close(resolve)); }); }
function service(cmd, args, options, log) { const stream = fs.createWriteStream(path.join(out, log)); streams.push(stream); const child = spawn(cmd, args, { ...options, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] }); child.stdout.pipe(stream); child.stderr.pipe(stream); children.push(child); child.on('error', e => stream.write(e.message)); }
async function sql(query, values = []) { return (await db.query(query, values)).rows; }
async function request(token, endpoint, expected = 200) {
  const response = await fetch(apiBase + endpoint, { headers: token ? { Authorization: `Bearer ${token}` } : {} });
  const result = await response.json().catch(() => ({})); report.http.push({ endpoint, status: response.status });
  assert.equal(response.status, expected, `${endpoint}: ${JSON.stringify(result.error ?? {})}`); return result.data ?? result;
}
async function mutate(token, endpoint, method, body, expected=200) {
  const response=await fetch(apiBase+endpoint,{method,headers:{'Content-Type':'application/json',...(token?{Authorization:`Bearer ${token}`}:{})},body:JSON.stringify(body)});
  const result=await response.json().catch(()=>({})); assert.equal(response.status,expected,`${method} ${endpoint}: ${JSON.stringify(result.error??{})}`);return result.data??result;
}
async function test(name, run) { await run(); report.scenarios.push({ name, result: 'PASS' }); console.log(`PASS ${name}`); }
async function account(name, role) {
  const id = randomUUID(), email = `${name}@acceptance.example`;
  await sql("INSERT INTO users(id,email,username,password_hash,full_name,status,email_verified_at) VALUES ($1,$2,$3,crypt($4,gen_salt('bf',4)),$3,'ACTIVE',now())", [id, email, name, password]);
  await sql('INSERT INTO user_roles SELECT $1,id FROM roles WHERE name=$2', [id, role]); return { id, email };
}
async function click(page, text) { assert.ok(await page.evaluate(text => { const b = [...document.querySelectorAll('button')].find(e => e.textContent.trim() === text); if (!b) return false; b.click(); return true; }, text), `Missing button ${text}`); }
const contains = (page, text) => page.waitForFunction(text => document.body.innerText.includes(text), {}, text);
async function run() {
  try {
    assert.ok(fs.existsSync(path.join(root,'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar')),'Run successful Maven package/verify before live acceptance');
    await freePort(45184); await freePort(45185);
    docker('run', '-d', '--name', pgName, '-e', 'POSTGRES_USER=acceptance', '-e', `POSTGRES_PASSWORD=${password}`, '-e', 'POSTGRES_DB=acceptance', '-p', '127.0.0.1::5432', 'postgres:16-alpine'); created.push(pgName);
    docker('run', '-d', '--name', redisName, '-p', '127.0.0.1::6379', 'redis:7-alpine'); created.push(redisName);
    docker('exec', rabbit, 'rabbitmqctl', 'add_vhost', vhost); vhostCreated = true;
    docker('exec', rabbit, 'rabbitmqctl', 'set_permissions', '-p', vhost, 'guest', '.*', '.*', '.*');
    const pgPort = JSON.parse(docker('inspect', pgName))[0].NetworkSettings.Ports['5432/tcp'][0].HostPort;
    const redisPort = JSON.parse(docker('inspect', redisName))[0].NetworkSettings.Ports['6379/tcp'][0].HostPort;
    await waitFor(() => docker('exec', pgName, 'pg_isready', '-U', 'acceptance').includes('accepting'), 'postgres');
    const settings = {
      'spring.datasource.url': `jdbc:postgresql://localhost:${pgPort}/acceptance`, 'spring.datasource.username': 'acceptance', 'spring.datasource.password': password, 'spring.datasource.driver-class-name': 'org.postgresql.Driver', 'spring.jpa.hibernate.ddl-auto': 'validate',
      'spring.data.redis.host': 'localhost', 'spring.data.redis.port': redisPort, 'spring.data.redis.password': '',
      'spring.rabbitmq.host': 'localhost', 'spring.rabbitmq.port': '5672', 'spring.rabbitmq.username': 'guest', 'spring.rabbitmq.password': 'guest', 'spring.rabbitmq.virtual-host': vhost,
      'spring.mail.host': 'localhost', 'spring.mail.port': '1', 'management.health.mail.enabled': 'false', 'app.security.jwt.secret': randomBytes(48).toString('base64'), 'app.security.jwt.access-expiration': '1h', 'app.security.allowed-origins': webBase,
      'app.frontend.base-url': webBase, 'app.order.expiration-enabled': 'false', 'app.zalopay.enabled': 'false', 'app.zalopay.reconciliation-enabled': 'false',
      'app.recommendation.scheduler.enabled': 'false', 'app.recommendation.freshness.enabled': 'false', 'server.port': '45184',
    };
    const config = path.join(out, 'runtime.properties'), jar = path.join(out, 'acceptance-backend.jar');
    fs.writeFileSync(config, Object.entries(settings).map(([k, v]) => `${k}=${v}`).join('\n'));
    fs.copyFileSync(path.join(root, 'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar'), jar);
    service('java', ['-jar', jar, '--spring.profiles.active=acceptance', '--spring.config.import=', '--debug=false', '--logging.level.org.springframework=INFO', '--logging.level.org.hibernate=INFO', '--logging.level.com.conglapdev.fashionecommerce=INFO', `--spring.config.additional-location=file:${config.replaceAll('\\', '/')}`], { cwd: out }, 'live-backend.log');
    await waitFor(async () => (await fetch(apiBase + '/actuator/health')).ok, 'backend');
    db = new Client({ host: 'localhost', port: +pgPort, user: 'acceptance', password, database: 'acceptance' }); await db.connect();
    report.flyway = (await sql('SELECT version,success FROM flyway_schema_history ORDER BY installed_rank')).at(-1); assert.deepEqual(report.flyway, { version: '22', success: true });
    await sql('CREATE EXTENSION IF NOT EXISTS pgcrypto');
    const admin=await account('qa-rec-admin','ROLE_ADMIN'),customer=await account('qa-rec-customer','ROLE_CUSTOMER'),cold=await account('qa-rec-cold','ROLE_CUSTOMER');
    const category=randomUUID(),brand=randomUUID();
    await sql("INSERT INTO categories(id,name,slug) VALUES ($1,'Telemetry shirts','telemetry-shirts')",[category]);
    await sql("INSERT INTO brands(id,name,slug) VALUES ($1,'Telemetry brand','telemetry-brand')",[brand]);
    const image='data:image/svg+xml;base64,'+Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="300" height="400"><rect width="300" height="400" fill="#e7eee3"/><path d="M75 70h150v260H75z" fill="#3f5a3c"/></svg>').toString('base64');
    const products=[];
    for(let i=0;i<14;i++){
      const id=randomUUID(),variant=randomUUID();products.push(id);
      await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status,total_sold) VALUES ($1,$2,$3,$4,$5,100000,'ACTIVE',$6)",[id,category,brand,`QA Shirt ${i+1}`,`qa-shirt-${i+1}`,14-i]);
      await sql("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES ($1,$2,$3,100000,'M','Green')",[variant,id,`QA-${i+1}`]);
      await sql('UPDATE inventory SET quantity=100 WHERE variant_id=$1',[variant]);
      await sql('INSERT INTO product_images(product_id,image_url,is_primary,sort_order) VALUES ($1,$2,true,0)',[id,image]);
    }
    const candidates=products.slice(0,8).map((id,i)=>({productId:id,baseScore:0.9-i/100,categoryId:category,brandId:brand,price:100000,computedAt:new Date().toISOString(),schemaVersion:2,ratingScore:0.5,poolOrigin:'TRENDING'}));
    docker('exec',redisName,'redis-cli','SET',`rec:${customer.id}`,JSON.stringify(candidates),'EX','3600');
    docker('exec',redisName,'redis-cli','SET','rec:trending',JSON.stringify(candidates),'EX','900');
    service(process.execPath,[path.join(root,'frontend/node_modules/vite/bin/vite.js'),'--host','localhost','--port','45185','--strictPort'],{cwd:path.join(root,'frontend'),env:{...process.env,VITE_API_URL:apiBase,VITE_GOOGLE_CLIENT_ID:''}},'live-vite.log');
    await waitFor(async()=>(await fetch(webBase)).ok,'Vite');
    const {default:puppeteer}=await import('puppeteer-core');
    browser=await puppeteer.launch({executablePath:process.env.CHROME_PATH||'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,userDataDir:path.join(out,`chrome-${runId}`).replaceAll('\\','/')});
    const customerContext=await browser.createBrowserContext(),page=await customerContext.newPage();
    await page.setViewport({width:1440,height:1050});page.setDefaultTimeout(25000);page.on('pageerror',e=>report.browserErrors.push(e.message));
    await page.goto(webBase+'/login',{waitUntil:'networkidle0'});await page.type('input[name=email]',customer.email);await page.type('input[name=password]',password);await click(page,'Đăng nhập');await page.waitForFunction(()=>!!sessionStorage.getItem('accessToken'));
    const token=await page.evaluate(()=>sessionStorage.getItem('accessToken'));
    const coldLogin=await mutate(null,'/v1/auth/login','POST',{email:cold.email,password});
    const home=await request(token,'/v1/recommendations');
    const event=(item,type='IMPRESSION',implicit=false,data=home)=>({renderId:data.renderId,productId:item.productId,token:item.telemetryToken,eventType:type,implicit});
    await test('Signed source metadata, Customer-only tokens, cold trending and cached catalog fallback provenance',async()=>{
      assert.equal(home.source,'personalized');assert.ok(home.recommendations.every(i=>i.poolSource==='PERSONALIZED'&&i.telemetryToken&&i.position>0));
      const guest=await request(null,'/v1/recommendations');assert.ok(guest.recommendations.every(i=>!i.telemetryToken));
      const coldResponse=await request(coldLogin.accessToken,'/v1/recommendations');assert.ok(coldResponse.recommendations.every(i=>i.poolSource==='TRENDING'));
      docker('exec',redisName,'redis-cli','DEL','rec:trending');
      const bootstrap=await request(null,'/v1/recommendations'),cached=await request(null,'/v1/recommendations');
      assert.ok(bootstrap.recommendations.every(i=>i.poolSource==='CATALOG_FALLBACK'));assert.ok(cached.recommendations.every(i=>i.poolSource==='CATALOG_FALLBACK'));
      report.sources={customer:home.poolSource,cold:coldResponse.poolSource,bootstrap:bootstrap.poolSource,cachedBootstrap:cached.poolSource,legacySourcePreserved:bootstrap.source==='trending'};
    });
    await test('Real parallel fast-click retry, FK reconciliation, signature/render/user guards and five-factor isolation',async()=>{
      const first=event(home.recommendations[0],'CLICK',true);
      await Promise.all([mutate(token,'/v1/recommendations/telemetry','POST',{events:[first]}),mutate(token,'/v1/recommendations/telemetry','POST',{events:[first]})]);
      const rows=await sql('SELECT event_type,count(*)::int n FROM recommendation_telemetry GROUP BY event_type ORDER BY event_type');assert.deepEqual(rows,[{event_type:'CLICK',n:1},{event_type:'IMPRESSION',n:1}]);
      await mutate(token,'/v1/recommendations/telemetry','POST',{events:[{...first,renderId:randomUUID()}]},400);
      await mutate(token,'/v1/recommendations/telemetry','POST',{events:[{...first,token:'x'+first.token}]},400);
      await mutate(coldLogin.accessToken,'/v1/recommendations/telemetry','POST',{events:[first]},400);
      await mutate(null,'/v1/recommendations/telemetry','POST',{events:[first]},401);
      await mutate(token,'/v1/recommendations/telemetry','POST',{events:home.recommendations.map(i=>event(i))});
      assert.equal((await sql('SELECT count(*)::int n FROM user_events'))[0].n,0);
      report.atomic={rows,eventsInFiveFactorTable:0,guardStatuses:[400,400,400,401]};
    });
    let lastHome,lastPdp;
    page.on('response',async response=>{if(response.request().method()!=='GET'||!response.url().startsWith(apiBase+'/v1/recommendations'))return;try{const body=await response.json();if(body.data?.renderId){if(body.data.placement==='HOME')lastHome=body.data;else lastPdp=body.data}}catch{}});
    await test('Chrome actual loaded images and viewport dwell emit HOME impressions without creating user_events',async()=>{
      await page.goto(webBase+'/',{waitUntil:'networkidle0'});await page.waitForSelector('[data-recommendation-source] img.product-img--primary');
      await page.$eval('[data-recommendation-source]',element=>element.scrollIntoView({block:'start'}));
      await waitFor(async()=>lastHome&&(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='IMPRESSION'",[lastHome.renderId]))[0].n>0,'viewport impression');
      assert.equal((await sql('SELECT count(*)::int n FROM user_events'))[0].n,0);
      await page.screenshot({path:path.join(out,'live-home-viewport.png'),fullPage:false});
      report.viewport={homeImpressions:(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='IMPRESSION'",[lastHome.renderId]))[0].n,loadedImages:true};
    });
    await test('Chrome fast click survives navigation, PDP context origins remain distinct and PDP viewport is tracked',async()=>{
      const oldRender=lastHome?.renderId;
      await page.goto(webBase+'/?fast-click='+runId,{waitUntil:'domcontentloaded'});await page.waitForSelector('[data-recommendation-source] a[href^="/products/"]');
      await waitFor(()=>!!lastHome&&lastHome.renderId!==oldRender,'fresh render');
      const render=lastHome.renderId;
      await page.$eval('[data-recommendation-source]',element=>element.scrollIntoView({block:'start'}));
      await page.click('[data-recommendation-source] a[href^="/products/"]');
      await waitFor(async()=>(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='CLICK' AND is_implicit=true",[render]))[0].n>0,'implicit navigation click');
      await page.waitForSelector('[data-recommendation-source] img.product-img--primary');await waitFor(()=>!!lastPdp,'PDP response');
      assert.ok(lastPdp.recommendations.some(i=>i.itemOrigin==='CONTEXT_AUGMENTATION'&&i.poolSource==='CATALOG_FALLBACK'));
      assert.ok(lastPdp.recommendations.filter(i=>i.itemOrigin==='POOL').every(i=>i.poolSource==='PERSONALIZED'));
      await page.$eval('[data-recommendation-source]',element=>element.scrollIntoView({block:'start'}));
      await waitFor(async()=>(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE placement='PDP' AND event_type='IMPRESSION'"))[0].n>0,'PDP exposure');
      const contextItem=lastPdp.recommendations.find(item=>item.itemOrigin==='CONTEXT_AUGMENTATION');
      const contextSlug=`qa-shirt-${products.indexOf(contextItem.productId)+1}`;
      await page.$eval(`[data-recommendation-source] a[href="/products/${contextSlug}"]`,element=>element.closest('article').parentElement.scrollIntoView({block:'center'}));
      await waitFor(async()=>(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE item_origin='CONTEXT_AUGMENTATION' AND pool_source='CATALOG_FALLBACK' AND event_type='IMPRESSION'"))[0].n>0,'signed context exposure');
      report.viewport.pdpImpressions=(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE placement='PDP' AND event_type='IMPRESSION'"))[0].n;
      report.viewport.implicitNavigationClick=true;report.viewport.contextSeparated=true;
      await customerContext.close();
    });
    const adminContext=await browser.createBrowserContext(),adminPage=await adminContext.newPage();await adminPage.setViewport({width:1440,height:1050});adminPage.setDefaultTimeout(25000);adminPage.on('pageerror',e=>report.browserErrors.push(e.message));
    await adminPage.goto(webBase+'/login',{waitUntil:'networkidle0'});await adminPage.type('input[name=email]',admin.email);await adminPage.type('input[name=password]',password);await click(adminPage,'Đăng nhập');await adminPage.waitForFunction(()=>!!sessionStorage.getItem('accessToken'));const adminToken=await adminPage.evaluate(()=>sessionStorage.getItem('accessToken'));
    await test('Admin/Guest exclusions and real recompute produce versioned coverage in the same eligible audience',async()=>{
      const adminServing=await request(adminToken,'/v1/recommendations');assert.ok(adminServing.recommendations.every(i=>!i.telemetryToken));
      await mutate(adminToken,'/v1/recommendations/telemetry','POST',{events:[event(home.recommendations[0])]},403);
      await request(coldLogin.accessToken,'/v1/admin/recommendation-metrics/overview',403);
      await sql('INSERT INTO user_preference_snapshots(user_id) VALUES ($1)',[cold.id]);
      await mutate(adminToken,`/v1/admin/recommendations/users/${customer.id}/recompute`,'POST',{});
      const coverage=await request(adminToken,'/v1/admin/recommendation-metrics/coverage');assert.equal(coverage.eligibleCustomers,2);assert.equal(coverage.coveredCustomers,1);assert.equal(coverage.coverage,50);report.coverage=coverage;
    });
    await test('Metrics reconcile weighted cohorts, TEST/legacy exclusion, min20/top1 and Admin UI desktop/mobile',async()=>{
      const overview=await request(adminToken,'/v1/admin/recommendation-metrics/overview?range=today');assert.ok(overview.counts.ctr<=100&&overview.counts.ctr>0);report.overview=overview;
      const dbCounts=(await sql("SELECT count(*)::int impressions,count(*) FILTER(WHERE EXISTS(SELECT 1 FROM recommendation_telemetry c WHERE c.impression_id=i.id AND c.event_type='CLICK' AND c.occurred_at<=$1))::int clicks FROM recommendation_telemetry i WHERE i.event_type='IMPRESSION' AND i.provenance='LIVE' AND i.occurred_at<=$1",[overview.window.asOf]))[0];
      assert.equal(overview.counts.impressions,dbCounts.impressions);assert.equal(overview.counts.clickedImpressions,dbCounts.clicks);report.database=dbCounts;
      await sql("INSERT INTO recommendation_logs(user_id,type,source,product_ids) VALUES ($1,'IMPRESSION','personalized','[]'::jsonb)",[customer.id]);
      await sql("INSERT INTO recommendation_telemetry(response_id,render_id,user_id,product_id,placement,pool_source,item_origin,position,event_type,provenance,occurred_at) VALUES ($1,$2,$3,$4,'HOME','PERSONALIZED','POOL',1,'IMPRESSION','TEST',now())",[randomUUID(),randomUUID(),customer.id,products[0]]);
      const fixed=`range=custom&from=${overview.window.from}&to=${overview.window.to}&asOf=${encodeURIComponent(overview.window.asOf)}`;
      assert.equal((await request(adminToken,'/v1/admin/recommendation-metrics/overview?'+fixed)).counts.impressions,dbCounts.impressions);
      assert.equal((await request(adminToken,'/v1/admin/recommendation-metrics/overview?range=today')).counts.impressions,dbCounts.impressions);
      assert.equal((await request(adminToken,'/v1/admin/recommendation-metrics/products?'+fixed)).length,0);assert.ok((await request(adminToken,'/v1/admin/recommendation-metrics/products?'+fixed+'&minImpressions=1')).length>0);
      await adminPage.goto(webBase+'/admin/recommendations',{waitUntil:'networkidle0'});await contains(adminPage,'Profile Coverage hiện tại');await contains(adminPage,'50%');
      await adminPage.$eval('input[type=number]',element=>{const setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(element,'1');element.dispatchEvent(new Event('input',{bubbles:true}))});
      await click(adminPage,'Áp dụng');await contains(adminPage,'QA Shirt');
      await adminPage.screenshot({path:path.join(out,'live-recommendation-metrics-desktop.png'),fullPage:true});
      await adminPage.setViewport({width:390,height:844});assert.ok(await adminPage.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
      await adminPage.screenshot({path:path.join(out,'live-recommendation-metrics-mobile.png'),fullPage:true});
      report.provenance={testAndLegacyExcluded:true,defaultMinimum:20,topMinimumOne:true};
    });
    await test('Live rate limit is enforced without duplicating exposures or contaminating five-factor events',async()=>{
      docker('exec',redisName,'redis-cli','DEL',`ratelimit:telemetry:${customer.id}`);
      const e=event(home.recommendations[0],'CLICK',true);for(let i=0;i<60;i++)await mutate(token,'/v1/recommendations/telemetry','POST',{events:[e]});await mutate(token,'/v1/recommendations/telemetry','POST',{events:[e]},429);
      report.rateLimit={allowed:60,rejectedStatus:429};
      report.eventTypes=await sql('SELECT event_type,count(*)::int n FROM user_events GROUP BY event_type');assert.ok(report.eventTypes.every(r=>!['IMPRESSION','CLICK'].includes(r.event_type)));
      const invalid=(await sql("SELECT count(*)::int n FROM recommendation_telemetry c LEFT JOIN recommendation_telemetry i ON i.id=c.impression_id WHERE c.event_type='CLICK' AND (i.id IS NULL OR i.event_type<>'IMPRESSION')"))[0].n;assert.equal(invalid,0);report.invalidClickParents=invalid;
    });
    assert.deepEqual(report.browserErrors,[]);report.result='PASS';report.finishedAt=new Date().toISOString();

  } catch (error) {
    report.result='FAIL'; report.failure=error.stack; process.exitCode=1; console.error(error.message);
    if(browser) for(const [i,page] of (await browser.pages()).entries()) if(page.url().startsWith(webBase)) {await page.screenshot({path:path.join(out,`failure-${i}.png`),fullPage:true}).catch(()=>{}); report.failurePage=(await page.evaluate(()=>document.body.innerText)).slice(-1800);}
  } finally {
    if(browser)await browser.close();if(db)await db.end();
    for(const child of children.reverse()){child.kill();await waitFor(()=>child.exitCode!==null||child.signalCode!==null,'child exit',10000).catch(()=>{})}
    for(const stream of streams)stream.end();report.cleanup=[];
    if(vhostCreated){try{docker('exec',rabbit,'rabbitmqctl','delete_vhost',vhost);report.cleanup.push(vhost)}catch{process.exitCode=1}}
    for(const name of created.reverse()){try{docker('rm','-f',name);report.cleanup.push(name)}catch{process.exitCode=1}}
    fs.rmSync(path.join(out,'runtime.properties'),{force:true});fs.writeFileSync(path.join(out,'live-acceptance.json'),JSON.stringify(report,null,2));console.log(`Acceptance ${report.result}`);
  }
}
run();
