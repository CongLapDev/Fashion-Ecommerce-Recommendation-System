// Admin order workbench acceptance: real Chrome/API/PG16/Redis7, isolated COD checkout. No provider/card test.
const fs = require('node:fs'), path = require('node:path'), net = require('node:net');
const { spawn, execFileSync } = require('node:child_process');
const { randomUUID, randomBytes } = require('node:crypto');
const assert = require('node:assert/strict');
const { Client } = require('pg');
const root = path.resolve(__dirname, '../..'), out = path.join(root, 'backups/admin-orders-workbench');
fs.mkdirSync(out, { recursive: true });
const runId = Date.now(), pgName = `orders-workbench-pg-${runId}`, redisName = `orders-workbench-redis-${runId}`, vhost = `/orders-workbench-${runId}`;
const rabbit = process.env.ACCEPTANCE_RABBIT_CONTAINER || 'fashion_ecommerce_rabbitmq';
const apiBase = 'http://localhost:45196/api', webBase = 'http://localhost:45197';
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
    await freePort(45196); await freePort(45197);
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
      'app.recommendation.scheduler.enabled': 'false', 'app.recommendation.freshness.enabled': 'false', 'server.port': '45196',
    };
    const config = path.join(out, 'runtime.properties'), jar = path.join(out, 'acceptance-backend.jar');
    fs.writeFileSync(config, Object.entries(settings).map(([k, v]) => `${k}=${v}`).join('\n'));
    fs.copyFileSync(path.join(root, 'backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar'), jar);
    service('java', ['-jar', jar, '--spring.profiles.active=acceptance', '--spring.config.import=', '--debug=false', '--logging.level.org.springframework=INFO', '--logging.level.org.hibernate=INFO', '--logging.level.com.conglapdev.fashionecommerce=INFO', `--spring.config.additional-location=file:${config.replaceAll('\\', '/')}`], { cwd: out }, 'live-backend.log');
    await waitFor(async () => (await fetch(apiBase + '/actuator/health')).ok, 'backend');
    db = new Client({ host: 'localhost', port: +pgPort, user: 'acceptance', password, database: 'acceptance' }); await db.connect();
    report.flyway = await sql('SELECT version,success FROM flyway_schema_history ORDER BY installed_rank');
    assert.deepEqual(report.flyway.map(x=>Number(x.version)),Array.from({length:22},(_,i)=>i+1));assert.ok(report.flyway.every(x=>x.success));
    report.services={postgres:(await sql('SHOW server_version'))[0].server_version,redis:docker('exec',redisName,'redis-cli','INFO','server').split('\n').find(x=>x.startsWith('redis_version:'))?.trim()};
    await sql('CREATE EXTENSION IF NOT EXISTS pgcrypto');
    await require('./admin-orders-workbench-flow.cjs')({fs,path,out,runId,sql,account,randomUUID,assert,service,root,apiBase,webBase,password,waitFor,request,mutate,click,contains,test,report,
      openBrowser:async()=>{const {default:puppeteer}=await import('puppeteer-core');browser=await puppeteer.launch({executablePath:process.env.CHROME_PATH||'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,userDataDir:path.join(out,`chrome-${runId}`).replaceAll('\\','/')});return browser;}});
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
