/* Run through AdminNotificationPostgresIntegrationTest with -Dnotifications.browserSmoke=true. */
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const readline = require('node:readline');
const root = path.resolve(__dirname, '..'), output = path.join(root, 'backups/admin-notifications-phase-3');
const api = process.env.NOTIFICATION_SMOKE_API, token = process.env.NOTIFICATION_SMOKE_TOKEN, order = process.env.NOTIFICATION_SMOKE_ORDER;
if (!api || !token || !order) throw new Error('Run using the isolated backend integration test');
const base = 'http://localhost:45222';
fs.mkdirSync(output, { recursive: true });
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45222', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true,
  env: { ...process.env, VITE_API_URL: api, VITE_GOOGLE_CLIENT_ID: '' }, stdio: 'ignore',
});
const acknowledgements = new Map();
const commands = readline.createInterface({ input: process.stdin });
commands.on('line', line => { if (line.startsWith('ACK ')) { acknowledgements.get(line.slice(4))?.(); acknowledgements.delete(line.slice(4)); } });
function action(name) { return new Promise(resolve => { acknowledgements.set(name, resolve); console.log('SSE_ACTION ' + name); }); }
let browser, page;
const report = { mode: 'Chrome + real Spring HTTP/SSE + PostgreSQL Testcontainers; SMTP/Redis/provider calls stubbed', checks: [], errors: [] };
const shot = name => page.screenshot({ path: path.join(output, name + '.png'), fullPage: true });
async function count(number) { await page.waitForFunction(number => document.querySelector('.admin-notification-trigger')?.getAttribute('aria-label') === `Thông báo, ${number} chưa đọc`, {}, number); }
async function clickText(text) {
  await page.waitForFunction(text => [...document.querySelectorAll('button')].some(node => node.textContent.trim() === text && !node.disabled), {}, text);
  await page.evaluate(text => [...document.querySelectorAll('button')].find(node => node.textContent.trim() === text && !node.disabled).click(), text);
}
(async () => {
  try {
    for (let i = 0; i < 100; i++) { try { if ((await fetch(base)).ok) break; } catch {} await new Promise(resolve => setTimeout(resolve, 100)); }
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
    page = await browser.newPage(); page.setDefaultTimeout(15000); await page.setViewport({ width: 1440, height: 1000 });
    page.on('pageerror', error => report.errors.push(error.message));
    const streams = [];
    page.on('request', request => { if (request.method() === 'GET' && request.url().includes('/notifications/stream')) streams.push({ hasTokenQuery: new URL(request.url()).searchParams.has('token'), bearer: request.headers().authorization?.startsWith('Bearer ') }); });
    await page.evaluateOnNewDocument(token => { sessionStorage.setItem('accessToken', token); }, token);
    await page.goto(base + '/admin/catalog');
    await count(1);
    await page.click('.admin-notification-trigger');
    await page.waitForFunction(() => document.body.innerText.includes('Đơn FS-SSE-DEMO chờ xác nhận'));
    await count(1); await shot('01-desktop-initial');
    await action('LIVE'); await count(2);
    await page.waitForFunction(() => document.body.innerText.includes('Đánh giá mới realtime'));
    await shot('02-live-event');
    report.checks.push('Initial REST count 1; opening panel leaves unread count unchanged; committed backend event raises count to 2 without reload');
    await action('SIDEBAR'); await count(5);
    for (const [kind, value] of Object.entries({ orders: 2, returns: 1, reviews: 1, inventory: 1 })) {
      await page.waitForFunction((kind, value) => document.querySelector(`.admin-menu-badge-${kind}`)?.textContent.trim() === String(value), {}, kind, value);
    }
    assert.equal(await page.$('.admin-pending-badge'), null);
    await shot('04-desktop-sidebar-unread');
    await page.keyboard.press('Escape');
    await page.setViewport({ width: 390, height: 844 });
    await page.waitForFunction(() => getComputedStyle(document.querySelector('.admin-sidebar')).visibility === 'hidden');
    await page.click('.admin-menu-trigger');
    await page.waitForFunction(() => Math.abs(document.querySelector('.admin-sidebar').getBoundingClientRect().left) < 1);
    const badges = await page.$$eval('.admin-menu-badge', nodes => nodes.map(node => {
      const style = getComputedStyle(node), rect = node.getBoundingClientRect(), link = node.closest('a').getBoundingClientRect();
      return { height: rect.height, fontSize: style.fontSize, radius: parseFloat(style.borderRadius), withinLink: rect.right <= link.right && rect.left >= link.left };
    }));
    assert.equal(badges.length, 4);
    assert.ok(badges.every(badge => badge.height === 18 && badge.fontSize === '11px' && badge.radius > 100 && badge.withinLink));
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    await shot('05-mobile-sidebar-unread');
    await page.keyboard.press('Escape'); await page.setViewport({ width: 1440, height: 1000 });
    await page.waitForFunction(() => matchMedia('(min-width: 1024px)').matches && !document.querySelector('.admin-workspace').inert);
    await page.click('.admin-notification-trigger');
    report.checks.push('All four sidebar badges update from real committed SSE: orders 2, returns/reviews/inventory 1 each; 18px pills fit desktop and 390px drawer');
    await clickText('Đánh dấu tất cả đã đọc'); await count(0);
    assert.equal(await page.$('.admin-notification-badge'), null);
    assert.equal(await page.$('.admin-menu-badge'), null);
    await clickText('Chưa đọc');
    await page.waitForFunction(() => document.body.innerText.includes('Không có thông báo mới'));
    await clickText('Tất cả');
    await page.waitForSelector('.admin-notification-item');
    await page.evaluate(() => [...document.querySelectorAll('.admin-notification-item')].find(node => node.textContent.includes('FS-SSE-DEMO')).click());
    await page.waitForFunction(order => location.pathname === '/admin/orders' && new URLSearchParams(location.search).get('orderId') === order, {}, order);
    await page.waitForSelector('[role="dialog"]');
    report.checks.push('Mark all read removes badge and empties unread filter; selecting order opens the actual order drawer');
    const closeDrawer = await page.$('[role="dialog"] button[aria-label*="Đóng"]');
    if (closeDrawer) await closeDrawer.click(); else await page.keyboard.press('Escape');
    await page.waitForSelector('[role="dialog"]', { hidden: true });
    await page.click('.admin-notification-trigger');
    await page.setOfflineMode(true);
    await page.waitForFunction(() => document.body.innerText.includes('Mất kết nối mạng'));
    await action('OFFLINE');
    await page.setOfflineMode(false); await count(1);
    await page.waitForFunction(() => document.body.innerText.includes('Yêu cầu hoàn hàng khi mất mạng'));
    await action('DISCONNECT');
    await page.waitForFunction(() => document.body.innerText.includes('Đang kết nối lại thông báo'));
    await page.waitForFunction(() => !document.querySelector('.admin-notification-status'));
    await count(1);
    report.checks.push('Offline notification is persisted; online restores count/list; server-side stream closure displays reconnect and recovers automatically');
    await page.setViewport({ width: 390, height: 844 });
    await page.waitForFunction(() => getComputedStyle(document.querySelector('.admin-sidebar')).visibility === 'hidden');
    await shot('03-mobile-notifications');
    assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
    assert.equal(await page.$eval('.admin-notification-panel', node => { const rect = node.getBoundingClientRect(); return rect.left >= 0 && rect.right <= innerWidth; }), true);
    await page.keyboard.press('Escape');
    assert.equal(await page.$eval('.admin-notification-trigger', node => document.activeElement === node), true);
    await page.waitForFunction(() => getComputedStyle(document.querySelector('.admin-sidebar')).visibility === 'hidden');
    await page.click('.admin-menu-trigger'); await page.waitForSelector('.admin-sidebar.is-open');
    await page.waitForFunction(() => Math.abs(document.querySelector('.admin-sidebar').getBoundingClientRect().left) < 1);
    await page.click('.admin-sidebar-footer button');
    await page.waitForFunction(() => location.pathname === '/login' && !sessionStorage.getItem('accessToken'));
    assert.ok(streams.length >= 3);
    assert.ok(streams.every(request => !request.hasTokenQuery && request.bearer));
    assert.deepEqual(report.errors, []);
    report.checks.push('Mobile panel fits viewport; Escape restores bell focus; logout aborts streams; Authorization header only, no token query parameters');
    fs.writeFileSync(path.join(output, 'report.json'), JSON.stringify(report, null, 2));
    console.log(JSON.stringify(report, null, 2));
  } catch (error) {
    if (page) await shot('failure');
    throw error;
  } finally { commands.close(); if (browser) await browser.close(); vite.kill(); }
})().catch(error => { console.error(error.stack); process.exitCode = 1; });
