// Live dashboard acceptance. Isolated PostgreSQL/Redis and RabbitMQ vhost; no payment provider/card entry.
const fs = require('node:fs'), path = require('node:path'), net = require('node:net');
const { spawn, execFileSync } = require('node:child_process');
const { randomUUID, randomBytes } = require('node:crypto');
const assert = require('node:assert/strict');
const { Client } = require('pg');
const root = path.resolve(__dirname, '../..'), out = path.join(root, 'backups/phase11d');
fs.mkdirSync(out, { recursive: true });
const runId = Date.now(), pgName = `phase11d-pg-${runId}`, redisName = `phase11d-redis-${runId}`, vhost = `/phase11d-${runId}`;
const rabbit = process.env.ACCEPTANCE_RABBIT_CONTAINER || 'fashion_ecommerce_rabbitmq';
const apiBase = 'http://localhost:45182/api', webBase = 'http://localhost:45183';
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
  const result=await response.json(); assert.equal(response.status,expected,`${method} ${endpoint}: ${JSON.stringify(result.error??{})}`);return result.data??result;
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
    await freePort(45182); await freePort(45183);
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
      'app.recommendation.scheduler.enabled': 'false', 'app.recommendation.freshness.enabled': 'false', 'server.port': '45182',
    };
    const config = path.join(out, 'runtime.properties'), jar = path.join(out, 'acceptance-backend.jar');
    fs.writeFileSync(config, Object.entries(settings).map(([k, v]) => `${k}=${v}`).join('\n'));
    fs.copyFileSync(path.join(root, 'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar'), jar);
    service('java', ['-jar', jar, '--spring.profiles.active=acceptance', '--spring.config.import=', '--debug=false', '--logging.level.org.springframework=INFO', '--logging.level.org.hibernate=INFO', '--logging.level.com.conglapdev.fashionecommerce=INFO', `--spring.config.additional-location=file:${config.replaceAll('\\', '/')}`], { cwd: out }, 'live-backend.log');
    await waitFor(async () => (await fetch(apiBase + '/actuator/health')).ok, 'backend');
    db = new Client({ host: 'localhost', port: +pgPort, user: 'acceptance', password, database: 'acceptance' }); await db.connect();
    report.flyway = (await sql('SELECT version,success FROM flyway_schema_history ORDER BY installed_rank')).at(-1); assert.deepEqual(report.flyway, { version: '21', success: true });
    await sql('CREATE EXTENSION IF NOT EXISTS pgcrypto');
    const admin = await account('qa-dashboard-admin', 'ROLE_ADMIN'), customer = await account('qa-dashboard-customer', 'ROLE_CUSTOMER');
    const category = randomUUID(), brand = randomUUID(), product = randomUUID(), variant = randomUUID();
    await sql("INSERT INTO categories(id,name,slug) VALUES ($1,'QA Category','qa')", [category]); await sql("INSERT INTO brands(id,name,slug) VALUES ($1,'QA Brand','qa')", [brand]);
    await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES ($1,$2,$3,'QA Shirt','qa-shirt',100000,'ACTIVE')", [product, category, brand]);
    await sql("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES ($1,$2,'QA-SKU',100000,'M','Black')", [variant, product]);
    await sql('UPDATE inventory SET quantity=3,reorder_threshold=5 WHERE variant_id=$1', [variant]);
    const now = new Date(), today = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(now);
    const ago = days => new Date(now.getTime() - days * 86400000);
    async function order(code, method, state, paid, days, subtotal, discount, deliveredDays) {
      const id = randomUUID();
      await sql(`INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,discount_amount,shipping_fee,total_amount,status,payment_status,payment_method,ordered_at)
        VALUES ($1,$2,$3,'QA Receiver','0900000000','HCM','Q1','QA Street',$4,$5,30000,$6,$7,$8,$9,$10)`, [id,code,customer.id,subtotal,discount,subtotal-discount+30000,state,paid,method,ago(days)]);
      await sql("INSERT INTO order_status_history(order_id,status,created_at) VALUES ($1,'PENDING',$2)", [id,ago(days)]);
      if (deliveredDays !== undefined) await sql("INSERT INTO order_status_history(order_id,status,created_at) VALUES ($1,'DELIVERED',$2)", [id,ago(deliveredDays)]);
      await sql(`INSERT INTO order_items(order_id,product_id,variant_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal,category_id_snapshot,category_name_snapshot,net_amount_snapshot)
        VALUES ($1,$2,$3,'=QA Shirt','QA-SKU',$4,1,$4,$5,'QA Category',$6)`, [id,product,variant,subtotal,category,subtotal-discount]);
      return id;
    }
    await order('QA-SALE','COD','DELIVERED','PAID',0,100000,10000,0);
    const returned = await order('QA-OLD-RETURN','COD','RETURNED','PAID',45,200000,20000,40);
    await sql("INSERT INTO order_returns(order_id,user_id,status,reason,requested_at,decided_at,decided_by) VALUES ($1,$2,'APPROVED','QA',now()-interval '1 minute',now(),$3)", [returned,customer.id,admin.id]);
    await order('QA-COD-OLD','COD','PENDING','PENDING',50,100000,0);
    await order('QA-COD-NEW','COD','PENDING','PENDING',0,100000,0);
    await order('QA-ZALO-PENDING','ZALOPAY','PENDING','PENDING',0,100000,0);
    service(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45183', '--strictPort'], { cwd: path.join(root, 'frontend'), env: { ...process.env, VITE_API_URL: apiBase, VITE_GOOGLE_CLIENT_ID: '' } }, 'live-vite.log');
    await waitFor(async () => (await fetch(webBase)).ok, 'Vite');
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, userDataDir: path.join(out, `chrome-${runId}`).replaceAll('\\','/') });
    const page = await browser.newPage(); await page.setViewport({ width: 1440, height: 1100 }); page.setDefaultTimeout(20000); page.on('pageerror', e => report.browserErrors.push(e.message));
    const downloadDir=path.join(out,`downloads-${runId}`);fs.mkdirSync(downloadDir,{recursive:true});
    await (await page.createCDPSession()).send('Browser.setDownloadBehavior',{behavior:'allow',downloadPath:downloadDir});
    await page.goto(webBase + '/login', { waitUntil: 'networkidle0' }); await page.type('input[name=email]', admin.email); await page.type('input[name=password]', password); await click(page, 'Đăng nhập');
    await page.waitForFunction(() => !!sessionStorage.getItem('accessToken')); const token = await page.evaluate(() => sessionStorage.getItem('accessToken'));
    await test('Live financial SQL reconciliation: separate SALE/RETURN periods, no shipping, negative adjusted and correct AOV', async () => {
      const current = await request(token, '/v1/admin/dashboard/overview?range=today'); report.overview = current;
      assert.equal(current.current.deliveredRevenue, 90000); assert.equal(current.current.returnDeduction, 180000); assert.equal(current.current.adjustedRevenue, -90000); assert.equal(current.current.aov, 90000);
      const q = `range=custom&from=${today}&to=${today}&asOf=${encodeURIComponent(current.window.asOf)}`;
      const series = await request(token, '/v1/admin/dashboard/series?' + q); assert.equal(series.categories.reduce((n,c) => n+c.adjustedRevenue,0), -90000);
      report.database = await sql('SELECT kind,sum(amount)::text amount,count(*)::int count FROM order_reporting_events WHERE event_at>=($1::date AT TIME ZONE $2) AND event_at<=now() GROUP BY kind ORDER BY kind', [today,'Asia/Ho_Chi_Minh']);
      report.categories = series.categories;
    });
    await test('Live COD-only queue and independent recent orders, auth/range guards and binary CSV injection defense', async () => {
      const ops = await request(token, '/v1/admin/dashboard/operations'); assert.equal(ops.codPending.count,2); assert.equal(ops.codPending.oldest[0].orderNumber,'QA-COD-OLD'); assert.ok(ops.codPending.oldest.every(o => o.paymentMethod==='COD'));
      report.operations = ops; assert.equal((await request(token, '/v1/admin/dashboard/recent-orders')).length,5);
      const filtered = await request(token, '/v1/admin/orders?paymentMethod=COD&status=PENDING'); assert.equal(filtered.totalElements,2);
      await request(null, '/v1/admin/dashboard/overview',401); await request(token, '/v1/admin/dashboard/overview?range=custom&from=2020-01-01&to='+today,400);
      const response = await fetch(apiBase+'/v1/admin/dashboard/export?range=today',{headers:{Authorization:`Bearer ${token}`}}); assert.equal(response.status,200);
      const bytes = Buffer.from(await response.arrayBuffer()); assert.equal(bytes.subarray(0,3).toString('hex'),'efbbbf'); assert.ok(bytes.toString('utf8').includes("\"'=QA Shirt\"")); assert.match(bytes.toString('utf8'),/,-90000/);
      report.csv = { bom: true, formulaEscaped: true, negativeNumericPreserved: true, bytes: bytes.length };
    });
    await test('Chrome /admin renders financial report, range switch leaves operations unchanged, download uses displayed period', async () => {
      await page.goto(webBase+'/admin',{waitUntil:'networkidle0'}); await contains(page,'Doanh thu sau điều chỉnh'); await contains(page,'QA-COD-OLD');
      assert.equal(await page.$eval('nav a[href="/admin"]', e=>e.classList.contains('active')),true);
      await click(page,'Hôm nay'); await contains(page,`Kỳ đang hiển thị: ${today}`); await contains(page,'90.000');
      const before=(await request(token,'/v1/admin/dashboard/operations')).codPending.count;
      await click(page,'7 ngày'); await page.waitForFunction(()=>[...document.querySelectorAll('button')].some(b=>b.textContent==='Xuất CSV'&&!b.disabled));
      assert.equal((await request(token,'/v1/admin/dashboard/operations')).codPending.count,before);
      const csvResponse = page.waitForResponse(r=>r.url().includes('/v1/admin/dashboard/export?') && r.request().method()==='GET'); await click(page,'Xuất CSV'); assert.equal((await csvResponse).status(),200);
      await waitFor(()=>fs.readdirSync(downloadDir).some(name=>name.endsWith('.csv')),'Chrome CSV download');
      const downloaded=fs.readFileSync(path.join(downloadDir,fs.readdirSync(downloadDir).find(name=>name.endsWith('.csv'))));
      assert.equal(downloaded.subarray(0,3).toString('hex'),'efbbbf');assert.match(downloaded.toString('utf8'),/,-90000/);report.csv.chromeDownloaded=true;
      await page.screenshot({path:path.join(out,'live-dashboard-desktop.png'),fullPage:true});
    });
    await test('Chrome COD and order detail links apply filters; review link and mobile dashboard are usable', async () => {
      await page.click('a[href="/admin/orders?paymentMethod=COD&status=PENDING"]'); await contains(page,'QA-COD-OLD');
      assert.deepEqual(await page.$$eval('select', elements=>elements.map(e=>e.value)),['','COD']);
      assert.ok(!(await page.evaluate(()=>document.body.innerText)).includes('QA-ZALO-PENDING'));
      await page.goto(webBase+'/admin',{waitUntil:'networkidle0'}); await page.click('a[href*="orderId="]'); await page.waitForSelector('dialog[open]'); await contains(page,'QA-COD-OLD');
      await page.goto(webBase+'/admin',{waitUntil:'networkidle0'}); await page.click('a[href="/admin/reviews?status=PENDING"]'); await contains(page,'Đánh giá');
      await page.goto(webBase+'/admin',{waitUntil:'networkidle0'}); await page.setViewport({width:390,height:844}); assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
      await page.screenshot({path:path.join(out,'live-dashboard-mobile.png'),fullPage:true});
    });
    await test('Chrome 30-second polling pauses hidden and stale data survives a real network outage', async () => {
      await page.setViewport({width:1440,height:1100});
      let opsCalls=0; const listener=r=>{if(r.url().endsWith('/v1/admin/dashboard/operations')&&r.request().method()==='GET')opsCalls++}; page.on('response',listener);
      await click(page,'Làm mới vận hành'); await waitFor(()=>opsCalls>0,'manual refresh'); const first=opsCalls;
      await waitFor(()=>opsCalls>first,'30-second poll',36000);
      await page.evaluate(()=>{Object.defineProperty(document,'hidden',{configurable:true,value:true});document.dispatchEvent(new Event('visibilitychange'))}); const hidden=opsCalls;
      await delay(31000); assert.equal(opsCalls,hidden);
      await page.evaluate(()=>{Object.defineProperty(document,'hidden',{configurable:true,value:false});document.dispatchEvent(new Event('visibilitychange'))}); await waitFor(()=>opsCalls>hidden,'visible refresh');
      await page.setOfflineMode(true); await click(page,'Làm mới báo cáo'); await contains(page,'Đang giữ dữ liệu cũ'); await contains(page,'Doanh thu sau điều chỉnh');
      assert.equal(await page.evaluate(()=>[...document.querySelectorAll('button')].find(b=>b.textContent==='Xuất CSV').disabled),true);
      await page.setOfflineMode(false); await click(page,'Thử lại báo cáo'); await page.waitForFunction(()=>!document.body.innerText.includes('Đang giữ dữ liệu cũ'));
      report.polling={observedCalls:opsCalls,hiddenCalls:0,realNetworkOutage:true}; page.off('response',listener);
    });
    await test('Live checkout persists category/net snapshots and COD delivery stores first paid_at', async () => {
      const session=await mutate(null,'/v1/auth/login','POST',{email:customer.email,password});
      const address=await mutate(session.accessToken,'/v1/users/me/addresses','POST',{fullName:'QA Receiver',phone:'0900000000',province:'HCM',district:'Q1',street:'QA Street',defaultAddress:true},201);
      await mutate(session.accessToken,'/v1/cart/items','POST',{variantId:variant,quantity:1},201);
      const placed=await mutate(session.accessToken,'/v1/orders/checkout','POST',{addressId:address.id,paymentMethod:'COD',shippingMethod:'STANDARD'},201);
      const snapshot=(await sql('SELECT category_id_snapshot,category_name_snapshot,net_amount_snapshot::text FROM order_items WHERE order_id=$1',[placed.id]))[0];
      assert.equal(snapshot.category_id_snapshot,category);assert.equal(snapshot.category_name_snapshot,'QA Category');assert.equal(snapshot.net_amount_snapshot,'100000.00');
      for(const status of ['CONFIRMED','PROCESSING','SHIPPED','DELIVERED'])await mutate(token,`/v1/admin/orders/${placed.id}/status`,'PATCH',{status});
      const first=(await sql('SELECT paid_at FROM orders WHERE id=$1',[placed.id]))[0].paid_at;assert.ok(first);
      await mutate(token,`/v1/admin/orders/${placed.id}/status`,'PATCH',{status:'COMPLETED'});
      assert.equal((await sql('SELECT paid_at FROM orders WHERE id=$1',[placed.id]))[0].paid_at.toISOString(),first.toISOString());
      await sql("UPDATE categories SET name='Renamed after checkout' WHERE id=$1",[category]);
      assert.equal((await sql('SELECT category_name FROM order_reporting_lines WHERE order_id=$1',[placed.id]))[0].category_name,'QA Category');
      report.checkout={snapshot,paidAt:first.toISOString(),preservedAfterCompleted:true,categoryPreservedAfterRename:true};
    });
    assert.deepEqual(report.browserErrors,[]); report.result='PASS'; report.finishedAt=new Date().toISOString();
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
