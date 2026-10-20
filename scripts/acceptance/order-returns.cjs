// Live acceptance: real Spring Boot JAR, PostgreSQL, Redis, RabbitMQ and Chrome.
// Run from repository root after mvn package: node scripts/acceptance/order-returns.cjs
// No intercepted APIs. Temporary services/data are isolated and removed in finally.
const fs = require('node:fs');
const path = require('node:path');
const { spawn, execFileSync } = require('node:child_process');
const { randomUUID, randomBytes } = require('node:crypto');
const net = require('node:net');
const assert = require('node:assert/strict');
const { Client } = require('pg');
const root = path.resolve(__dirname, '../..');
const out = path.join(root, 'backups/phase11b3');
fs.mkdirSync(out, { recursive: true });
const suffix = `${Date.now()}`;
const pgName = `phase11b3-pg-${suffix}`, redisName = `phase11b3-redis-${suffix}`;
const vhost = `/phase11b3-${suffix}`;
const rabbit = process.env.ACCEPTANCE_RABBIT_CONTAINER || 'fashion_ecommerce_rabbitmq';
const apiBase = 'http://localhost:45178/api', webBase = 'http://localhost:45179';
const password = randomBytes(20).toString('hex');
const report = { startedAt: new Date().toISOString(), environment: { apiBase, webBase, database: pgName, redis: redisName, rabbitVhost: vhost }, scenarios: [], http: [], database: [], browser: {} };
const children = [], streams = [], created = [];
let db, browser, pages, vhostCreated = false;
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
const docker = (...args) => execFileSync('docker', args, { encoding: 'utf8', windowsHide: true }).trim();
function service(command, args, options, log) {
  const stream = fs.createWriteStream(path.join(out, log)); streams.push(stream);
  const child = spawn(command, args, { ...options, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
  child.stdout.pipe(stream); child.stderr.pipe(stream); children.push(child);
  child.on('error', error => stream.write(error.message));
  return child;
}
async function waitFor(check, description, timeout = 90000) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) { try { if (await check()) return; } catch {} await delay(300); }
  throw new Error(`Timed out: ${description}`);
}
async function requireFreePort(port) {
  await new Promise((resolve, reject) => {
    const probe = net.createServer();
    probe.once('error', reject);
    probe.listen(port, 'localhost', () => probe.close(resolve));
  });
}
async function sql(query, values = []) { return (await db.query(query, values)).rows; }
async function api(token, endpoint, method = 'GET', body, expected = 200) {
  const response = await fetch(apiBase + endpoint, { method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: body === undefined ? undefined : JSON.stringify(body) });
  const result = await response.json().catch(() => ({}));
  if (!endpoint.startsWith('/v1/auth/')) report.http.push({ method, endpoint, status: response.status, error: result.error?.code ?? result.errorCode, returnStatus: result.data?.status, version: result.data?.version });
  assert.equal(response.status, expected, `${method} ${endpoint}: ${JSON.stringify(result)}`);
  return result.data ?? result;
}
function code(result) { return result.error?.code ?? result.errorCode; }
async function scenario(name, work) {
  await work(); report.scenarios.push({ name, result: 'PASS' });
  console.log(`PASS ${name}`);
}
async function account(name, role) {
  const id = randomUUID(), email = `${name}@acceptance.example`;
  await sql("INSERT INTO users(id,email,username,password_hash,full_name,email_verified_at) VALUES ($1,$2,$3,crypt($4,gen_salt('bf',4)),$3,now())", [id, email, name, password]);
  await sql('INSERT INTO user_roles SELECT $1,id FROM roles WHERE name=$2', [id, role]);
  return { id, email };
}
let customer, adminA, adminB;
async function fixture(label, { age = 2 * 86400000, status = 'DELIVERED', paid = true, coupon = true } = {}) {
  const f = { label, order: randomUUID(), coupon: coupon ? randomUUID() : null, code: `QA-${label.slice(0, 6)}-${randomUUID().slice(0, 8)}`, products: [randomUUID(), randomUUID()], variants: [randomUUID(), randomUUID()], items: [randomUUID(), randomUUID()] };
  const category = randomUUID(), brand = randomUUID();
  await sql('INSERT INTO categories(id,name,slug) VALUES ($1::uuid,$2,$1::text)', [category, label]);
  await sql('INSERT INTO brands(id,name,slug) VALUES ($1::uuid,$2,$1::text)', [brand, label]);
  for (let i = 0; i < 2; i++) {
    await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES ($1::uuid,$2,$3,$4,$1::text,100000,'ACTIVE')", [f.products[i], category, brand, `${label} shirt ${i}`]);
    await sql("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES ($1::uuid,$2,$1::text,100000,'M','Black')", [f.variants[i], f.products[i]]);
    await sql('UPDATE inventory SET quantity=$2,reserved_quantity=$3 WHERE variant_id=$1', [f.variants[i], i === 0 ? 10 : 20, i === 0 ? 3 : 4]);
  }
  if (coupon) await sql("INSERT INTO coupons(id,code,type,value,used_count,starts_at,expires_at,is_active) VALUES ($1,$2,'PERCENTAGE',10,1,now()-interval '60 days',now()-interval '1 day',false)", [f.coupon, f.code]);
  await sql(`INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,shipping_fee,discount_amount,total_amount,payment_method,payment_status,status,coupon_code,ordered_at)
    VALUES ($1,$2,$3,'QA Receiver','0900000000','HCM','Q1','QA Street',300000,30000,$4,$5,'COD',$6,$7,$8,now()-interval '10 days')`, [f.order, f.code, customer.id, coupon ? 30000 : 0, coupon ? 300000 : 330000, paid ? 'PAID' : 'PENDING', status, coupon ? f.code : null]);
  for (let i = 0; i < 2; i++) await sql("INSERT INTO order_items(id,order_id,variant_id,product_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal) VALUES ($1,$2,$3::uuid,$4,'QA shirt',$3::text,100000,$5,$6)", [f.items[i], f.order, f.variants[i], f.products[i], i === 0 ? 2 : 1, i === 0 ? 200000 : 100000]);
  if (status === 'DELIVERED' || status === 'COMPLETED') await sql("INSERT INTO order_status_history(order_id,status,created_at) VALUES ($1,'DELIVERED',$2)", [f.order, new Date(Date.now() - age)]);
  return f;
}
const create = f => api(customer.token, `/v1/orders/${f.order}/return-request`, 'POST', { reason: 'Không vừa kích thước' });
const approve = (f, token = adminA.token) => api(token, `/v1/admin/returns/${f.returnId}/approve`, 'POST', { expectedVersion: 0, adminNote: 'Received and checked' });
async function snapshot(f) {
  return { order: (await sql('SELECT status,payment_status FROM orders WHERE id=$1', [f.order]))[0], returns: await sql('SELECT id,status,version,admin_note FROM order_returns WHERE order_id=$1', [f.order]), inventory: await sql('SELECT variant_id,quantity,reserved_quantity FROM inventory WHERE variant_id=ANY($1::uuid[]) ORDER BY variant_id', [f.variants]), coupon: f.coupon ? (await sql('SELECT used_count,expires_at,is_active FROM coupons WHERE id=$1', [f.coupon]))[0] : null, inventoryReceipts: await sql('SELECT return_id,items_fingerprint FROM inventory_return_receipts WHERE return_id IN (SELECT id FROM order_returns WHERE order_id=$1)', [f.order]), couponReceipts: await sql('SELECT return_id,order_id,coupon_id FROM coupon_return_receipts WHERE order_id=$1', [f.order]), history: await sql("SELECT status,note FROM order_status_history WHERE order_id=$1 AND status='RETURNED'", [f.order]) };
}
async function assertApproved(f, before) {
  const after = await snapshot(f);
  assert.deepEqual(after.order, { status: 'RETURNED', payment_status: 'PAID' });
  assert.equal(after.returns[0].status, 'APPROVED'); assert.equal(Number(after.returns[0].version), 1);
  for (const stock of after.inventory) {
    const old = before.inventory.find(row => row.variant_id === stock.variant_id);
    assert.equal(stock.quantity, old.quantity + (stock.variant_id === f.variants[0] ? 2 : 1));
    assert.equal(stock.reserved_quantity, old.reserved_quantity);
  }
  assert.equal(after.inventoryReceipts.length, 1); assert.equal(after.inventoryReceipts[0].return_id, f.returnId);
  assert.equal(after.couponReceipts.length, f.coupon ? 1 : 0);
  if (f.coupon) {
    assert.equal(after.coupon.used_count, before.coupon.used_count - 1);
    assert.equal(after.coupon.expires_at.toISOString(), before.coupon.expires_at.toISOString());
    assert.equal(after.coupon.is_active, false);
    assert.equal(after.couponReceipts[0].return_id, f.returnId);
    assert.equal(after.couponReceipts[0].coupon_id, f.coupon);
  }
  assert.equal(after.history.length, 1);
  report.database.push({ scenario: f.label, before, after });
}
async function click(page, text) {
  const found = await page.evaluate(text => {
    const button = [...document.querySelectorAll('button')].find(e => e.textContent.trim() === text);
    if (!button) return false; button.click(); return true;
  }, text);
  assert.ok(found, `Missing button: ${text}`);
}
const contains = (page, text) => page.waitForFunction(text => document.body.innerText.includes(text), {}, text);
async function pageFor(account) {
  const context = await browser.createBrowserContext(), page = await context.newPage();
  page.setDefaultTimeout(20000);
  await page.setViewport({ width: 1440, height: 1100 });
  page.on('pageerror', e => report.browser.errors.push(e.message));
  await page.goto(`${webBase}/login`, { waitUntil: 'networkidle0' });
  await page.type('input[name=email]', account.email); await page.type('input[name=password]', password);
  const response = page.waitForResponse(r => r.url().endsWith('/v1/auth/login') && r.request().method() === 'POST');
  await click(page, 'Đăng nhập');
  assert.equal((await response).status(), 200, 'Real UI login must succeed');
  await page.waitForFunction(() => !!sessionStorage.getItem('accessToken'));
  account.token = await page.evaluate(() => sessionStorage.getItem('accessToken'));
  return page;
}
async function startBrowser() {
  const { default: puppeteer } = await import('puppeteer-core');
  browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe', headless: true, userDataDir: path.join(out, `chrome-${suffix}`) });
  report.browser.errors = []; report.browser.apiInterception = false; report.browser.realUiLogin = true;
  const cp = await pageFor(customer), ap = await pageFor(adminA), bp = await pageFor(adminB);
  pages = { cp, ap, bp };
}
async function browserScenarios() {
  const { cp, ap, bp } = pages;
  await scenario('Chrome customer submits, admin approves, customer sees result', async () => {
    const f = await fixture('ui-approve'), before = await snapshot(f);
    const pendingBefore = (await api(adminA.token, '/v1/admin/returns/pending-count')).count;
    await cp.goto(`${webBase}/account/orders/${f.order}`, { waitUntil: 'networkidle0' });
    await contains(cp, 'Yêu cầu hoàn hàng'); await click(cp, 'Yêu cầu hoàn hàng');
    await cp.type('[role=dialog] textarea', 'Không vừa kích thước');
    await click(cp, 'Gửi yêu cầu'); await contains(cp, 'Chờ Admin liên hệ & xử lý');
    const request = await api(customer.token, `/v1/orders/${f.order}/return-request`); f.returnId = request.id;
    assert.equal((await api(adminA.token, '/v1/admin/returns/pending-count')).count, pendingBefore + 1);
    await ap.goto(`${webBase}/admin/returns`, { waitUntil: 'networkidle0' }); await contains(ap, f.code);
    await ap.waitForSelector(`[aria-label="${pendingBefore + 1} yêu cầu chờ xử lý"]`);
    await ap.screenshot({ path: path.join(out, 'live-admin-inbox.png'), fullPage: true });
    await ap.goto(`${webBase}/admin/returns/${f.returnId}`, { waitUntil: 'networkidle0' });
    await contains(ap, 'Chấp nhận hoàn hàng'); await click(ap, 'Chấp nhận hoàn hàng');
    await contains(ap, 'Xác nhận đã nhận đủ hàng'); await ap.type('[role=dialog] textarea', 'Received and checked');
    await click(ap, 'Xác nhận chấp nhận hoàn'); await contains(ap, 'Đã chấp nhận hoàn hàng');
    await ap.waitForSelector(`[aria-label="${pendingBefore} yêu cầu chờ xử lý"]`);
    report.browser.badge = { before: pendingBefore, requested: pendingBefore + 1, approved: pendingBefore };
    await assertApproved(f, before);
    await cp.reload({ waitUntil: 'networkidle0' }); await contains(cp, 'Đã chấp nhận hoàn hàng');
    assert.ok(!(await cp.evaluate(() => document.body.innerText)).includes('Đã hoàn tiền'));
    await cp.setViewport({ width: 390, height: 844 });
    assert.ok(await cp.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
    await cp.screenshot({ path: path.join(out, 'live-customer-approved-mobile.png'), fullPage: true });
  });
  await scenario('Chrome admin reject reason required and customer reads rejection', async () => {
    const f = await fixture('ui-reject'); f.returnId = (await create(f)).id; const before = await snapshot(f);
    await ap.goto(`${webBase}/admin/returns/${f.returnId}`, { waitUntil: 'networkidle0' });
    await click(ap, 'Từ chối hoàn hàng');
    assert.equal(await ap.$eval('[role=dialog] button[type=submit]', e => e.disabled), true);
    const reason = 'Hàng không đạt điều kiện sau khi kiểm tra';
    await ap.type('[role=dialog] textarea', reason); await click(ap, 'Xác nhận từ chối');
    await contains(ap, 'Yêu cầu đã bị từ chối');
    const after = await snapshot(f); assert.equal(after.returns[0].status, 'REJECTED');
    for (const key of ['order', 'inventory', 'coupon', 'inventoryReceipts', 'couponReceipts', 'history']) assert.deepEqual(after[key], before[key]);
    await cp.goto(`${webBase}/account/orders/${f.order}`, { waitUntil: 'networkidle0' });
    await contains(cp, 'Yêu cầu đã bị từ chối'); await contains(cp, reason);
    await cp.screenshot({ path: path.join(out, 'live-customer-rejected.png'), fullPage: true });
    report.database.push({ scenario: f.label, before, after });
  });
  await scenario('Chrome two admins version 0: approve then stale reject 409 and automatic refresh', async () => {
    const f = await fixture('ui-race'); f.returnId = (await create(f)).id; const before = await snapshot(f);
    for (const p of [ap, bp]) { await p.goto(`${webBase}/admin/returns/${f.returnId}`, { waitUntil: 'networkidle0' }); await contains(p, 'Chấp nhận hoàn hàng'); }
    await click(bp, 'Từ chối hoàn hàng'); await bp.type('[role=dialog] textarea', 'Stale admin rejection');
    await click(ap, 'Chấp nhận hoàn hàng'); await ap.type('[role=dialog] textarea', 'Received and checked');
    await click(ap, 'Xác nhận chấp nhận hoàn'); await contains(ap, 'Đã chấp nhận hoàn hàng');
    const responsePromise = bp.waitForResponse(r => r.url().endsWith(`/returns/${f.returnId}/reject`) && r.request().method() === 'POST');
    await click(bp, 'Xác nhận từ chối'); const response = await responsePromise, result = await response.json();
    assert.equal(response.status(), 409); assert.equal(code(result), 'RETURN_VERSION_CONFLICT');
    await contains(bp, 'Yêu cầu vừa được Admin khác cập nhật'); await contains(bp, 'Yêu cầu đã được chấp nhận');
    assert.equal(await bp.$('[role=dialog]'), null);
    assert.equal(await bp.evaluate(() => [...document.querySelectorAll('button')].some(e => e.textContent.trim() === 'Từ chối hoàn hàng')), false);
    await bp.screenshot({ path: path.join(out, 'live-admin-stale-409.png'), fullPage: true });
    report.browser.conflict = { status: response.status(), code: code(result), refreshedStatus: 'APPROVED' };
    await assertApproved(f, before);
  });
  assert.deepEqual(report.browser.errors, []);
}
async function run() {
  try {
    await requireFreePort(45178); await requireFreePort(45179);
    docker('run', '-d', '--name', pgName, '-e', 'POSTGRES_USER=acceptance', '-e', `POSTGRES_PASSWORD=${password}`, '-e', 'POSTGRES_DB=acceptance', '-p', '127.0.0.1::5432', 'postgres:16-alpine'); created.push(pgName);
    docker('run', '-d', '--name', redisName, '-p', '127.0.0.1::6379', 'redis:7-alpine'); created.push(redisName);
    docker('exec', rabbit, 'rabbitmqctl', 'add_vhost', vhost); vhostCreated = true;
    docker('exec', rabbit, 'rabbitmqctl', 'set_permissions', '-p', vhost, 'guest', '.*', '.*', '.*');
    const pgPort = JSON.parse(docker('inspect', pgName))[0].NetworkSettings.Ports['5432/tcp'][0].HostPort;
    const redisPort = JSON.parse(docker('inspect', redisName))[0].NetworkSettings.Ports['6379/tcp'][0].HostPort;
    await waitFor(() => docker('exec', pgName, 'pg_isready', '-U', 'acceptance').includes('accepting'), 'PostgreSQL');
    const properties = {
      'spring.datasource.url': `jdbc:postgresql://localhost:${pgPort}/acceptance`, 'spring.datasource.username': 'acceptance', 'spring.datasource.password': password,
      'spring.datasource.driver-class-name': 'org.postgresql.Driver', 'spring.jpa.hibernate.ddl-auto': 'validate',
      'spring.data.redis.host': 'localhost', 'spring.data.redis.port': redisPort, 'spring.data.redis.password': '',
      'spring.rabbitmq.host': 'localhost', 'spring.rabbitmq.port': '5672', 'spring.rabbitmq.username': 'guest', 'spring.rabbitmq.password': 'guest', 'spring.rabbitmq.virtual-host': vhost,
      'spring.mail.host': 'localhost', 'spring.mail.port': '1', 'management.health.mail.enabled': 'false', 'debug': 'false', 'logging.level.org.springframework': 'INFO', 'app.security.jwt.secret': randomBytes(48).toString('base64'), 'app.security.allowed-origins': webBase,
      'app.security.jwt.access-expiration': '1h', 'app.frontend.base-url': webBase, 'app.order.expiration-enabled': 'false', 'app.zalopay.enabled': 'false',
      'app.zalopay.reconciliation-enabled': 'false', 'app.recommendation.scheduler.enabled': 'false', 'app.recommendation.freshness.enabled': 'false',
      'logging.level.root': 'INFO', 'logging.level.com.conglapdev.fashionecommerce': 'INFO', 'server.port': '45178',
    };
    const configPath = path.join(out, 'runtime.properties');
    fs.writeFileSync(configPath, Object.entries(properties).map(([k, v]) => `${k}=${v}`).join('\n'));
    const runtimeJar = path.join(out, 'acceptance-backend.jar');
    const builtJar = path.join(root, 'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar');
    assert.ok(fs.existsSync(builtJar), 'Run mvn package before live acceptance');
    fs.copyFileSync(builtJar, runtimeJar);
    service('java', ['-jar', runtimeJar, '--spring.profiles.active=acceptance', '--spring.config.import=', '--debug=false', '--logging.level.org.springframework=INFO', '--logging.level.org.hibernate=INFO', '--logging.level.com.conglapdev.fashionecommerce=INFO', `--spring.config.additional-location=file:${configPath.replaceAll('\\', '/')}`], { cwd: out }, 'live-backend.log');
    await waitFor(async () => (await fetch(`${apiBase}/actuator/health`)).ok, 'backend health', 120000);
    db = new Client({ host: 'localhost', port: +pgPort, user: 'acceptance', password, database: 'acceptance' }); await db.connect();
    report.flyway = await sql('SELECT version,description,success FROM flyway_schema_history ORDER BY installed_rank');
    assert.equal(report.flyway.at(-1).version, '19'); assert.ok(report.flyway.every(r => r.success));
    await sql('CREATE EXTENSION IF NOT EXISTS pgcrypto');
    customer = await account('qa-customer', 'ROLE_CUSTOMER'); adminA = await account('qa-admin-a', 'ROLE_ADMIN'); adminB = await account('qa-admin-b', 'ROLE_ADMIN');
    service(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45179', '--strictPort'], { cwd: path.join(root, 'frontend'), env: { ...process.env, VITE_API_URL: apiBase, VITE_GOOGLE_CLIENT_ID: '' } }, 'live-vite.log');
    await waitFor(async () => (await fetch(webBase)).ok, 'Vite');
    await startBrowser();
    await scenario('Live API eligibility: inside/outside seven days, unpaid, not delivered', async () => {
      for (const [label, options, eligible, reason] of [
        ['inside-7d', { age: 7 * 86400000 - 60000 }, true, null], ['outside-7d', { age: 7 * 86400000 + 60000 }, false, 'RETURN_WINDOW_EXPIRED'],
        ['unpaid', { paid: false }, false, 'RETURN_NOT_ELIGIBLE'], ['not-delivered', { status: 'SHIPPED' }, false, 'RETURN_NOT_ELIGIBLE'],
        ['completed', { status: 'COMPLETED' }, true, null],
      ]) {
        const f = await fixture(label, options); const e = await api(customer.token, `/v1/orders/${f.order}/return-eligibility`);
        assert.equal(e.eligible, eligible); assert.equal(e.reason, reason);
        if (eligible) await create(f); else assert.equal(code(await api(customer.token, `/v1/orders/${f.order}/return-request`, 'POST', { reason: 'Test' }, 409)), reason);
      }
    });
    await scenario('Live API sequential and parallel duplicate request yields one row', async () => {
      const f = await fixture('duplicates');
      const results = await Promise.all([create(f), create(f)]); const again = await create(f);
      assert.equal(results[0].id, results[1].id); assert.equal(again.id, results[0].id);
      assert.equal((await sql('SELECT count(*)::int n FROM order_returns WHERE order_id=$1', [f.order]))[0].n, 1);
    });
    await scenario('Live API rejects blank reason, prevents non-admin and foreign ownership', async () => {
      const f = await fixture('permissions'); f.returnId = (await create(f)).id;
      await api(adminA.token, `/v1/admin/returns/${f.returnId}/reject`, 'POST', { expectedVersion: 0, reason: ' ' }, 400);
      await api(customer.token, `/v1/admin/returns/${f.returnId}/approve`, 'POST', { expectedVersion: 0 }, 403);
      await api(adminA.token, `/v1/orders/${f.order}/return-request`, 'GET', undefined, 404);
      assert.equal((await snapshot(f)).returns[0].status, 'REQUESTED');
    });
    await scenario('Live API approval, receipts, replay, review prohibition and old review preservation', async () => {
      const f = await fixture('approve'); f.returnId = (await create(f)).id;
      const reviewId = randomUUID();
      await sql("INSERT INTO reviews(id,user_id,product_id,order_item_id,rating,content,status) VALUES ($1,$2,$3,$4,1,'Keep original review','APPROVED')", [reviewId, customer.id, f.products[0], f.items[0]]);
      await sql('UPDATE products SET avg_rating=1,review_count=1 WHERE id=$1', [f.products[0]]);
      const before = await snapshot(f);
      assert.equal((await api(customer.token, `/v1/products/${f.products[1]}/reviews/eligibility?orderItemId=${f.items[1]}`)).eligible, true);
      const result = await approve(f); assert.equal(result.version, 1); await approve(f);
      await assertApproved(f, before);
      assert.equal((await api(customer.token, `/v1/products/${f.products[1]}/reviews/eligibility?orderItemId=${f.items[1]}`)).eligible, false);
      assert.equal(code(await api(customer.token, '/v1/reviews', 'POST', { productId: f.products[1], orderItemId: f.items[1], rating: 5, content: 'Blocked' }, 403)), 'ORDER_ITEM_NOT_ELIGIBLE');
      assert.deepEqual((await sql('SELECT status,content FROM reviews WHERE id=$1', [reviewId]))[0], { status: 'APPROVED', content: 'Keep original review' });
      assert.equal((await sql('SELECT review_count FROM products WHERE id=$1', [f.products[0]]))[0].review_count, 1);
      const conflict = await api(adminB.token, `/v1/admin/returns/${f.returnId}/reject`, 'POST', { expectedVersion: 0, reason: 'Stale' }, 409);
      assert.equal(code(conflict), 'RETURN_VERSION_CONFLICT');
    });
    await scenario('Live API parallel approve/reject has one winner and stale-version conflict', async () => {
      const f = await fixture('parallel-race'); f.returnId = (await create(f)).id; const before = await snapshot(f);
      const results = await Promise.all(['approve', 'reject'].map(async action => {
        const response = await fetch(`${apiBase}/v1/admin/returns/${f.returnId}/${action}`, { method: 'POST', headers: { Authorization: `Bearer ${action === 'approve' ? adminA.token : adminB.token}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ expectedVersion: 0, reason: 'Reject race', adminNote: 'Received and checked' }) });
        return { status: response.status, body: await response.json() };
      }));
      assert.deepEqual(results.map(r => r.status).sort(), [200, 409]); assert.equal(code(results.find(r => r.status === 409).body), 'RETURN_VERSION_CONFLICT');
      const after = await snapshot(f);
      if (after.returns[0].status === 'APPROVED') await assertApproved(f, before);
      else for (const key of ['order', 'inventory', 'coupon', 'inventoryReceipts', 'couponReceipts', 'history']) assert.deepEqual(after[key], before[key]);
      report.parallelRace = results.map(r => ({ status: r.status, code: code(r.body), state: r.body.data?.status }));
    });
    await scenario('Live API coupon failure after restock rolls back all states, receipts and history', async () => {
      const f = await fixture('rollback'); f.returnId = (await create(f)).id;
      await sql('UPDATE coupons SET used_count=0 WHERE id=$1', [f.coupon]); const before = await snapshot(f);
      const result = await api(adminA.token, `/v1/admin/returns/${f.returnId}/approve`, 'POST', { expectedVersion: 0 }, 409);
      assert.equal(code(result), 'RETURN_COUPON_USAGE_CONFLICT'); const after = await snapshot(f);
      assert.deepEqual(after, before); report.database.push({ scenario: f.label, before, after });
    });
    await scenario('Live API no coupon approval', async () => {
      const f = await fixture('no-coupon', { coupon: false }); f.returnId = (await create(f)).id; const before = await snapshot(f);
      await approve(f); await assertApproved(f, before);
    });
    await browserScenarios();
    report.result = 'PASS'; report.finishedAt = new Date().toISOString();
  } catch (error) {
    report.result = 'FAIL'; report.failure = error.stack; process.exitCode = 1; console.error(error.message);
    if (browser) for (const [index, page] of (await browser.pages()).entries()) {
      if (page.url().startsWith(webBase)) {
        await page.screenshot({ path: path.join(out, `failure-page-${index}.png`), fullPage: true }).catch(() => {});
        report.browser.failurePages ??= [];
        report.browser.failurePages.push({ url: page.url(), text: (await page.evaluate(() => document.body.innerText)).slice(-1600) });
      }
    }
  } finally {
    if (browser) await browser.close(); if (db) await db.end();
    for (const child of children.reverse()) { child.kill(); await waitFor(() => child.exitCode !== null || child.signalCode !== null, 'child exit', 10000).catch(() => {}); }
    for (const stream of streams) stream.end();
    const cleanup = [];
    if (vhostCreated) { try { docker('exec', rabbit, 'rabbitmqctl', 'delete_vhost', vhost); cleanup.push(vhost); } catch { process.exitCode = 1; } }
    for (const name of created.reverse()) { try { docker('rm', '-f', name); cleanup.push(name); } catch { process.exitCode = 1; } }
    fs.rmSync(path.join(out, 'runtime.properties'), { force: true });
    report.cleanup = cleanup;
    fs.writeFileSync(path.join(out, 'live-acceptance.json'), JSON.stringify(report, null, 2));
    console.log(`Acceptance ${report.result}; evidence: backups/phase11b3/live-acceptance.json`);
  }
}
run();
