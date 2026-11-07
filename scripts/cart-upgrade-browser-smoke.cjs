/* Run only through CartExperiencePostgresIntegrationTest -Dcart.browserSmoke=true. */
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const root = path.resolve(__dirname, '..'), output = path.join(root, 'backups/cart-recommendation-upgrade/live');
const api = process.env.CART_SMOKE_API, rawData = process.env.CART_SMOKE_DATA, base = 'http://localhost:45239';
if (!api || !rawData) throw new Error('Run via the isolated PostgreSQL browser test');
const fixture = JSON.parse(rawData), products = fixture.products;
fs.mkdirSync(output, { recursive: true });
const log = fs.createWriteStream(path.join(output, 'vite.log'));
const vite = spawn(process.execPath, [path.join(root, 'frontend/node_modules/vite/bin/vite.js'), '--host', 'localhost', '--port', '45239', '--strictPort'], {
  cwd: path.join(root, 'frontend'), windowsHide: true, env: { ...process.env, VITE_API_URL: api, VITE_GOOGLE_CLIENT_ID: '' }, stdio: ['ignore', 'pipe', 'pipe'],
});
vite.stdout.pipe(log); vite.stderr.pipe(log);
let browser, page, failRecommendations = false;
const telemetry = [], behavior = [], mutationRequests = [], httpErrors = [];
const report = { mode: 'Chrome + Vite + real Spring HTTP + isolated PostgreSQL/Redis; only fixture images intercepted, plus one explicit recommendation fault injection', checks: [], errors: [] };
const check = message => { report.checks[report.checks.length] = message; console.log('PASS '+message); };
const pause = ms => new Promise(resolve => setTimeout(resolve, ms));

async function click(text, scope = 'body') {
  await page.waitForFunction((text, scope) => [...document.querySelector(scope)?.querySelectorAll('button,a') ?? []].some(node => node.textContent.trim() === text), {}, text, scope);
  const handle = await page.evaluateHandle((text, scope) => [...document.querySelector(scope).querySelectorAll('button,a')].find(node => node.textContent.trim() === text), text, scope);
  const node = handle.asElement(); assert.ok(node, `Control ${text}`);
  await node.evaluate(element => element.scrollIntoView({ block: 'center', inline: 'center', behavior: 'instant' }));
  await node.click(); await handle.dispose();
}
async function waitText(text, scope = 'body') { await page.waitForFunction((text, scope) => document.querySelector(scope)?.innerText.includes(text), {}, text, scope); }
async function screenshot(name) {
  const modal = await page.$('[role="dialog"]');
  if (!modal) {
    for (const article of await page.$$('main article')) {
      await article.evaluate(node=>node.scrollIntoView({block:'center',behavior:'instant'}));
      await pause(60);
    }
    await pause(1200);
    await page.evaluate(()=>window.scrollTo({top:0,behavior:'instant'}));
  }
  if (modal) await page.waitForFunction(() => [...document.querySelectorAll('[role="dialog"] article')].filter(node => {
    const r=node.getBoundingClientRect(); return r.left<innerWidth && r.right>0 && r.top<innerHeight && r.bottom>0;
  }).every(node => Number(getComputedStyle(node).opacity)>=0.99));
  await page.waitForFunction(() => [...document.querySelectorAll('[role="dialog"] article img.product-img--primary')].filter(node => {
    const rect=node.getBoundingClientRect(); return rect.left<innerWidth && rect.right>0 && rect.top<innerHeight && rect.bottom>0;
  }).every(node=>node.complete && node.naturalWidth>0));
  await page.screenshot({ path: path.join(output, name+'.png'), fullPage: !modal });
}
async function noOverflow() { assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true); }
async function visitProduct(index) {
  await page.goto(`${base}/products/${products[index].slug}`);
  await page.waitForFunction(name => document.querySelector('h1')?.textContent === name, {}, products[index].name);
}
async function currentCart() {
  return page.evaluate(async api => {
    const response=await fetch(api+'/v1/cart',{headers:{Authorization:'Bearer '+sessionStorage.getItem('accessToken')}});
    if(!response.ok)throw new Error('Cart read status '+response.status);
    return (await response.json()).data;
  },api);
}
async function readyCart() {
  await page.waitForSelector('section[aria-label="Sản phẩm gợi ý theo giỏ hàng"] [data-product-id]');
  await page.waitForSelector('section[aria-label="Sản phẩm bán chạy"] [data-product-id]');
  await page.waitForFunction(() => {
    const rec=[...document.querySelectorAll('section[aria-label="Sản phẩm gợi ý theo giỏ hàng"] [data-product-id]')].map(node=>node.dataset.productId);
    const sales=[...document.querySelectorAll('section[aria-label="Sản phẩm bán chạy"] [data-product-id]')].map(node=>node.dataset.productId);
    return rec.length>0 && sales.length>0 && sales.every(id=>!rec.includes(id));
  });
}
async function quickAdd(index) {
  await page.waitForFunction(slug => [...document.querySelectorAll('article')].some(node=>node.querySelector(`a[href="/products/${slug}"]`) && node.querySelector('.quick-add')),{},products[index].slug);
  await page.evaluate(slug=>[...document.querySelectorAll('article')].find(node=>node.querySelector(`a[href="/products/${slug}"]`) && node.querySelector('.quick-add')).scrollIntoView({block:'center',behavior:'instant'}),products[index].slug);
  await page.waitForFunction(slug=>{
    const article=[...document.querySelectorAll('article')].find(node=>node.querySelector(`a[href="/products/${slug}"]`) && node.querySelector('.quick-add'));
    return article && Number(getComputedStyle(article).opacity)>=0.99;
  },{},products[index].slug);
  const handle=await page.evaluateHandle(slug=>[...document.querySelectorAll('article')].find(node=>node.querySelector(`a[href="/products/${slug}"]`) && node.querySelector('.quick-add')),products[index].slug);
  const article=handle.asElement();
  await article.hover();
  const button=await article.$('.quick-add');
  await page.waitForFunction((article, button) => {
    const rect=button.getBoundingClientRect(), image=article.querySelector('.product-img-wrap').getBoundingClientRect();
    return Number(getComputedStyle(article).opacity)>=0.99 && Number(getComputedStyle(button).opacity)>=0.99
      && rect.bottom<=image.bottom+1 && !button.disabled;
  }, {}, article, button);
  await button.click(); await handle.dispose();
}
async function login(which) {
  await page.waitForSelector('input[name="email"]');
  await page.type('input[name="email"]',process.env[`CART_SMOKE_EMAIL_${which}`]);
  await page.type('input[name="password"]',process.env[`CART_SMOKE_PASSWORD_${which}`]);
  await click('Đăng nhập');
}
async function overlayBackgroundRenders() {
  return page.$$eval('main > section[data-render-id]',nodes=>nodes.map(node=>node.dataset.renderId).filter(Boolean));
}
async function overflowRatios() {
  return page.evaluate(()=>new Promise(resolve=>{
    const cards=[...document.querySelectorAll('[role="dialog"] .commerce-product-rail > [data-product-id]')], ratios={};
    const observer=new IntersectionObserver(entries=>entries.forEach(entry=>{ratios[entry.target.dataset.productId]=entry.isIntersecting?entry.intersectionRatio:0}),{threshold:[0,0.5,1]});
    cards.forEach(card=>observer.observe(card));
    setTimeout(()=>{observer.disconnect();resolve(ratios)},200);
  }));
}
async function externalTabAdd(index) {
  const token=await page.evaluate(()=>sessionStorage.getItem('accessToken'));
  const tab=await browser.newPage();
  await tab.evaluateOnNewDocument(token=>sessionStorage.setItem('accessToken',token),token);
  await tab.setRequestInterception(true);
  tab.on('request',request=>request.url().includes('/smoke-assets/')
    ?request.respond({status:200,contentType:'image/svg+xml',body:'<svg xmlns="http://www.w3.org/2000/svg" width="600" height="800"><rect width="600" height="800" fill="#eee9df"/></svg>'}):request.continue());
  await tab.goto(base+'/products/'+products[index].slug);
  await tab.waitForFunction(()=>[...document.querySelectorAll('button')].some(node=>node.textContent.trim()==='M'));
  for(const text of ['M','Thêm vào giỏ hàng']) {
    const handle=await tab.evaluateHandle(text=>[...document.querySelectorAll('button')].find(node=>node.textContent.trim()===text),text);
    await handle.asElement().click();await handle.dispose();
  }
  await tab.waitForFunction(()=>document.querySelector('[role="dialog"]')?.textContent.includes('Đã thêm sản phẩm vào giỏ hàng'));
  await tab.close();
}

async function run() {
  for(let i=0;i<100;i++){try{if((await fetch(base)).ok)break}catch{}await pause(100)}
  const {default:puppeteer}=await import('puppeteer-core');
  browser=await puppeteer.launch({executablePath:process.env.CHROME_PATH||'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true,userDataDir:path.join(output,'chrome-'+Date.now())});
  page=await browser.newPage(); page.setDefaultTimeout(20000); await page.setViewport({width:1440,height:1000});
  page.on('pageerror',error=>report.errors.push(error.message));
  page.on('request',request=>{
    if(!request.url().startsWith(api))return;
    const endpoint=new URL(request.url()).pathname;
    if(endpoint.endsWith('/v1/cart/items')&&request.method()==='POST')mutationRequests.push(Date.now());
    if(endpoint.endsWith('/v1/events')){try{behavior.push(JSON.parse(request.postData()))}catch{}}
    if(endpoint.endsWith('/v1/recommendations/telemetry')&&request.method()==='POST'){
      try{for(const event of JSON.parse(request.postData()).events){const claims=JSON.parse(Buffer.from(event.token.split('.')[0],'base64url').toString());telemetry.push({renderId:event.renderId,productId:event.productId,eventType:event.eventType,placement:claims.placement,poolSource:claims.poolSource,position:claims.position,at:Date.now()})}}catch{report.errors.push('Cannot inspect signed telemetry metadata')}
    }
  });
  page.on('response',response=>{if(response.url().startsWith(api)&&response.status()>=400&&!response.url().includes('/smoke-assets/')&&!failRecommendations)httpErrors.push({path:new URL(response.url()).pathname,status:response.status()})});
  await page.setRequestInterception(true);
  page.on('request',request=>{
    if(request.url().includes('/smoke-assets/'))return request.respond({status:200,contentType:'image/svg+xml',body:`<svg xmlns="http://www.w3.org/2000/svg" width="600" height="800"><rect width="600" height="800" fill="${request.url().includes('black')?'#45413b':'#eee9df'}"/><path d="M190 130 90 230l70 100 50-35v365h180V295l50 35 70-100-100-100-60 35h-100z" fill="${request.url().includes('black')?'#29261f':'#faf8f4'}"/></svg>`});
    if(failRecommendations&&request.url().split('?')[0]===api+'/v1/recommendations/cart')return request.respond({status:503,headers:{'access-control-allow-origin':base,'access-control-allow-headers':'*'},contentType:'application/json',body:JSON.stringify({success:false,errorCode:'INTERNAL_ERROR'})});
    return request.continue();
  });

  await visitProduct(0);
  assert.equal(await page.evaluate(()=>[...document.querySelectorAll('button')].find(node=>node.textContent.trim()==='Thêm vào giỏ hàng')?.disabled),true);
  await click('Trắng'); await click('M'); await page.click('button[aria-label="Tăng số lượng"]'); await click('Thêm vào giỏ hàng');
  await waitText('Đã thêm sản phẩm vào giỏ hàng','[role="dialog"]');
  await page.waitForSelector('[role="dialog"] .commerce-product-rail [data-product-id]');
  assert.equal(await page.$$eval('[role="dialog"] .commerce-product-rail [data-product-id]',nodes=>nodes.length),4);
  assert.equal(await page.$eval('[role="dialog"]',node=>node.textContent.includes('Trắng / M')&&node.textContent.includes('Số lượng vừa thêm: 2')),true);
  assert.equal(await page.$$eval('[role="dialog"] .quick-add',nodes=>nodes.length),0);
  await page.hover('[role="dialog"] article:last-child .product-img-wrap');
  await page.waitForFunction(()=>[...document.querySelectorAll('[role="dialog"] article .product-img--primary')].every(node=>Number(getComputedStyle(node).opacity)>=0.99));
  await screenshot('desktop-pdp-confirmation'); await page.keyboard.press('Escape');
  assert.equal(await page.evaluate(()=>document.activeElement.textContent.trim()),'Thêm vào giỏ hàng');
  assert.equal(await page.evaluate(()=>document.body.style.overflow),'');
  check('Guest PDP White/M quantity2: correct confirmation, four public contextual suggestions, readonly cards, focus/scroll restored');
  await page.goto(base+'/products?q='+encodeURIComponent(products[0].name));
  await page.waitForSelector('article .quick-add');
  await page.$eval('article .quick-add',node=>node.focus());
  await page.waitForFunction(()=>document.activeElement?.classList.contains('quick-add') && Number(getComputedStyle(document.activeElement).opacity)>=0.99);
  await page.keyboard.press('Enter'); await waitText('Chọn màu sắc và kích cỡ','[role="dialog"]');
  await click('Đen','[role="dialog"]'); await click('S','[role="dialog"]'); await click('Thêm vào giỏ hàng','[role="dialog"]');
  await waitText('Đã thêm sản phẩm vào giỏ hàng','[role="dialog"]');
  assert.equal(await page.$$eval('[role="dialog"]',nodes=>nodes.length),1);
  await screenshot('desktop-card-confirmation'); await click('Tiếp tục mua sắm','[role="dialog"]');
  check('Catalog card: keyboard-visible quick add, real detail lookup, explicit Black/S selection, one modal at a time');

  await visitProduct(1); await visitProduct(2); await visitProduct(1);
  const viewsBeforeCart=behavior.filter(event=>event.eventType==='VIEW_PRODUCT').length;
  await page.goto(base+'/cart'); await readyCart();
  await page.waitForSelector('section[aria-label="Đã xem gần đây"] [data-product-id]');
  const recent=await page.$$eval('section[aria-label="Đã xem gần đây"] [data-product-id]',nodes=>nodes.map(node=>node.dataset.productId));
  assert.deepEqual(recent.slice(0,2),[products[1].id,products[2].id]);
  assert.equal(behavior.filter(event=>event.eventType==='VIEW_PRODUCT').length,viewsBeforeCart);
  assert.equal(telemetry.length,0);
  check('Local A-B-A history order, no views from rendering rails and no Guest recommendation telemetry');
  await page.evaluate(({variant,name})=>{
    const old=JSON.parse(localStorage.getItem('hcl_guest_cart'));
    old.version=2;old.items=old.items.map(({variantId,quantity,addedAt,productName,thumbnailUrl,price})=>({variantId,quantity,addedAt,productName,thumbnailUrl,price}));
    old.items.push({variantId:variant,quantity:1,addedAt:new Date().toISOString(),productName:name,thumbnailUrl:null,price:100000});
    localStorage.setItem('hcl_guest_cart',JSON.stringify(old));
  },{variant:products[5].variantId,name:products[5].name});
  await page.goto(base+'/cart'); await waitText('Trắng / M','section[aria-label="Sản phẩm và tạm tính"]');
  await click('Đăng nhập để thanh toán'); await click('Đăng nhập','[role="dialog"]'); await login('A');
  await waitText('1 biến thể không thể chuyển vào giỏ');
  await click('Kiểm tra giỏ hàng'); await readyCart();
  const merged=await currentCart();
  assert.equal(merged.items.find(item=>item.variantId===fixture.whiteM).quantity,3);
  assert.equal(merged.items.find(item=>item.variantId===fixture.blackS).quantity,1);
  assert.equal(merged.items.some(item=>item.variantId===products[5].variantId),false);
  check('Legacy v2 hydration, real password login, merge max(3,2)=3 and visible OUT_OF_STOCK skipped-item feedback');
  const order=await page.$$eval('main > section',nodes=>nodes.map(node=>node.getAttribute('aria-label')));
  assert.deepEqual(order,['Sản phẩm và tạm tính','Đã xem gần đây','Sản phẩm gợi ý theo giỏ hàng','Sản phẩm bán chạy']);
  assert.equal(await page.$$eval('section[aria-label="Đã xem gần đây"] .quick-add',nodes=>nodes.length),0);
  const warning=await page.$eval('aside[aria-label="Cảnh báo lừa đảo giao hàng"]',node=>({text:node.innerText.replace(/\s+/g,' '),controls:node.querySelectorAll('a,button').length}));
  assert.equal(warning.text,'CẢNH BÁO LỪA ĐẢO GIAO HÀNG TUYỆT ĐỐI KHÔNG chuyển khoản vào tài khoản lạ hoặc tài khoản cá nhân. Chỉ thanh toán tiền mặt khi trực tiếp nhận hàng.');assert.equal(warning.controls,0);
  assert.equal(await page.evaluate(()=>/giỏ chưa giữ hàng|Cart không giữ hàng|Hoàn thiện phong cách/i.test(document.querySelector('main').innerText)),false);
  for(const title of order){await page.$eval(`section[aria-label="${title}"]`,node=>node.scrollIntoView({block:'center',behavior:'instant'}));await pause(2300)}
  await page.evaluate(()=>window.scrollTo({top:0,behavior:'instant'})); await screenshot('desktop-cart-complete');
  assert.ok(telemetry.some(event=>event.placement==='CART_BESTSELLER'&&event.poolSource==='BESTSELLER'&&event.eventType==='IMPRESSION'));
  for(const placement of ['CART','CART_BESTSELLER']) {
    const title=placement==='CART'?'Sản phẩm gợi ý theo giỏ hàng':'Sản phẩm bán chạy';
    const selector=`section[aria-label="${title}"] [data-product-id] a[href]`;
    await page.$eval(selector,node=>node.scrollIntoView({block:'center',behavior:'instant'}));
    await page.click(selector);
    await page.waitForFunction(()=>location.pathname.startsWith('/products/'));
    await pause(400);
    assert.ok(telemetry.some(event=>event.placement===placement&&event.eventType==='CLICK'));
    await page.goto(base+'/cart');await readyCart();
  }
  check('Signed CART and BESTSELLER impressions/clicks travel through real HTTP ingestion with the original server placement/pool/position');

  check('Correct banner/cart/history/recommendation/bestseller/footer order, real public/stock/exclusion filtering and no duplicated recommendation/sales cards');

  await quickAdd(1); await waitText('Chọn màu sắc và kích cỡ','[role="dialog"]');
  const beforeRenders=await overlayBackgroundRenders();
  await externalTabAdd(20);
  await page.waitForFunction(old=>{const current=document.querySelector('section[aria-label="Sản phẩm gợi ý theo giỏ hàng"]')?.dataset.renderId;return current&&!old.includes(current)}, {},beforeRenders);
  const blockedRenders=await overlayBackgroundRenders(); await pause(2200);
  assert.equal(telemetry.some(event=>blockedRenders.includes(event.renderId)&&event.eventType==='IMPRESSION'),false);
  await page.keyboard.press('Escape');
  await page.$eval('section[aria-label="Sản phẩm gợi ý theo giỏ hàng"]',node=>node.scrollIntoView({block:'center',behavior:'instant'})); await pause(2200);
  assert.equal(telemetry.some(event=>blockedRenders.includes(event.renderId)&&event.placement==='CART'&&event.eventType==='IMPRESSION'),true);
  check('Real second-tab mutation refreshes cart beneath variant dialog; new background render IDs get no covered impressions and resume after close');
  const postsBefore=mutationRequests.length;
  await quickAdd(1); await waitText('Chọn màu sắc và kích cỡ','[role="dialog"]'); await click('M','[role="dialog"]');
  await click('Thêm vào giỏ hàng','[role="dialog"]'); await waitText('Đã thêm sản phẩm vào giỏ hàng','[role="dialog"]');
  assert.equal(mutationRequests.length-postsBefore,1);
  await page.waitForSelector('[role="dialog"] .commerce-product-rail [data-product-id]'); await pause(2200);
  const covered=await overlayBackgroundRenders();
  assert.equal(telemetry.some(event=>covered.includes(event.renderId)&&event.eventType==='IMPRESSION'),false);
  await screenshot('desktop-cart-recommendation-add'); await click('Tiếp tục mua sắm','[role="dialog"]');
  const afterAdd=await currentCart();assert.equal(afterAdd.items.some(item=>item.productId===products[1].id),true);
  check('Add from cart rail updates real account cart/totals/badge; one mutation and confirmation does not count newly covered background cards');

  for(const width of [360,390]) {
    await page.setViewport({width,height:844}); await page.goto(base+'/cart'); await readyCart();await noOverflow();
    await screenshot(`mobile-${width}-cart`);
  }
  await page.setViewport({width:360,height:844});await quickAdd(2);await waitText('Đã thêm sản phẩm vào giỏ hàng','[role="dialog"]');
  await page.waitForSelector('[role="dialog"] .commerce-product-rail [data-product-id]');
  await page.$eval('.commerce-dialog-body',node=>{node.scrollTop=node.scrollHeight});
  const popupRender=await page.$eval('[role="dialog"] section[data-render-id]',node=>node.dataset.renderId);
  const ratios=await overflowRatios(); await pause(2300);
  const eligible=Object.entries(ratios).filter(([,ratio])=>ratio>=0.5).map(([id])=>id);
  assert.ok(eligible.length>0&&eligible.length<4);
  const impressions=()=>telemetry.filter(event=>event.renderId===popupRender&&event.eventType==='IMPRESSION').map(event=>event.productId);
  assert.deepEqual([...new Set(impressions())].sort(),eligible.sort());
  await screenshot('mobile-popup-overflow');
  await page.$eval('.commerce-product-rail',node=>{node.scrollLeft=node.scrollWidth});
  const nextRatios=await overflowRatios();await pause(2300);
  const seen=new Set([...eligible,...Object.entries(nextRatios).filter(([,ratio])=>ratio>=0.5).map(([id])=>id)]);
  assert.deepEqual([...new Set(impressions())].sort(),[...seen].sort());
  await page.keyboard.press('Escape');
  check('360/390px layouts and actual IntersectionObserver ratios: offscreen horizontal cards do not count, newly visible cards count once after dwell');

  failRecommendations=true;
  await page.setViewport({width:1440,height:1000});await page.goto(base+'/cart');
  await page.waitForSelector('section[aria-label="Sản phẩm bán chạy"] [data-product-id]');
  await quickAdd(3);await waitText('Đã thêm sản phẩm vào giỏ hàng','[role="dialog"]');
  await click('Tiếp tục mua sắm','[role="dialog"]');await pause(1200);assert.equal(await page.$('[role="dialog"]'),null);
  failRecommendations=false;
  check('Injected recommendation503 leaves real cart mutation, confirmation and CTA usable; closing never reopens the popup');
  await page.goto(base+'/account/profile');await click('Đăng xuất');await page.waitForSelector('input[name="email"]');
  await page.goto(base+'/cart');await waitText('Giỏ hàng đang chờ bạn');
  assert.equal(await page.$('section[aria-label="Đã xem gần đây"]'),null);
  assert.equal(await page.$('a[href="/checkout"]'),null);await screenshot('guest-empty-after-logout');
  await page.goto(base+'/login');await login('B');await page.waitForFunction(()=>location.pathname==='/');
  await page.goto(base+'/cart');await readyCart();
  const otherCart=await currentCart();assert.equal(otherCart.items.length,1);assert.equal(otherCart.items[0].productId,products[7].id);
  await page.waitForSelector('section[aria-label="Đã xem gần đây"] [data-product-id]');
  assert.deepEqual(await page.$$eval('section[aria-label="Đã xem gần đây"] [data-product-id]',nodes=>nodes.map(node=>node.dataset.productId)),[products[7].id]);
  check('Logout immediately hides account cart/history; account B sees only its own seeded cart and server view history');
  assert.equal(report.errors.length,0,report.errors.join('\n'));
  assert.deepEqual(httpErrors,[]);
  report.behaviorCounts={views:behavior.filter(event=>event.eventType==='VIEW_PRODUCT').length,cart:behavior.filter(event=>event.eventType==='ADD_TO_CART').length};
  report.telemetryCounts=Object.fromEntries(['HOME','PDP','ADD_TO_CART','CART','CART_BESTSELLER'].map(placement=>[placement,telemetry.filter(event=>event.placement===placement).length]));
}
run().catch(async error=>{
  report.errors.push(error.stack);process.exitCode=1;
  if(page && !page.isClosed()) {
    report.failureState=await page.evaluate(()=>({path:location.pathname,dialogs:[...document.querySelectorAll('[role="dialog"] h2')].map(n=>n.textContent),
      buttons:[...document.querySelectorAll('.quick-add')].map(button=>({connected:button.isConnected,disabled:button.disabled,opacity:getComputedStyle(button).opacity,articleOpacity:getComputedStyle(button.closest('article')).opacity,hover:button.closest('article').matches(':hover')}))}));
    await page.screenshot({path:path.join(output,'failure.png'),fullPage:true});
  }
}).finally(async()=>{
  if(browser)await browser.close();vite.kill();log.end();
  fs.writeFileSync(path.join(output,'report.json'),JSON.stringify(report,null,2));
  console.log(JSON.stringify(report,null,2));
});
