/* Real Chrome + Vite; HTTP API fixtures only. Does not read credentials or mutate real data. */
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..');
const preview = process.env.ADMIN_LAYOUT_SMOKE_PREVIEW === 'true';
const output = path.join(root, preview ? 'backups/admin-final-phase-5' : 'backups/admin-layout-phase-1');
const base = 'http://localhost:45221';
fs.mkdirSync(output, { recursive: true });
const ts = require(require.resolve('typescript', { paths: [path.join(root, 'frontend')] }));
const fixtures = {};
const source = fs.readFileSync(path.join(root, 'frontend/src/test/dashboard-fixtures.ts'), 'utf8');
Function('exports', ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS } }).outputText)(fixtures);
const pair = { accessToken: `header.${Buffer.from(JSON.stringify({ sub: 'admin-layout-fixture', roles: ['ROLE_ADMIN'], exp: Math.floor(Date.now() / 1000) + 900 })).toString('base64url')}.fixture`, refreshToken: 'local-smoke-fixture', tokenType: 'Bearer', expiresIn: 900 };
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), ...(preview ? ['preview'] : []), '--host', 'localhost', '--port', '45221', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true,
  env: { ...process.env, VITE_API_URL: base + '/api', VITE_GOOGLE_CLIENT_ID: '' }, stdio: 'ignore',
});
let browser, page, profileCalls = 0;
const report = { mode: `Real Chrome + Vite ${preview ? 'production preview' : 'dev'}; API fixtures intercepted; no live backend authentication`, checks: [], errors: [] };
const chunks = new Set();
let releaseOrders;
const ordersGate = new Promise(resolve => { releaseOrders = resolve; });
async function click(selector) { await page.waitForSelector(selector, { visible: true }); await page.click(selector); }
async function menu() {
  await page.waitForFunction(() => getComputedStyle(document.querySelector('.admin-sidebar')).visibility === 'hidden');
  await click('.admin-menu-trigger');
  await page.waitForSelector('.admin-sidebar.is-open', { visible: true });
}
async function nav(href) {
  await click(`.admin-navigation a[href="${href}"]`);
  await page.waitForFunction(href => location.pathname === href && !!document.querySelector(`.admin-navigation a[href="${href}"][aria-current="page"]`), {}, href);
  await page.waitForFunction(() => !document.querySelector('#admin-content')?.innerText.includes('Đang tải trang quản trị…'));
}
async function noOverflow() {
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true, 'page must not overflow horizontally');
}
async function screenshot(name) { await page.screenshot({ path: path.join(output, name + '.png'), fullPage: true }); }
(async () => {
  try {
    for (let i = 0; i < 100; i++) { try { if ((await fetch(base)).ok) break; } catch {} await new Promise(resolve => setTimeout(resolve, 100)); }
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
    page = await browser.newPage(); page.setDefaultTimeout(15000);
    page.on('pageerror', error => report.errors.push(error.message));
    await page.evaluateOnNewDocument(pair => { sessionStorage.setItem('accessToken', pair.accessToken); localStorage.setItem('refreshToken', pair.refreshToken); }, pair);
    await page.setRequestInterception(true);
    page.on('request', request => {
      const url = new URL(request.url());
      if (preview && url.pathname.startsWith('/assets/') && url.pathname.endsWith('.js')) {
        chunks.add(url.pathname);
        if (url.pathname.includes('/AdminOrdersPage-')) return void ordersGate.then(() => request.continue());
      }
      if (request.url() === 'https://fixture.invalid/broken-avatar.png') return void request.respond({ status: 404 });
      if (!url.pathname.startsWith('/api/')) return void request.continue();
      const headers = { 'Access-Control-Allow-Origin': base, 'Access-Control-Allow-Headers': 'Authorization, Content-Type', 'Access-Control-Allow-Methods': 'GET, POST, PATCH, OPTIONS' };
      if (request.method() === 'OPTIONS') return void request.respond({ status: 204, headers });
      const route = url.pathname;
      let data = [];
      const paged = { content: [], totalElements: 0, totalPages: 0, page: 0, number: 0, size: 20, last: true, first: true };
      if (route === '/api/v1/admin/notifications/stream') return void request.respond({ status: 200, headers, contentType: 'text/event-stream', body: 'event: ready\ndata: {}\n\n' });
      if (route === '/api/v1/admin/notifications') data = paged;
      else if (route === '/api/v1/admin/notifications/unread-count') data = { count: 0, byType: { ORDER_NEEDS_ACTION: 0, RETURN_REQUESTED: 0, REVIEW_PENDING: 0, LOW_STOCK_ALERT: 0 } };
      else if (route === '/api/v1/users/me') { profileCalls++; data = { fullName: 'An Nguyễn', email: 'admin@example.test', avatarUrl: 'https://fixture.invalid/broken-avatar.png' }; }
      else if (route === '/api/v1/admin/returns/pending-count') data = { count: 3 };
      else if (route === '/api/v1/admin/orders/work-queue') data = { codPending: 0, confirmed: 0, processing: 0, shipped: 0, total: 0, latestOrderId: null };
      else if (['/api/v1/admin/products', '/api/v1/admin/orders', '/api/v1/admin/returns', '/api/v1/admin/inventory', '/api/v1/admin/users', '/api/v1/admin/reviews', '/api/v1/admin/coupons'].includes(route)) data = paged;
      else if (route === '/api/v1/admin/dashboard/overview') data = fixtures.dashboardReport.overview;
      else if (route === '/api/v1/admin/dashboard/series') data = fixtures.dashboardReport.series;
      else if (route === '/api/v1/admin/dashboard/customers-overview') data = fixtures.dashboardReport.users;
      else if (route === '/api/v1/admin/dashboard/operations') data = fixtures.dashboardOperations;
      void request.respond({ status: 200, headers, contentType: 'application/json', body: JSON.stringify({ success: true, data }) });
    });
    await page.setViewport({ width: 1440, height: 1000 });
    await page.goto(base + '/admin/catalog/products');
    await page.waitForFunction(() => document.querySelector('.admin-profile-name')?.textContent === 'An Nguyễn' && document.querySelector('.admin-avatar')?.textContent === 'A');
    const desktop = await page.evaluate(() => {
      const side = document.querySelector('.admin-sidebar'), top = document.querySelector('.admin-topbar');
      return { sidebar: getComputedStyle(side).backgroundColor, topbar: getComputedStyle(top).backgroundColor, width: side.getBoundingClientRect().width, height: side.getBoundingClientRect().height, top: side.getBoundingClientRect().top, logoHeight: document.querySelector('.admin-brand-row').getBoundingClientRect().height, topbarHeight: top.getBoundingClientRect().height };
    });
    assert.equal(desktop.sidebar, 'rgb(63, 90, 60)'); assert.equal(desktop.topbar, 'rgb(255, 255, 255)');
    assert.equal(desktop.width, 240); assert.equal(desktop.height, 1000); assert.equal(desktop.top, 0);
    assert.equal(desktop.logoHeight, 64); assert.equal(desktop.topbarHeight, 64);
    assert.equal(await page.$eval('.admin-search-trigger', node => node.disabled), false);
    assert.equal(await page.$eval('.admin-notification-trigger', node => node.disabled), false);
    await noOverflow(); await screenshot('01-desktop-catalog');
    const baseline = profileCalls;
    if (preview) {
      assert.ok([...chunks].some(chunk => chunk.includes('AdminCatalogPage-')));
      assert.ok(![...chunks].some(chunk => chunk.includes('AdminOrdersPage-')));
      const shell = await page.$('.admin-sidebar');
      const navigation = nav('/admin/orders');
      // Keep cleanup reachable if the held chunk or an assertion times out.
      void navigation.catch(() => {});
      await page.waitForFunction(() => document.querySelector('#admin-content')?.innerText.includes('Đang tải trang quản trị…'));
      assert.equal(await shell.evaluate(node => node.isConnected), true);
      assert.equal(profileCalls, baseline);
      await screenshot('00-lazy-loading');
      releaseOrders(); await navigation;
      await page.waitForSelector('h1');
      assert.ok([...chunks].some(chunk => chunk.includes('AdminOrdersPage-')));
      for (const href of ['/admin/inventory', '/admin/users', '/admin/reviews', '/admin/coupons', '/admin/recommendations']) await nav(href);
      report.checks.push('Production chunks requested on demand; delayed Orders chunk shows Suspense while sidebar/profile remain mounted; all primary admin menus load');
      report.chunks = [...chunks];
    }
    for (const href of ['/admin', '/admin/orders', '/admin/returns', '/admin/catalog']) await nav(href);
    assert.equal(profileCalls, baseline); assert.equal(baseline, 1, 'profile fetched once even with StrictMode');
    report.checks.push('1440px: #3f5a3c sidebar 240px x viewport, white topbar/brand 64px, all admin routes and product alias, single profile request');

    await click('.admin-profile-trigger');
    assert.equal(await page.$eval('.admin-profile-link', node => node.getAttribute('href')), '/account/profile');
    await screenshot('02-desktop-profile');
    await page.keyboard.press('Escape');
    assert.equal(await page.$eval('.admin-profile-trigger', node => document.activeElement === node), true);
    report.checks.push('Profile: real response fields, broken-avatar initial fallback, role, profile link, Escape focus restoration');

    await page.setViewport({ width: 1440, height: 460 });
    assert.equal(await page.$eval('.admin-navigation', node => node.scrollHeight > node.clientHeight), true);
    assert.equal(await page.$eval('.admin-sidebar-footer', node => node.getBoundingClientRect().bottom <= innerHeight), true);
    report.checks.push('Short desktop: navigation scrolls independently; footer remains visible');

    for (const width of [390, 768, 1023]) {
      await page.setViewport({ width, height: 844 });
      await page.waitForFunction(() => !matchMedia('(min-width: 1024px)').matches);
      await noOverflow();
      await menu();
      await page.waitForFunction(() => Math.abs(document.querySelector('.admin-sidebar').getBoundingClientRect().left) < 1);
      assert.equal(await page.$eval('.admin-sidebar', node => node.getAttribute('aria-modal')), 'true');
      assert.equal(await page.$eval('.admin-workspace', node => node.inert), true);
      const trapped = await page.evaluate(() => {
        const nodes = document.querySelector('.admin-sidebar').querySelectorAll('a[href],button:not(:disabled),[tabindex="0"]');
        nodes[nodes.length - 1].focus(); return nodes.length;
      });
      assert.ok(trapped > 5);
      await page.keyboard.press('Tab');
      assert.equal(await page.$eval('.admin-sidebar a', node => document.activeElement === node), true);
      await page.keyboard.down('Shift'); await page.keyboard.press('Tab'); await page.keyboard.up('Shift');
      assert.equal(await page.$eval('.admin-sidebar-footer button', node => document.activeElement === node), true);
      if (width === 390) await screenshot('03-mobile-drawer');
      await page.keyboard.press('Escape');
      assert.equal(await page.$eval('.admin-menu-trigger', node => document.activeElement === node), true);
      assert.equal(await page.$eval('.admin-workspace', node => node.inert), false);
      await menu(); await page.mouse.click(width - 10, 200);
      await page.waitForSelector('.admin-sidebar:not(.is-open)');
      assert.equal(await page.$eval('.admin-menu-trigger', node => document.activeElement === node), true);
    }
    report.checks.push('390/768/1023px: no overflow, drawer overlay, inert background, Tab/Shift+Tab trap, Escape and backdrop restore focus');
    await page.setViewport({ width: 390, height: 844 }); await screenshot('04-mobile-catalog');
    await menu(); await nav('/admin/orders');
    assert.equal(await page.$('.admin-sidebar.is-open'), null);
    await noOverflow(); await screenshot('05-mobile-orders');
    await menu(); await page.setViewport({ width: 1280, height: 800 });
    await page.waitForFunction(() => document.body.style.overflow !== 'hidden');
    await page.emulateMediaFeatures([{ name: 'prefers-reduced-motion', value: 'reduce' }]);
    assert.equal(await page.$eval('.admin-sidebar', node => getComputedStyle(node).transitionDuration), '0s');
    await click('.admin-sidebar-footer button');
    await page.waitForFunction(() => location.pathname === '/login' && !sessionStorage.getItem('accessToken'));
    report.checks.push('Drawer closes on route/desktop resize; reduced motion; logout clears session and lands on /login');
    assert.deepEqual(report.errors, []);
    report.profileCalls = profileCalls;
    fs.writeFileSync(path.join(output, 'report.json'), JSON.stringify(report, null, 2));
    console.log(JSON.stringify(report, null, 2));
  } catch (error) {
    if (page) {
      console.log(JSON.stringify(await page.evaluate(() => ({ url: location.href, active: document.activeElement?.tagName, sidebar: document.querySelector('.admin-sidebar')?.className, expanded: document.querySelector('.admin-menu-trigger')?.getAttribute('aria-expanded'), overflow: document.body.style.overflow, width: innerWidth })), null, 2));
      await screenshot('failure');
    }
    throw error;
  } finally {
    if (browser) await browser.close();
    vite.kill();
  }
})().catch(error => { console.error(error.stack); process.exitCode = 1; });
