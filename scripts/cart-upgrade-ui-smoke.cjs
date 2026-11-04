/* Real Chrome/Vite UI smoke with explicit HTTP fixtures. Backend integration is a separate gate. */
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..');
const output = path.join(root, 'backups/cart-recommendation-upgrade/ui-fixtures');
const base = 'http://localhost:45229';
const api = 'http://localhost:45230';
const category = { id: 'category', name: 'Áo', slug: 'ao', active: true, sortOrder: 0 };
const brand = { id: 'brand', name: 'HCL Fashion', slug: 'hcl', active: true };
const product = { id: '10000000-0000-0000-0000-000000000001', slug: 'ao-linen', name: 'Áo linen thử nghiệm', status: 'ACTIVE', basePrice: 100000,
  avgRating: 4.5, reviewCount: 2, totalSold: 8, createdAt: '2026-11-04T00:00:00Z', category, brand, tags: [],
  images: [{ id: 'main', primary: true, sortOrder: 0, imageUrl: `${api}/images/white.svg` }], variants: [
    { id: '20000000-0000-0000-0000-000000000001', sku: 'WHITE-M', color: 'Trắng', size: 'M', price: 120000, imageUrl: `${api}/images/white.svg`, active: true },
    { id: '20000000-0000-0000-0000-000000000002', sku: 'WHITE-L', color: 'Trắng', size: 'L', price: 120000, imageUrl: `${api}/images/white.svg`, active: true },
    { id: '20000000-0000-0000-0000-000000000003', sku: 'BLACK-S', color: 'Đen', size: 'S', price: 100000, imageUrl: `${api}/images/black.svg`, active: true },
  ] };
const products = Array.from({ length: 4 }, (_, i) => ({ ...product, id: `30000000-0000-0000-0000-00000000000${i}`, slug: `suggestion-${i}`, name: `Sản phẩm thử nghiệm ${i + 1}`, variants: [] }));
const events = [];
let requests = 0, failRecommendations = false;
let browser;
fs.mkdirSync(output, { recursive: true });
const log = fs.createWriteStream(path.join(output, 'vite.log'));
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45229', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true,
  env: { ...process.env, VITE_API_URL: api, VITE_GOOGLE_CLIENT_ID: '' }, stdio: ['ignore', 'pipe', 'pipe'],
});
vite.stdout.pipe(log); vite.stderr.pipe(log);
const report = { mode: 'Chrome + Vite, intercepted public HTTP fixtures; no dev database writes', checks: [], errors: [] };
async function run() {
  for (let i = 0; i < 100; i++) {
    try { if ((await fetch(base)).ok) break; } catch {}
    await new Promise(resolve => setTimeout(resolve, 100));
  }
  const { default: puppeteer } = await import('puppeteer-core');
  browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true,
    userDataDir: path.join(output, `chrome-${Date.now()}`) });
  const page = await browser.newPage();
  page.setDefaultTimeout(15000);
  page.on('pageerror', error => report.errors.push(error.message));
  await page.setRequestInterception(true);
  page.on('request', async request => {
    if (!request.url().startsWith(api)) return request.continue();
    const url = new URL(request.url());
    const headers = { 'access-control-allow-origin': '*', 'access-control-allow-headers': '*', 'access-control-allow-methods': 'GET,POST,OPTIONS' };
    if (request.method() === 'OPTIONS') return request.respond({ status: 204, headers });
    if (url.pathname.startsWith('/images/')) return request.respond({ status: 200, contentType: 'image/svg+xml', headers,
      body: `<svg xmlns="http://www.w3.org/2000/svg" width="600" height="800"><rect width="600" height="800" fill="${url.pathname.includes('black') ? '#45413b' : '#eee9df'}"/><path d="M190 130 90 230l70 100 50-35v365h180V295l50 35 70-100-100-100-60 35h-100z" fill="${url.pathname.includes('black') ? '#29261f' : '#faf8f4'}"/></svg>` });
    let data;
    if (url.pathname === '/v1/categories') data = [category];
    else if (url.pathname === '/v1/products/cards') {
      const requested = JSON.parse(request.postData()).productIds;
      data = { products: [product, ...products].filter(item => requested.includes(item.id)), availableProductIds: requested };
    }
    else if (url.pathname === '/v1/brands') data = [brand];
    else if (url.pathname === '/v1/tags') data = [];
    else if (url.pathname === '/v1/events') { events.push(JSON.parse(request.postData())); data = { status: 'RECORDED', eventId: 'event', sessionContextUpdated: true }; }
    else if (url.pathname === '/v1/recommendations/cart') {
      requests++;
      if (failRecommendations) return request.respond({ status: 503, headers, contentType: 'application/json', body: JSON.stringify({ success: false, errorCode: 'INTERNAL_ERROR' }) });
      data = { products, contextLimited: false, totalVariantCount: 1, contextVariantCount: 1,
        presentation: { source: 'trending', k: 4, recommendations: products.map(p => ({ productId: p.id, baseScore: 1, finalScore: 1, source: 'trending' })) } };
    } else if (url.pathname === '/v1/recommendations/cart/bestsellers') data = { products: [], title: 'Sản phẩm bán chạy', presentation: { recommendations: [], source: 'bestseller', poolSource: 'BESTSELLER' } };
    else if (url.pathname === '/v1/recommendations') data = { source: 'trending', k: 12, recommendations: [] };
    else if (url.pathname.endsWith('/reviews/summary')) data = { productId: product.id, avgRating: 0, reviewCount: 0, ratingBreakdown: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 } };
    else if (url.pathname.endsWith('/reviews')) data = { content: [], totalElements: 0, totalPages: 0, page: 0, size: 10, last: true };
    else if (url.pathname === '/v1/products') data = { content: [{ ...product, variants: [] }], totalElements: 1, totalPages: 1, page: 0, size: 20, last: true };
    else if (url.pathname.startsWith('/v1/products/')) data = product;
    else data = [];
    return request.respond({ status: 200, headers, contentType: 'application/json', body: JSON.stringify({ success: true, data }) });
  });
  async function click(text, selector = 'body') {
    const found = await page.evaluateHandle((text, selector) => [...document.querySelector(selector).querySelectorAll('button,a')].find(node => node.textContent.trim() === text), text, selector);
    assert.ok(found.asElement(), `Control ${text}`); await found.asElement().click(); await found.dispose();
  }
  async function assertNoOverflow() { assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true); }
  async function screenshot(name) {
    const modal = await page.$('[role="dialog"]');
    if (modal) await page.waitForFunction(() => [...document.querySelectorAll('[role="dialog"] article')].filter(node => {
      const r = node.getBoundingClientRect(); return r.left < innerWidth && r.right > 0 && r.top < innerHeight && r.bottom > 0;
    }).every(node => Number(getComputedStyle(node).opacity) >= 0.99));
    await page.screenshot({ path: path.join(output, `${name}.png`), fullPage: !modal });
  }
  await page.setViewport({ width: 1440, height: 1000 });
  await page.goto(`${base}/products/${product.slug}`);
  await page.waitForFunction(() => [...document.querySelectorAll('h1')].some(node => node.textContent.includes('Áo linen')));
  await screenshot('desktop-pdp-baseline-theme');
  await click('Trắng'); await click('M');
  await page.click('button[aria-label="Tăng số lượng"]');
  await click('Thêm vào giỏ hàng');
  await page.waitForSelector('[role="dialog"] .commerce-product-rail');
  assert.equal(await page.$$eval('[role="dialog"]', dialogs => dialogs.length), 1);
  assert.equal(await page.$eval('[role="dialog"]', node => node.textContent.includes('Trắng / M') && node.textContent.includes('Số lượng vừa thêm: 2')), true);
  assert.equal(await page.$$eval('[role="dialog"] .quick-add', nodes => nodes.length), 0);
  await screenshot('desktop-confirmation');
  await page.keyboard.press('Escape');
  assert.equal(await page.evaluate(() => document.activeElement.textContent.trim()), 'Thêm vào giỏ hàng');
  assert.equal(await page.evaluate(() => document.body.style.overflow), '');
  report.checks.push('PDP White/M quantity 2, accepted amount, four readonly suggestions, Escape/focus/scroll');
  await page.goto(`${base}/products`);
  await page.waitForSelector('.quick-add');
  await screenshot('desktop-catalog-theme');
  await click('Thêm nhanh +');
  await page.waitForSelector('[role="dialog"]');
  await click('Đen', '[role="dialog"]'); await click('S', '[role="dialog"]');
  await click('Thêm vào giỏ hàng', '[role="dialog"]');
  await page.waitForFunction(() => document.querySelector('[role="dialog"]')?.textContent.includes('Đã thêm sản phẩm vào giỏ hàng'));
  assert.equal(await page.$$eval('[role="dialog"]', nodes => nodes.length), 1);
  await screenshot('desktop-card-to-confirmation');
  await click('Xem giỏ hàng', '[role="dialog"]');
  await page.waitForFunction(() => location.pathname === '/cart');
  await page.waitForFunction(() => document.querySelector('main')?.textContent.includes('Trắng / M') && document.querySelector('main')?.textContent.includes('Đen / S'));
  await page.waitForSelector('section[aria-label="Đã xem gần đây"]');
  const warning = await page.$eval('aside[aria-label="Cảnh báo lừa đảo giao hàng"]', node => ({ text: node.innerText.replace(/\s+/g, ' '), controls: node.querySelectorAll('a,button').length, role: node.getAttribute('role') }));
  assert.equal(warning.text, 'CẢNH BÁO LỪA ĐẢO GIAO HÀNG TUYỆT ĐỐI KHÔNG chuyển khoản vào tài khoản lạ hoặc tài khoản cá nhân. Chỉ thanh toán tiền mặt khi trực tiếp nhận hàng.');
  assert.equal(warning.controls, 0); assert.notEqual(warning.role, 'alert');
  await screenshot('desktop-cart-foundation');
  report.checks.push('Catalog card asks for variant, no stacked dialogs, cart shows both variants');
  for (const width of [360, 390]) {
    await page.setViewport({ width, height: 844 });
    await page.goto(`${base}/products/${product.slug}`);
    await page.waitForSelector('button[aria-label="Trắng"]');
    await click('Trắng'); await click('M'); await click('Thêm vào giỏ hàng');
    await page.waitForSelector('[role="dialog"] .commerce-product-rail');
    await assertNoOverflow();
    const footer = await page.$eval('[role="dialog"] .commerce-dialog-footer', node => { const r = node.getBoundingClientRect(); return r.bottom <= innerHeight && r.top >= 0; });
    assert.equal(footer, true);
    await screenshot(`mobile-${width}-confirmation`);
    await page.keyboard.press('Escape');
    await page.goto(`${base}/cart`); await page.waitForSelector('main'); await assertNoOverflow();
    await screenshot(`mobile-${width}-cart`);
  }
  report.checks.push('360/390px dialog footer in viewport, horizontal rail, no document overflow');
  failRecommendations = true;
  await page.goto(`${base}/products/${product.slug}`); await page.waitForSelector('button[aria-label="Trắng"]');
  await click('Trắng'); await click('M'); await click('Thêm vào giỏ hàng');
  await page.waitForFunction(() => document.querySelector('[role="dialog"]')?.textContent.includes('Đã thêm sản phẩm vào giỏ hàng'));
  await click('Tiếp tục mua sắm', '[role="dialog"]');
  assert.equal(await page.$('[role="dialog"]'), null);
  report.checks.push('Recommendation 503 does not prevent confirmation or closing');
  assert.equal(events.filter(event => event.eventType === 'ADD_TO_CART').length, 5);
  assert.equal(report.errors.length, 0, report.errors.join('\n'));
  report.requestCount = requests;
}
run().catch(error => { report.errors.push(error.stack); process.exitCode = 1; }).finally(async () => {
  if (browser) await browser.close();
  vite.kill(); log.end();
  fs.writeFileSync(path.join(output, 'report.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report, null, 2));
});
