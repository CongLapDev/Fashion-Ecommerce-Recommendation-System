// Isolated storefront smoke test: mocks only catalog/chat HTTP; never calls Gemini or payment APIs.
const assert = require('node:assert/strict');
const path = require('node:path');
const fs = require('node:fs');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..');
const base = 'http://localhost:45235';
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45235', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true,
  env: { ...process.env, VITE_API_URL: base + '/api', VITE_GOOGLE_CLIENT_ID: '' }, stdio: 'ignore',
});
let browser;
let chatRequests = 0;
const event = (name, data) => `event: ${name}\ndata: ${JSON.stringify(data)}\n\n`;
(async () => {
  try {
    for (let i = 0; i < 100; i++) {
      try { if ((await fetch(base)).ok) break; } catch {}
      await new Promise(resolve => setTimeout(resolve, 100));
    }
    const { default: puppeteer } = await import('puppeteer-core');
    browser = await puppeteer.launch({ executablePath: process.env.CHAT_SMOKE_BROWSER || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true });
    const page = await browser.newPage();
    const failures = [];
    page.on('pageerror', error => failures.push(error.message));
    page.setDefaultTimeout(10000);
    page.setDefaultNavigationTimeout(30000);
    await page.setRequestInterception(true);
    page.on('request', request => {
      const route = new URL(request.url()).pathname;
      if (!route.startsWith('/api/')) { void request.continue(); return; }
      if (route === '/api/v1/chat/stream') {
        chatRequests++;
        assert.equal(request.method(), 'POST');
        assert.match(request.headers()['x-chat-token'], /^[0-9a-f-]{36}$/);
        const turn = JSON.parse(request.postData());
        const selectedSize = /size L/i.test(turn.message) ? 'L' : null;
        const result = { sessionId: turn.sessionId, turnId: turn.turnId, reply: turn.actionId === 'ASK_SIZE' ? 'Bạn muốn tìm size nào?' : 'Đã kiểm tra lựa chọn trong cửa hàng.',
          products: turn.actionId === 'ASK_SIZE' ? [] : [{ variantId: 'local-variant', productId: 'local-product', name: 'Áo sơ mi trắng HCL', slug: 'ao-so-mi-trang',
            size: selectedSize, availableSizes: ['M', 'L', 'XL'], categoryName: 'Áo sơ mi', style: 'Công sở', gender: 'MALE',
            color: 'Trắng', price: 450000, material: null, imageUrl: null }],
          suggestedActions: [{ id: 'ASK_SIZE', label: 'Chọn size khác' }] };
        void request.respond({ status: 200, contentType: 'text/event-stream', body: event('status', { message: 'Đang kiểm tra tồn kho…' }) + event('result', result) + event('done', { turnId: turn.turnId }) });
        return;
      }
      let data = [];
      if (route.includes('/products')) data = { content: [], totalElements: 0, totalPages: 0, number: 0, size: 20, last: true, first: true };
      void request.respond({ status: 200, contentType: 'application/json', body: JSON.stringify({ success: true, data }) });
    });
    fs.mkdirSync(path.join(root, '.local'), { recursive: true });
    for (const [width, height] of [[1440, 900], [390, 844], [320, 640]]) {
      await page.setViewport({ width, height });
      await page.goto(base + '/products', { waitUntil: 'domcontentloaded' });
      await page.waitForSelector('.chat-launcher');
      const baselineWidth = await page.evaluate(() => document.documentElement.scrollWidth);
      await page.click('.chat-launcher');
      await page.waitForSelector('#chat-message');
      assert.equal(await page.evaluate(() => document.activeElement.id), 'chat-message');
      assert.equal(await page.$eval('#chat-title', el => el.textContent), 'Tư vấn');
      assert.equal(await page.$('.chat-toolbar'), null);
      await page.screenshot({ path: path.join(root, `.local/chatbot-welcome-${width}.png`) });
      await page.type('#chat-message', 'Áo trắng dưới 500 nghìn');
      await page.click('.chat-compose button[type="submit"]');
      await page.waitForSelector('.chat-product');
      const state = await page.evaluate(() => {
        const box = document.querySelector('.chat-panel').getBoundingClientRect();
        return { left: box.left, right: box.right, width: innerWidth,
          link: document.querySelector('.chat-product').getAttribute('href'), text: document.querySelector('.chat-product').textContent,
          scrollWidth: document.documentElement.scrollWidth };
      });
      assert.ok(state.left >= 0 && state.right <= state.width, JSON.stringify(state));
      assert.ok(state.scrollWidth <= Math.max(baselineWidth, state.width), JSON.stringify({ state, baselineWidth }));
      assert.equal(state.link, '/products/ao-so-mi-trang');
      assert.match(state.text, /450\.000/);
      assert.match(state.text, /Còn size: M, L, XL/);
      assert.doesNotMatch(state.text, /Size L/);
      await page.screenshot({ path: path.join(root, `.local/chatbot-${width}.png`) });
      await page.click('.chat-actions button');
      await page.waitForFunction(() => document.querySelectorAll('.chat-turn .chat-answer').length === 2);
      assert.equal(await page.evaluate(() => document.activeElement.id), 'chat-message');
      await page.type('#chat-message', 'size L');
      await page.click('.chat-compose button[type="submit"]');
      await page.waitForFunction(() => document.querySelectorAll('.chat-turn .chat-answer').length === 3);
      const explicit = await page.evaluate(() => document.querySelector('.chat-turn:last-of-type .chat-product')?.textContent);
      assert.match(explicit, /Size L/);
      assert.doesNotMatch(explicit, /Còn size:/);
      const beforeContact = chatRequests;
      await page.click('.chat-contact-trigger');
      await page.waitForSelector('.chat-contact');
      const contact = await page.evaluate(() => ({
        links: [...document.querySelectorAll('.chat-contact-links a')].map(a => a.getAttribute('href')),
        bottom: document.querySelector('.chat-contact-trigger').getBoundingClientRect().bottom,
        height: innerHeight,
        width: innerWidth, scrollWidth: document.documentElement.scrollWidth,
      }));
      assert.deepEqual(contact.links, ['tel:0967317150', 'https://zalo.me/0967317150', 'https://t.me/Lapdzvll']);
      assert.ok(contact.bottom <= contact.height, JSON.stringify(contact));
      assert.ok(contact.scrollWidth <= Math.max(baselineWidth, contact.width), JSON.stringify(contact));
      assert.equal(chatRequests, beforeContact);
      await page.screenshot({ path: path.join(root, `.local/chatbot-contact-${width}.png`) });
      await page.keyboard.press('Escape');
      assert.equal(await page.$('.chat-contact'), null);
      assert.notEqual(await page.$('.chat-panel'), null);
      await page.keyboard.press('Escape');
      await page.waitForSelector('.chat-panel', { hidden: true });
      assert.equal(await page.$('.chat-panel'), null);
      assert.equal(await page.evaluate(() => document.activeElement.className), 'chat-launcher');
      await page.click('.chat-launcher');
      assert.equal(await page.$$eval('.chat-turn', els => els.length), 3);
      await page.click('[aria-label="Tùy chọn tư vấn"]');
      await page.waitForSelector('.chat-options');
      await page.keyboard.press('Escape');
      assert.equal(await page.$('.chat-options'), null);
      assert.notEqual(await page.$('.chat-panel'), null);
      await page.click('[aria-label="Tùy chọn tư vấn"]');
      await page.click('.chat-options button');
      await page.waitForSelector('.chat-welcome');
      assert.equal(await page.$$eval('.chat-turn', els => els.length), 0);
      assert.equal(chatRequests, beforeContact);
      await page.keyboard.press('Escape');
    }
    assert.deepEqual(failures, []);
    console.log(JSON.stringify({ passed: true, widths: [1440, 390, 320], provider: 'mock HTTP', screenshots: '.local/chatbot-*.png' }));
  } finally {
    await browser?.close();
    vite.kill();
  }
})().catch(error => { console.error(error); process.exitCode = 1; });
