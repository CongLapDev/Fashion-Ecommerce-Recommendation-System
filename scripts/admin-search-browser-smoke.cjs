/* Real Chrome + isolated Spring/PostgreSQL. Run through AdminSearchPostgresIntegrationTest. */
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..'), output = path.join(root, 'backups/admin-search-phase-4');
const api = process.env.ADMIN_SEARCH_SMOKE_API, token = process.env.ADMIN_SEARCH_SMOKE_TOKEN;
const product = process.env.ADMIN_SEARCH_SMOKE_PRODUCT, order = process.env.ADMIN_SEARCH_SMOKE_ORDER;
if (!api || !token || !product || !order) throw new Error('Run with -DadminSearch.browserSmoke=true');
const base = 'http://localhost:45223'; fs.mkdirSync(output, { recursive: true });
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45223', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true, env: { ...process.env, VITE_API_URL: api, VITE_GOOGLE_CLIENT_ID: '' }, stdio: 'ignore',
});
let browser, page, paletteOpen = false, failOrders = false;
const report = { mode: 'Chrome + real Spring HTTP/JWT/JPA + PostgreSQL Testcontainers; one order search failure injected for UX verification', checks: [], errors: [] };
const requests = [];
const shot = name => page.screenshot({ path: path.join(output, name + '.png'), fullPage: true });
async function openSearch() {
  await page.keyboard.down('Control'); await page.keyboard.press('k'); await page.keyboard.up('Control');
  await page.waitForSelector('.admin-search-dialog[open]'); paletteOpen = true;
  assert.equal(await page.$eval('.admin-search-field input', node => document.activeElement === node), true);
}
async function search(term) {
  await page.click('.admin-search-field input'); await page.keyboard.down('Control'); await page.keyboard.press('a'); await page.keyboard.up('Control');
  await page.type('.admin-search-field input', term);
  await page.waitForFunction(() => !document.querySelector('.admin-search-help').textContent.includes('Đang tìm kiếm'));
}
async function choose(kind) { paletteOpen = false; await page.click(`[id^="admin-search-${kind}-"][role="option"]`); }
(async () => {
  try {
    for (let i = 0; i < 100; i++) { try { if ((await fetch(base)).ok) break; } catch {} await new Promise(resolve => setTimeout(resolve, 100)); }
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
    page = await browser.newPage(); page.setDefaultTimeout(15000); await page.setViewport({ width: 1440, height: 1000 });
    page.on('pageerror', error => report.errors.push(error.message));
    await page.evaluateOnNewDocument(token => sessionStorage.setItem('accessToken', token), token);
    await page.setRequestInterception(true);
    page.on('request', request => {
      const url = new URL(request.url());
      if (request.method() === 'GET' && paletteOpen && request.url().startsWith(api) && url.searchParams.has('search')) requests.push({ path: url.pathname, size: url.searchParams.get('size'), search: url.searchParams.get('search') });
      if (failOrders && url.pathname === '/api/v1/admin/orders' && url.searchParams.has('search')) return void request.respond({ status: 503, contentType: 'application/json', body: JSON.stringify({ success: false, errorCode: 'NETWORK_UNAVAILABLE' }) });
      void request.continue();
    });
    await page.goto(base + '/admin/catalog');
    await page.waitForSelector('.admin-search-trigger');
    await openSearch(); await search('SEARCH');
    for (const kind of ['products', 'orders', 'users']) assert.ok(await page.$(`[id^="admin-search-${kind}-"][role="option"]`));
    assert.ok((await page.$eval('.admin-search-results', node => node.textContent)).includes('Bản nháp'));
    await shot('01-desktop-three-groups');
    await search('demo-search-m'); await choose('products');
    await page.waitForFunction(product => location.pathname === `/admin/catalog/products/${product}/edit`, {}, product);
    await page.waitForSelector('input[name="name"]:not(:disabled)');
    report.checks.push('Ctrl+K focuses input; all 3 groups use real APIs; hidden SKU finds DRAFT product under inactive category/brand and opens actual editor');

    await openSearch(); await search('0901234567');
    assert.equal(await page.$$eval('[role="option"]', nodes => nodes.length), 1);
    await page.keyboard.press('ArrowDown'); paletteOpen = false; await page.keyboard.press('Enter');
    await page.waitForFunction(order => location.pathname === '/admin/orders' && new URLSearchParams(location.search).get('orderId') === order, {}, order);
    await page.waitForSelector('[role="dialog"]');
    await page.keyboard.press('Escape'); await page.waitForSelector('[role="dialog"]', { hidden: true });
    await page.waitForFunction(() => !new URLSearchParams(location.search).has('orderId'));
    report.checks.push('Phone search returns the real order; ArrowDown + Enter opens its drawer');

    await openSearch(); await search('search.customer@example.test'); await choose('users');
    await page.waitForFunction(() => location.pathname === '/admin/users' && new URLSearchParams(location.search).get('search') === 'search.customer@example.test');
    await page.waitForFunction(() => document.body.innerText.includes('search.customer@example.test'));
    report.checks.push('Email search opens the filtered real user list with the expected customer');

    failOrders = true;
    await openSearch(); await search('SEARCH');
    await page.waitForSelector('.admin-search-error');
    assert.ok(await page.$('[id^="admin-search-products-"][role="option"]'));
    assert.ok(await page.$('[id^="admin-search-users-"][role="option"]'));
    await shot('02-partial-error');
    report.checks.push('Injected order API 503 preserves successful product and user groups with a retry action');
    await page.keyboard.press('Escape'); paletteOpen = false; failOrders = false;
    assert.equal(await page.$eval('.admin-search-trigger', node => document.activeElement === node), true);

    await page.setViewport({ width: 390, height: 844 });
    await page.waitForFunction(() => getComputedStyle(document.querySelector('.admin-sidebar')).visibility === 'hidden');
    await page.click('.admin-search-trigger'); paletteOpen = true;
    await page.waitForSelector('.admin-search-dialog[open]'); await search('SEARCH');
    const rect = await page.$eval('.admin-search-dialog', node => { const r = node.getBoundingClientRect(); return { width: r.width, height: r.height, left: r.left, top: r.top }; });
    assert.equal(rect.width, 390); assert.equal(rect.height, 844); assert.equal(rect.left, 0); assert.equal(rect.top, 0);
    await page.keyboard.press('Tab'); await page.keyboard.press('Tab');
    assert.equal(await page.evaluate(() => !!document.activeElement.closest('dialog')), true);
    await shot('03-mobile-search');
    await page.keyboard.press('Escape'); paletteOpen = false;
    assert.equal(await page.$eval('.admin-search-trigger', node => document.activeElement === node), true);
    assert.ok(requests.length >= 9); assert.ok(requests.every(request => request.size === '5'));
    assert.deepEqual(report.errors, []);
    report.checks.push('390px: fullscreen native modal, focus remains inside, Escape returns to search trigger; all palette requests limited to size=5');
    fs.writeFileSync(path.join(output, 'report.json'), JSON.stringify(report, null, 2)); console.log(JSON.stringify(report, null, 2));
  } catch (error) { if (page) await shot('failure'); throw error; }
  finally { if (browser) await browser.close(); vite.kill(); }
})().catch(error => { console.error(error.stack); process.exitCode = 1; });
