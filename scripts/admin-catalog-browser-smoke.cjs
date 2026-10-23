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
  const element = handle.asElement(); assert.ok(element, `Control ${text}`); await element.click(); await handle.dispose();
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
    await shot('02-create-draft'); await click('Lưu và tiếp tục →');
    await page.waitForFunction(() => /\/products\/[^/]+\/edit#images$/.test(location.href)); await textAppears('Đã tạo bản nháp.');
    const id = new URL(page.url()).pathname.split('/')[4];
    assert.equal((await read('/v1/admin/products/' + id)).status, 'DRAFT');
    assert.equal((await read('/v1/products')).totalElements, 0);
    assert.equal(await page.$eval('option[value="ACTIVE"]', node => node.disabled), true);
    report.checks.push('Create auto-slug → DRAFT → edit#images; draft absent from public catalog; ACTIVE disabled');
    const imagePath = path.join(output, 'test-pixel.png');
    fs.writeFileSync(imagePath, Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+aD1sAAAAASUVORK5CYII=', 'base64'));
    await (await page.$('input[type="file"]')).uploadFile(imagePath); await page.waitForSelector('img[alt="Ảnh xem trước khi tải"]');
    await click('Tải lên'); await textAppears('Đã tải ảnh sản phẩm.'); await textAppears('Ảnh chính');
    await fill('input[name="sku"]', 'QA-CATALOG-001'); await fill('input[name="price"]', '199000'); await fill('input[name="size"]', 'M');
    await fill('input[name="color"]', 'Trắng'); await click('Thêm biến thể'); await textAppears('Đã thêm biến thể.'); await shot('03-image-and-sku');
    assert.equal(await page.$eval('option[value="ACTIVE"]', node => node.disabled), false);
    await page.select('#publishing select', 'ACTIVE'); await click('Lưu thay đổi'); await textAppears('Đã lưu thay đổi sản phẩm.');
    assert.equal((await read('/v1/admin/products/' + id)).status, 'ACTIVE'); assert.equal((await read('/v1/products')).totalElements, 1);
    await page.reload({ waitUntil: 'networkidle0' }); await page.waitForSelector('input[name="name"]');
    assert.equal(await page.$eval('input[name="name"]', node => node.value), 'Áo sơ mi nghiệm thu'); await textAppears('QA-CATALOG-001');
    report.checks.push('Real multipart upload → primary badge → SKU → publish ACTIVE → public visibility; edit survives refresh');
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
