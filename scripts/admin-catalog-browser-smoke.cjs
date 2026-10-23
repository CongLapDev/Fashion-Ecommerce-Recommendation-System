/* Runs only against the isolated Spring test server started by CatalogBrowserSmokeTest. */
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..'), output = path.join(root, 'backups/admin-catalog-refactor');
const api = process.env.CATALOG_SMOKE_API, token = process.env.CATALOG_SMOKE_TOKEN, base = 'http://localhost:45219';
if (!api || !token) throw new Error('Run through CatalogBrowserSmokeTest with -Dcatalog.browserSmoke=true');
fs.mkdirSync(output, { recursive: true });
const log = fs.createWriteStream(path.join(output, 'vite.log'));
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45219', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true, env: { ...process.env, VITE_API_URL: api, VITE_GOOGLE_CLIENT_ID: '' }, stdio: ['ignore', 'pipe', 'pipe'],
});
vite.stdout.pipe(log); vite.stderr.pipe(log);
let browser, page;
const report = { mode: 'Chrome + real HTTP Spring Boot + isolated H2; external image/messaging providers stubbed', checks: [], errors: [] };
async function read(resource) {
  const response = await fetch(api + resource, { headers: { Authorization: `Bearer ${token}` } });
  assert.equal(response.status, 200, resource); return (await response.json()).data;
}
async function click(text, scope = 'body') {
  await page.waitForFunction((text, scope) => [...document.querySelector(scope).querySelectorAll('button,a')].some(node => node.textContent.trim() === text), {}, text, scope);
  const handle = await page.evaluateHandle((text, scope) => [...document.querySelector(scope).querySelectorAll('button,a')].find(node => node.textContent.trim() === text), text, scope);
  const element = handle.asElement(); assert.ok(element, `Control ${text}`);
  await element.evaluate(node => node.scrollIntoView({ block: 'center', inline: 'center', behavior: 'instant' }));
  await element.click(); await handle.dispose();
}
async function fill(selector, text) { await page.$eval(selector, node => { node.value = ''; node.dispatchEvent(new Event('input', { bubbles: true })); }); await page.type(selector, text); }
async function textAppears(text) { await page.waitForFunction(text => document.body.innerText.includes(text), {}, text); }
async function shot(name) {
  if (await page.$('[role="dialog"]')) await page.waitForFunction(() => { const rect = document.querySelector('[role="dialog"]').getBoundingClientRect(); return rect.left >= 0 && rect.right <= innerWidth; });
  await page.screenshot({ path: path.join(output, name + '.png'), fullPage: true });
}
(async () => {
  try {
    for (let i = 0; i < 100; i++) { try { if ((await fetch(base)).ok) break; } catch {} await new Promise(resolve => setTimeout(resolve, 100)); }
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true, userDataDir: path.join(output, 'chrome-' + Date.now()) });
    page = await browser.newPage(); page.setDefaultTimeout(15000); await page.setViewport({ width: 1440, height: 1000 });
    page.on('pageerror', error => report.errors.push(error.message));
    const requests = []; page.on('request', request => { if (request.url().startsWith(api)) requests.push(new URL(request.url()).pathname); });
    await page.evaluateOnNewDocument(token => sessionStorage.setItem('accessToken', token), token);
    await page.goto(base + '/admin/catalog', { waitUntil: 'networkidle0' });
    await textAppears('Chưa có sản phẩm.'); await shot('01-product-list');
    await click('+ Thêm sản phẩm'); await page.waitForSelector('input[name="name"]:not(:disabled)');
    await fill('input[name="name"]', 'Áo sơ mi nghiệm thu'); await page.focus('input[name="slug"]');
    assert.equal(await page.$eval('input[name="slug"]', node => node.value), 'ao-so-mi-nghiem-thu');
    const categories = await read('/v1/admin/categories'), brands = await read('/v1/admin/brands');
    await page.select('select[name="categoryId"]', categories.find(item => item.slug === 'thoi-trang').id);
    await page.select('select[name="brandId"]', brands[0].id); await fill('input[name="basePrice"]', '199000');
    assert.equal(await page.$eval('button[data-status="ACTIVE"]', node => node.disabled), true);
    assert.equal((await read('/v1/admin/products')).totalElements, 0);
    assert.equal((await read('/v1/products')).totalElements, 0);
    report.checks.push('Single create page shows all sections; nothing persisted before Save; publish disabled without assets');
    const imagePath = path.join(output, 'test-pixel.png');
    fs.writeFileSync(imagePath, Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aD1sAAAAASUVORK5CYII=', 'base64'));
    await (await page.$('input[type="file"]')).uploadFile(imagePath); await page.waitForSelector('img[alt="test-pixel.png"]'); await textAppears('Ảnh chính');
    await click('+ Thêm màu', '#variants'); await page.click('button[aria-label="Chọn ảnh 1 (ảnh chính)"]');
    await click('Đen', '#variants');
    await page.setViewport({ width: 390, height: 844 });
    const colorSetup = await page.$('section[aria-label="Màu sắc và ảnh đại diện"]');
    await colorSetup.evaluate(node => node.scrollIntoView({ block: 'start' }));
    const colorBounds = await colorSetup.evaluate(node => ({ width: node.clientWidth, content: node.scrollWidth }));
    assert.ok(colorBounds.content <= colorBounds.width, 'Color setup must not overflow on mobile');
    await colorSetup.screenshot({ path: path.join(output, '02b-color-setup-mobile.png') });
    await page.setViewport({ width: 1440, height: 1000 });
    await click('Áp dụng màu', '#variants');
    await textAppears('Chưa thêm kích cỡ/biến thể — chưa lưu');
    await shot('02a-image-first-color');
    report.checks.push('Image-first color setup fits 390px; prepared color marked unsaved; no image dropdown in SKU form');
    assert.equal(await page.$('select[aria-label="Ảnh đại diện của màu"]'), null);
    await click('M', '#variants'); await fill('input[name="price"]', '199000');
    await click('Thêm biến thể', '#variants'); await textAppears('Đã thêm biến thể vào danh sách, chưa lưu lên hệ thống.');
    await click('L', '#variants'); await click('Thêm biến thể', '#variants');
    await page.waitForFunction(() => document.querySelectorAll('#variants tbody tr').length === 2);
    assert.equal((await read('/v1/admin/products')).totalElements, 0); await shot('02-create-complete-form');
    await click('Lưu và mở bán'); await page.waitForFunction(() => /\/products\/[^/]+\/edit$/.test(location.pathname));
    await textAppears('Đã lưu sản phẩm, hình ảnh và biến thể.'); const id = new URL(page.url()).pathname.split('/')[4];
    assert.equal((await read('/v1/admin/products/' + id)).status, 'ACTIVE'); assert.equal((await read('/v1/products')).totalElements, 1);
    const saved = await read('/v1/admin/products/' + id);
    assert.equal(saved.variants.length, 2); assert.ok(saved.variants.every(variant => variant.imageUrl === saved.images[0].imageUrl));
    assert.ok(saved.variants.every(variant => variant.sku.startsWith('AO-SO-MI-' + id.slice(0, 6).toUpperCase() + '-DEN-')));
    await shot('03-saved-product');
    await page.reload({ waitUntil: 'networkidle0' }); await page.waitForSelector('input[name="name"]');
    assert.equal(await page.$eval('input[name="name"]', node => node.value), 'Áo sơ mi nghiệm thu');
    report.checks.push('One save performs real DRAFT → multipart → two SKUs sharing color image → ACTIVE; real ID-based SKU and edit refresh verified');
    // A second color outside the gallery models existing legacy variant-image URLs.
    const legacyImage = saved.images[0].imageUrl + '#white';
    const legacy = await fetch(api + '/v1/admin/products/' + id + '/variants', { method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ sku: 'QA-WHITE-' + id.slice(0, 6), color: 'Trắng', colorHex: '#ffffff', size: 'M', price: 199000, active: true, imageUrl: legacyImage }) });
    assert.equal(legacy.status, 201);
    const legacyThumbnail = 'https://salt.tikicdn.com/cache/280x280/ts/product/b9/d1/5c/4f0a5555216b601db6045419b8ba4955.jpg';
    const gray = await fetch(api + '/v1/admin/products/' + id + '/variants', { method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }, body: JSON.stringify({ sku: 'QA-GRAY-' + id.slice(0, 6), color: 'Ghi', size: 'M', price: 199000, active: true, imageUrl: legacyThumbnail }) });
    assert.equal(gray.status, 201);
    const customer = await browser.newPage(); await customer.setViewport({ width: 1440, height: 1000 });
    customer.on('pageerror', error => report.errors.push(error.message));
    await customer.goto(base + '/products/ao-so-mi-nghiem-thu', { waitUntil: 'networkidle0' });
    await customer.waitForSelector('button[aria-label="Trắng"]'); await customer.click('button[aria-label="Trắng"]');
    await customer.waitForFunction(url => document.querySelector('img[alt="Áo sơ mi nghiệm thu — ảnh 1"]')?.getAttribute('src') === url, {}, legacyImage);
    assert.equal(await customer.$eval('button[aria-label="Trắng"] img', node => node.getAttribute('src')), legacyImage);
    const photoDialog = '[role="dialog"][aria-label^="Ảnh sản phẩm"]';
    assert.equal(await customer.$(photoDialog), null, 'Choosing white must not open the viewer');
    await customer.$eval('button[aria-label="Ghi"]', node => node.scrollIntoView({ block: 'center', inline: 'center', behavior: 'instant' }));
    await customer.waitForFunction(() => { const node = document.querySelector('button[aria-label="Ghi"]'), rect = node.getBoundingClientRect(); return node.contains(document.elementFromPoint(rect.x + rect.width / 2, rect.y + rect.height / 2)); });
    await customer.click('button[aria-label="Ghi"]');
    const resolvedImage = legacyThumbnail.replace('/cache/280x280/', '/cache/w1200/');
    await customer.waitForFunction(url => { const image = document.querySelector('img[alt="Áo sơ mi nghiệm thu — ảnh 1"]'); return image?.getAttribute('src') === url && image.complete && image.naturalWidth >= 1200; }, {}, resolvedImage);
    assert.equal(await customer.$(photoDialog), null);
    assert.equal(await customer.$eval('img[alt="Áo sơ mi nghiệm thu — ảnh 1"]', image => getComputedStyle(image).objectFit), 'cover');
    await customer.screenshot({ path: path.join(output, '08-restored-product-gallery.png'), fullPage: false });
    await customer.click('button[aria-label="Xem ảnh 1"]');
    await customer.waitForSelector(photoDialog);
    await customer.waitForFunction(selector => { const image = document.querySelector(selector + ' img'); return image?.complete && image.naturalWidth >= 1200; }, {}, photoDialog);
    await customer.screenshot({ path: path.join(output, '06-high-resolution-viewer.png'), fullPage: false });
    await customer.setViewport({ width: 390, height: 844 });
    const viewerBounds = await customer.$eval(photoDialog, node => ({ left: node.getBoundingClientRect().left, right: node.getBoundingClientRect().right }));
    assert.ok(viewerBounds.left >= 0 && viewerBounds.right <= 390);
    await customer.evaluate(selector => [...document.querySelectorAll(selector + ' button')].find(node => node.textContent.trim() === 'Phóng to 1:1').click(), photoDialog);
    await customer.waitForFunction(selector => document.querySelector(selector + ' img')?.getBoundingClientRect().width >= 1200, {}, photoDialog);
    await customer.screenshot({ path: path.join(output, '07-mobile-photo-zoom.png'), fullPage: false });
    await customer.keyboard.press('ArrowRight'); await customer.keyboard.press('Escape');
    await customer.waitForSelector(photoDialog, { hidden: true });
    assert.notEqual(await customer.$eval('body', node => node.style.overflow), 'hidden');
    report.checks.push('Real CDN thumbnail resolves to 1200px same-color asset; explicit viewer, mobile 1:1 zoom, keyboard and scroll restoration verified');
    await customer.close(); report.checks.push('PDP color thumbnail/name switches main image before size selection, including legacy URL outside gallery');
    await fill('input[name="name"]', 'Nội dung chưa lưu');
    page.once('dialog', dialog => dialog.dismiss()); await click('← Quay lại danh sách');
    assert.ok(page.url().includes('/edit'));
    page.once('dialog', dialog => dialog.accept()); await click('← Quay lại danh sách'); await textAppears('Quản lý nội dung, ảnh và biến thể');
    await click('Sửa'); await page.waitForSelector('input[name="name"]'); await fill('input[name="name"]', 'Thay đổi chưa lưu khi quay lại');
    page.once('dialog', dialog => dialog.dismiss()); await page.goBack({ waitUntil: 'domcontentloaded', timeout: 2000 }).catch(() => {});
    await page.waitForFunction(() => location.pathname.endsWith('/edit')); await textAppears('Thông tin cơ bản');
    page.once('dialog', dialog => dialog.accept()); await click('← Quay lại danh sách');
    report.checks.push('Unsaved changes protected on sidebar navigation and browser Back');
    await click('Danh mục', 'main'); await page.waitForSelector('tbody button');
    await page.evaluate(() => [...document.querySelectorAll('tbody tr')].find(row => row.innerText.includes('Áo kiểm thử')).querySelector('button').click());
    await page.waitForSelector('[role="dialog"]');
    assert.equal(await page.$eval('input[name="sortOrder"]', node => node.value), '17');
    assert.equal(await page.$eval('select[name="parentId"]', node => node.value), categories.find(item => item.slug === 'thoi-trang').id);
    assert.equal(await page.$eval('input[name="active"]', node => node.checked), false); await shot('04-reference-drawer');
    await fill('input[name="name"]', 'Áo kiểm thử cập nhật'); await click('Cập nhật'); await page.waitForSelector('[role="dialog"]', { hidden: true });
    const child = (await read('/v1/admin/categories')).find(item => item.slug === 'ao-kiem-thu');
    assert.equal(child.sortOrder, 17); assert.equal(child.active, false); assert.equal(child.parentId, categories.find(item => item.slug === 'thoi-trang').id);
    report.checks.push('Reference drawer preserves sortOrder=17, parentId, inactive and closes after successful PUT');
    await page.setViewport({ width: 390, height: 844 }); await click('+ Thêm mới'); await page.waitForSelector('[role="dialog"]');
    await page.waitForFunction(() => { const rect = document.querySelector('[role="dialog"]').getBoundingClientRect(); return rect.left >= 0 && rect.right <= innerWidth; });
    const bounds = await page.$eval('[role="dialog"]', node => ({ left: node.getBoundingClientRect().left, right: node.getBoundingClientRect().right }));
    assert.ok(bounds.left >= 0 && bounds.right <= 390); await shot('05-reference-mobile'); await page.keyboard.press('Escape');
    await page.waitForSelector('[role="dialog"]', { hidden: true });
    assert.ok(!requests.some(resource => resource.includes('/inventory'))); assert.deepEqual(report.errors, []);
    report.checks.push('390px drawer fits viewport, Escape closes; zero Inventory API calls and zero browser errors');
    report.result = 'PASS'; console.log(JSON.stringify(report));
  } catch (error) {
    report.result = 'FAIL'; report.error = error.message; console.error(error.stack); process.exitCode = 1;
    if (page) { await shot('failure').catch(() => {}); fs.writeFileSync(path.join(output, 'failure.txt'), await page.evaluate(() => document.body.innerText).catch(() => '')); }
  } finally {
    if (browser) await browser.close(); vite.kill(); log.end(); fs.writeFileSync(path.join(output, 'result.json'), JSON.stringify(report, null, 2));
  }
})();
