// Real HTTP + browser + PostgreSQL/Redis acceptance for Phase 11C.
// Requires mvn package, root npm dependencies, Docker RabbitMQ, and Chrome.
const fs = require('node:fs'), path = require('node:path'), net = require('node:net');
const { spawn, execFileSync } = require('node:child_process');
const { randomUUID, randomBytes } = require('node:crypto');
const assert = require('node:assert/strict');
const { Client } = require('pg');
const root = path.resolve(__dirname, '../..'), out = path.join(root, 'backups/phase11c');
fs.mkdirSync(out, { recursive: true });
const runId = Date.now(), pgName = `phase11c-pg-${runId}`, redisName = `phase11c-redis-${runId}`, vhost = `/phase11c-${runId}`;
const rabbit = process.env.ACCEPTANCE_RABBIT_CONTAINER || 'fashion_ecommerce_rabbitmq';
const apiBase = 'http://localhost:45180/api', webBase = 'http://localhost:45181';
const password = randomBytes(24).toString('hex'), created = [], children = [], streams = [];
const report = { startedAt: new Date().toISOString(), result: 'RUNNING', scenarios: [], http: [], browserErrors: [], configuration: { scheduler: false, freshness: true, cooldownSeconds: 5, sweeperDelayMs: 60000, isolated: true, mockedApi: false } };
let browser, db, vhostCreated = false;
const docker = (...args) => execFileSync('docker', args, { encoding: 'utf8', windowsHide: true }).trim();
const delay = ms => new Promise(resolve => setTimeout(resolve, ms));
async function waitFor(check, name, timeout = 90000) { const end = Date.now() + timeout; while (Date.now() < end) { try { if (await check()) return; } catch {} await delay(300); } throw new Error(`Timeout: ${name}`); }
async function freePort(port) { await new Promise((resolve, reject) => { const server = net.createServer(); server.once('error', reject); server.listen(port, 'localhost', () => server.close(resolve)); }); }
function service(cmd, args, options, log) { const stream = fs.createWriteStream(path.join(out, log)); streams.push(stream); const child = spawn(cmd, args, { ...options, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] }); child.stdout.pipe(stream); child.stderr.pipe(stream); children.push(child); child.on('error', e => stream.write(e.message)); }
async function sql(query, values = []) { return (await db.query(query, values)).rows; }
async function request(token, endpoint, method = 'GET', body, expected = 200) {
  const response = await fetch(apiBase + endpoint, { method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) }, body: body === undefined ? undefined : JSON.stringify(body) });
  const result = await response.json().catch(() => ({}));
  if (!endpoint.startsWith('/v1/auth/')) report.http.push({ endpoint, method, status: response.status, code: result.error?.code ?? result.errorCode });
  assert.equal(response.status, expected, `${method} ${endpoint}: ${JSON.stringify(result.error ?? result.errorCode ?? {})}`);
  return result.data ?? result;
}
async function test(name, run) { await run(); report.scenarios.push({ name, result: 'PASS' }); console.log(`PASS ${name}`); }
async function account(name, role, state = 'ACTIVE') {
  const id = randomUUID(), email = `${name}@acceptance.example`;
  await sql("INSERT INTO users(id,email,username,password_hash,full_name,status,email_verified_at) VALUES ($1,$2,$3,crypt($4,gen_salt('bf',4)),$3,$5,now())", [id, email, name, password, state]);
  await sql('INSERT INTO user_roles SELECT $1,id FROM roles WHERE name=$2', [id, role]);
  return { id, email };
}
const login = account => request(null, '/v1/auth/login', 'POST', { email: account.email, password });
async function click(page, text) { assert.ok(await page.evaluate(text => { const b = [...document.querySelectorAll('button')].find(e => e.textContent.trim() === text); if (!b) return false; b.click(); return true; }, text), `Missing button ${text}`); }
const contains = (page, text) => page.waitForFunction(text => document.body.innerText.includes(text), {}, text);
async function run() {
  try {
    await freePort(45180); await freePort(45181);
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
      'app.recommendation.scheduler.enabled': 'false', 'app.recommendation.freshness.enabled': 'true', 'app.recommendation.freshness.cooldown-seconds': '5', 'app.recommendation.freshness.new-user-cooldown-seconds': '2', 'server.port': '45180',
    };
    const config = path.join(out, 'runtime.properties'), jar = path.join(out, 'acceptance-backend.jar');
    fs.writeFileSync(config, Object.entries(settings).map(([k, v]) => `${k}=${v}`).join('\n'));
    fs.copyFileSync(path.join(root, 'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar'), jar);
    service('java', ['-jar', jar, '--spring.profiles.active=acceptance', '--spring.config.import=', '--debug=false', '--logging.level.org.springframework=INFO', '--logging.level.org.hibernate=INFO', '--logging.level.com.conglapdev.fashionecommerce=INFO', `--spring.config.additional-location=file:${config.replaceAll('\\', '/')}`], { cwd: out }, 'live-backend.log');
    await waitFor(async () => (await fetch(apiBase + '/actuator/health')).ok, 'backend');
    db = new Client({ host: 'localhost', port: +pgPort, user: 'acceptance', password, database: 'acceptance' }); await db.connect();
    report.flyway = (await sql('SELECT version,success FROM flyway_schema_history ORDER BY installed_rank')).at(-1); assert.deepEqual(report.flyway, { version: '20', success: true });
    await sql('CREATE EXTENSION IF NOT EXISTS pgcrypto');
    const admin = await account('qa-admin-a', 'ROLE_ADMIN'), otherAdmin = await account('qa-admin-b', 'ROLE_ADMIN'), customer = await account('qa-customer', 'ROLE_CUSTOMER'), inactive = await account('qa-inactive', 'ROLE_CUSTOMER', 'INACTIVE');
    const old = await login(customer), other = await login(otherAdmin);
    service(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45181', '--strictPort'], { cwd: path.join(root, 'frontend'), env: { ...process.env, VITE_API_URL: apiBase, VITE_GOOGLE_CLIENT_ID: '' } }, 'live-vite.log');
    await waitFor(async () => (await fetch(webBase)).ok, 'Vite');
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe', headless: true, userDataDir: path.join(out, `chrome-${runId}`) });
    const page = await browser.newPage(); await page.setViewport({ width: 1440, height: 1100 }); page.setDefaultTimeout(20000); page.on('pageerror', e => report.browserErrors.push(e.message));
    await page.goto(webBase + '/login', { waitUntil: 'networkidle0' }); await page.type('input[name=email]', admin.email); await page.type('input[name=password]', password); await click(page, 'Đăng nhập');
    await page.waitForFunction(() => !!sessionStorage.getItem('accessToken')); const token = await page.evaluate(() => sessionStorage.getItem('accessToken'));
    await test('Live users list filters and detail with empty order statistics', async () => {
      const list = await request(token, '/v1/admin/users?role=ROLE_CUSTOMER&status=ACTIVE&search=qa-customer&from=2026-01-01&to=2027-01-01&size=1');
      assert.equal(list.totalElements, 1); assert.equal(list.content[0].id, customer.id); assert.ok(!('passwordHash' in list.content[0]));
      await page.goto(webBase + '/admin/users?search=qa-customer', { waitUntil: 'networkidle0' }); await contains(page, customer.email);
      await page.screenshot({ path: path.join(out, 'live-users-list.png'), fullPage: true });
      await page.goto(`${webBase}/admin/users/${customer.id}`, { waitUntil: 'networkidle0' }); await contains(page, 'Hồ sơ gợi ý (Tầng 1)'); await contains(page, 'Chưa có đơn hàng.');
    });
    await test('Live recompute cold user: zero candidates, timestamp saved, Redis projection and conflict feedback', async () => {
      await click(page, 'Tính lại gợi ý'); await contains(page, 'Người dùng có thể chưa đủ hành vi tương tác');
      const detail = await request(token, `/v1/admin/users/${customer.id}`); assert.ok(detail.recommendation.lastComputedAt); assert.equal(detail.recommendation.candidateCount, 0);
      report.recompute = detail.recommendation;
      docker('exec', redisName, 'redis-cli', 'SET', `rec:compute:${customer.id}`, 'acceptance-owned-lock', 'EX', '20');
      await click(page, 'Tính lại gợi ý'); await contains(page, 'Người dùng này đang được tính gợi ý');
      docker('exec', redisName, 'redis-cli', 'DEL', `rec:compute:${customer.id}`);
      await page.screenshot({ path: path.join(out, 'live-user-recompute.png'), fullPage: true });
    });
    await test('Live recent-order table and link apply the Admin Orders search filter', async () => {
      await sql(`INSERT INTO orders(order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,total_amount,status,payment_status)
        VALUES ('QA-11C-ORDER',$1,'QA Receiver','0900000000','HCM','Q1','QA Street',100000,100000,'DELIVERED','PAID')`, [customer.id]);
      await page.reload({ waitUntil: 'networkidle0' }); await contains(page, 'QA-11C-ORDER');
      const detail = await request(token, `/v1/admin/users/${customer.id}`);
      assert.equal(detail.orders.totalOrders, 1); assert.equal(detail.orders.deliveredPaidAmount, 100000);
      const response = page.waitForResponse(r => r.url().startsWith(apiBase + '/v1/admin/orders?') && new URL(r.url()).searchParams.get('search') === 'QA-11C-ORDER');
      await page.click('a[href^="/admin/orders?search="]'); assert.equal((await response).status(), 200); await contains(page, 'QA-11C-ORDER');
      report.orderStats = detail.orders;
      await page.goto(`${webBase}/admin/users/${customer.id}`, { waitUntil: 'networkidle0' }); await contains(page, 'Khóa tài khoản');
    });
    await test('Chrome ban/unban invalidates old access and refresh tokens even after restoration', async () => {
      await click(page, 'Khóa tài khoản'); await page.waitForSelector('[role=dialog] textarea');
      assert.equal(await page.$eval('[role=dialog] button[type=submit]', e => e.disabled), true);
      await page.type('[role=dialog] textarea', 'QA verified violation'); await click(page, 'Xác nhận'); await contains(page, 'Đã khóa tài khoản và thu hồi');
      await request(old.accessToken, '/v1/users/me', 'GET', undefined, 401);
      await request(null, '/v1/auth/refresh', 'POST', { refreshToken: old.refreshToken }, 401);
      assert.equal((await sql('SELECT count(*)::int n FROM refresh_tokens WHERE user_id=$1', [customer.id]))[0].n, 0);
      await click(page, 'Mở khóa tài khoản'); await page.type('[role=dialog] textarea', 'QA restored'); await click(page, 'Xác nhận'); await contains(page, 'Người dùng cần đăng nhập lại');
      await request(old.accessToken, '/v1/users/me', 'GET', undefined, 401);
      await request(null, '/v1/auth/refresh', 'POST', { refreshToken: old.refreshToken }, 401);
      const fresh = await login(customer); await request(fresh.accessToken, '/v1/users/me');
      report.security = (await sql('SELECT status,security_version FROM users WHERE id=$1', [customer.id]))[0];
      report.audit = await sql('SELECT previous_status,status,reason,security_version FROM user_status_history WHERE user_id=$1 ORDER BY created_at', [customer.id]);
      await page.setViewport({ width: 390, height: 844 }); assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
      await page.screenshot({ path: path.join(out, 'live-user-restored-mobile.png'), fullPage: true });
    });
    await test('Live inactive restore and self-ban guard', async () => {
      await request(token, `/v1/admin/users/${inactive.id}/status`, 'PATCH', { status: 'BANNED', expectedSecurityVersion: 0, reason: 'QA' });
      assert.equal((await request(token, `/v1/admin/users/${inactive.id}/status`, 'PATCH', { status: 'RESTORE', expectedSecurityVersion: 1, reason: 'QA' })).status, 'INACTIVE');
      const guard = await request(token, `/v1/admin/users/${admin.id}/status`, 'PATCH', { status: 'BANNED', expectedSecurityVersion: 0, reason: 'QA' }, 400);
      assert.equal(guard.error?.code ?? guard.errorCode, 'ADMIN_SELF_BAN');
    });
    await test('Live scheduled sweeper flushes one pending event without another event', async () => {
      const product = randomUUID(), category = randomUUID(), brand = randomUUID();
      await sql("INSERT INTO categories(id,name,slug) VALUES ($1,'QA','qa')", [category]); await sql("INSERT INTO brands(id,name,slug) VALUES ($1,'QA','qa')", [brand]);
      await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES ($1,$2,$3,'QA shirt','qa-shirt',100000,'ACTIVE')", [product, category, brand]);
      await sql('INSERT INTO user_preference_snapshots(user_id,interaction_count,last_computed_at,computed_at) VALUES ($1,10,now(),now())', [otherAdmin.id]);
      const before = (await sql('SELECT last_computed_at FROM user_preference_snapshots WHERE user_id=$1', [otherAdmin.id]))[0].last_computed_at;
      await request(other.accessToken, '/v1/events', 'POST', { eventType: 'ADD_TO_WISHLIST', productId: product }, 201);
      await waitFor(async () => (await sql('SELECT last_computed_at FROM user_preference_snapshots WHERE user_id=$1', [otherAdmin.id]))[0].last_computed_at > before, 'scheduled RAM sweeper', 80000);
      const after = (await sql('SELECT last_computed_at FROM user_preference_snapshots WHERE user_id=$1', [otherAdmin.id]))[0].last_computed_at;
      const events = (await sql('SELECT count(*)::int n FROM user_events WHERE user_id=$1', [otherAdmin.id]))[0].n; assert.equal(events, 1);
      report.sweeper = { before, after, eventCount: events, noSubsequentEvent: true };
    });
    assert.deepEqual(report.browserErrors, []); report.result = 'PASS'; report.finishedAt = new Date().toISOString();
  } catch (error) {
    report.result = 'FAIL'; report.failure = error.stack; process.exitCode = 1; console.error(error.message);
    if (browser) for (const [index, page] of (await browser.pages()).entries()) if (page.url().startsWith(webBase)) { await page.screenshot({ path: path.join(out, `failure-${index}.png`), fullPage: true }).catch(() => {}); report.failurePage = (await page.evaluate(() => document.body.innerText)).slice(-1800); }
  } finally {
    if (browser) await browser.close(); if (db) await db.end();
    for (const child of children.reverse()) { child.kill(); await waitFor(() => child.exitCode !== null || child.signalCode !== null, 'child exit', 10000).catch(() => {}); }
    for (const stream of streams) stream.end(); report.cleanup = [];
    if (vhostCreated) { try { docker('exec', rabbit, 'rabbitmqctl', 'delete_vhost', vhost); report.cleanup.push(vhost); } catch { process.exitCode = 1; } }
    for (const name of created.reverse()) { try { docker('rm', '-f', name); report.cleanup.push(name); } catch { process.exitCode = 1; } }
    fs.rmSync(path.join(out, 'runtime.properties'), { force: true }); fs.writeFileSync(path.join(out, 'live-acceptance.json'), JSON.stringify(report, null, 2)); console.log(`Acceptance ${report.result}`);
  }
}
run();
