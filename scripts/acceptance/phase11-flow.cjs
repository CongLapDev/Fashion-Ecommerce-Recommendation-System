// One customer/order across return, account security, finance and signed telemetry.
// Fixtures only create accounts/catalog; checkout, delivery and every tested action use real APIs/UI.
module.exports = async function flow(c) {
  const { fs, path, out, runId, sql, account, randomUUID, assert, service, root, apiBase, webBase,
    password, waitFor, request, mutate, click, contains, test, report, openBrowser } = c;
  const admin=await account('qa-phase11-admin','ROLE_ADMIN'), customer=await account('qa-phase11-customer','ROLE_CUSTOMER');
  const category=randomUUID(),brand=randomUUID(),coupon=randomUUID(),products=[],variants=[];
  await sql("INSERT INTO categories(id,name,slug) VALUES ($1,'Áo nghiệm thu','phase11-shirts')",[category]);
  await sql("INSERT INTO brands(id,name,slug) VALUES ($1,'HCL QA','phase11-brand')",[brand]);
  const image='data:image/svg+xml;base64,'+Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="300" height="400"><rect width="300" height="400" fill="#e7eee3"/><path d="M75 70h150v260H75z" fill="#3f5a3c"/></svg>').toString('base64');
  for(let i=0;i<14;i++) {
    const id=randomUUID(),variant=randomUUID();products.push(id);variants.push(variant);
    await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status,total_sold) VALUES ($1,$2,$3,$4,$5,100000,'ACTIVE',$6)",[id,category,brand,`Áo QA ${i+1}`,`phase11-shirt-${i+1}`,14-i]);
    await sql("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES ($1,$2,$3,100000,'M','Green')",[variant,id,`PH11-${i+1}`]);
    await sql('UPDATE inventory SET quantity=100 WHERE variant_id=$1',[variant]);
    await sql('INSERT INTO product_images(product_id,image_url,is_primary,sort_order) VALUES ($1,$2,true,0)',[id,image]);
  }
  await sql("INSERT INTO coupons(id,code,type,value,used_count,starts_at,expires_at,is_active) VALUES ($1,'PHASE11QA','PERCENTAGE',10,0,now()-interval '1 day',now()+interval '30 days',true)",[coupon]);
  service(process.execPath,[path.join(root,'frontend/node_modules/vite/bin/vite.js'),'--host','localhost','--port','45187','--strictPort'],{cwd:path.join(root,'frontend'),env:{...process.env,VITE_API_URL:apiBase,VITE_GOOGLE_CLIENT_ID:''}},'live-vite.log');
  await waitFor(async()=>(await fetch(webBase)).ok,'Vite');
  const browser=await openBrowser();report.chromeVersion=await browser.version();
  async function login(person) {
    const context=await browser.createBrowserContext(), page=await context.newPage();
    page.setDefaultTimeout(25000);await page.setViewport({width:1440,height:1050});
    page.on('pageerror',e=>report.browserErrors.push(e.message));
    await page.goto(webBase+'/login',{waitUntil:'networkidle0'});
    await page.type('input[name=email]',person.email);await page.type('input[name=password]',password);await click(page,'Đăng nhập');
    await page.waitForFunction(()=>!!sessionStorage.getItem('accessToken'));
    return {context,page,token:await page.evaluate(()=>sessionStorage.getItem('accessToken'))};
  }
  let cp=await login(customer);const ap=await login(admin);
  const shot=async(page,name)=>{await page.screenshot({path:path.join(out,name+'.png'),fullPage:true});(report.screenshots??=[]).push(name+'.png')};
  const address=await mutate(cp.token,'/v1/users/me/addresses','POST',{fullName:'QA Receiver',phone:'0900000000',province:'HCM',district:'Q1',street:'QA Street',defaultAddress:true},201);
  for(let i=0;i<2;i++)await mutate(cp.token,'/v1/cart/items','POST',{variantId:variants[i],quantity:i===0?2:1},201);
  const order=await mutate(cp.token,'/v1/orders/checkout','POST',{addressId:address.id,paymentMethod:'COD',shippingMethod:'STANDARD',couponCode:'PHASE11QA'},201);
  for(const status of ['CONFIRMED','PROCESSING','SHIPPED','DELIVERED'])await mutate(ap.token,`/v1/admin/orders/${order.id}/status`,'PATCH',{status});
  // Other queued orders establish oldest-first ordering and exclusion of ZaloPay PENDING.
  for(const [code,method,age] of [['QA-COD-OLDEST','COD',10],['QA-COD-NEWEST','COD',0],['QA-ZALOPAY-PENDING','ZALOPAY',20]])
    await sql(`INSERT INTO orders(order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,total_amount,status,payment_status,payment_method,ordered_at)
      VALUES ($1,$2,'QA Receiver','0900000000','HCM','Q1','QA Street',100000,100000,'PENDING','PENDING',$3,now()-($4*interval '1 day'))`,[code,customer.id,method,age]);
  const before=await request(ap.token,'/v1/admin/dashboard/overview?range=today');
  assert.equal(before.current.deliveredRevenue,270000);assert.equal(before.current.returnDeduction,0);
  const stock=()=>sql('SELECT variant_id,quantity,reserved_quantity FROM inventory WHERE variant_id=ANY($1::uuid[]) ORDER BY variant_id',[variants.slice(0,2)]);
  report.returnBefore={inventory:await stock(),coupon:(await sql('SELECT used_count,expires_at FROM coupons WHERE id=$1',[coupon]))[0],finance:before.current};
  let ret;
  await test('11B customer requests whole-order return, Admin badge/list/detail show same order',async()=>{
    const pending=(await request(ap.token,'/v1/admin/returns/pending-count')).count;
    await cp.page.goto(`${webBase}/account/orders/${order.id}`,{waitUntil:'networkidle0'});await contains(cp.page,'Yêu cầu hoàn hàng');
    await shot(cp.page,'01-customer-delivered-paid');await click(cp.page,'Yêu cầu hoàn hàng');
    await cp.page.type('[role=dialog] textarea','Không vừa kích thước, yêu cầu trả toàn bộ đơn');await click(cp.page,'Gửi yêu cầu');await contains(cp.page,'Chờ Admin liên hệ & xử lý');
    await shot(cp.page,'02-customer-return-requested');ret=await request(cp.token,`/v1/orders/${order.id}/return-request`);
    assert.equal(ret.status,'REQUESTED');
    await ap.page.goto(webBase+'/admin/returns',{waitUntil:'networkidle0'});await contains(ap.page,order.orderNumber);
    await ap.page.waitForSelector(`[aria-label="${pending+1} yêu cầu chờ xử lý"]`);await shot(ap.page,'03-admin-return-inbox');
    report.badge={before:pending,requested:pending+1};
    await ap.page.goto(`${webBase}/admin/returns/${ret.id}`,{waitUntil:'networkidle0'});await contains(ap.page,customer.email);await shot(ap.page,'04-admin-return-detail');
  });
  await test('11B UI approval atomically restocks consumed items, restores coupon once and preserves PAID',async()=>{
    await click(ap.page,'Chấp nhận hoàn hàng');await contains(ap.page,'Xác nhận đã nhận đủ hàng');
    await ap.page.type('[role=dialog] textarea','Đã nhận đủ hàng và kiểm tra đạt yêu cầu nhập kho');await click(ap.page,'Xác nhận chấp nhận hoàn');await contains(ap.page,'Đã chấp nhận hoàn hàng');
    await shot(ap.page,'05-admin-approved');
    const after={order:(await sql('SELECT status,payment_status FROM orders WHERE id=$1',[order.id]))[0],request:(await sql('SELECT id,status,version FROM order_returns WHERE id=$1',[ret.id]))[0],inventory:await stock(),coupon:(await sql('SELECT used_count,expires_at FROM coupons WHERE id=$1',[coupon]))[0],inventoryReceipts:await sql('SELECT return_id,items_fingerprint FROM inventory_return_receipts WHERE return_id=$1',[ret.id]),couponReceipts:await sql('SELECT return_id,order_id,coupon_id FROM coupon_return_receipts WHERE return_id=$1',[ret.id])};
    assert.deepEqual(after.order,{status:'RETURNED',payment_status:'PAID'});assert.equal(after.request.status,'APPROVED');assert.equal(Number(after.request.version),1);
    for(const row of after.inventory){const prev=report.returnBefore.inventory.find(x=>x.variant_id===row.variant_id);assert.equal(row.quantity,prev.quantity+(row.variant_id===variants[0]?2:1));assert.equal(row.reserved_quantity,prev.reserved_quantity)}
    assert.equal(after.coupon.used_count,report.returnBefore.coupon.used_count-1);assert.equal(after.coupon.expires_at.toISOString(),report.returnBefore.coupon.expires_at.toISOString());
    assert.equal(after.inventoryReceipts.length,1);assert.equal(after.couponReceipts.length,1);assert.equal(after.couponReceipts[0].order_id,order.id);
    report.returnAfter=after;
    await cp.page.reload({waitUntil:'networkidle0'});await contains(cp.page,'Đã chấp nhận hoàn hàng');assert.ok(!(await cp.page.evaluate(()=>document.body.innerText)).includes('Đã hoàn tiền'));
    assert.equal((await request(cp.token,`/v1/orders/${order.id}/return-request`)).status,'APPROVED');await shot(cp.page,'06-customer-approved-paid');
    assert.equal((await request(ap.token,'/v1/admin/returns/pending-count')).count,report.badge.before);
  });
  await test('11C users UI search/recent orders, ban/unban reject the same old JWT; new UI login succeeds',async()=>{
    await ap.page.goto(webBase+'/admin/users?search=qa-phase11-customer',{waitUntil:'networkidle0'});await contains(ap.page,customer.email);await shot(ap.page,'07-admin-users-search');
    await ap.page.goto(`${webBase}/admin/users/${customer.id}`,{waitUntil:'networkidle0'});await contains(ap.page,order.orderNumber);await contains(ap.page,'Hồ sơ gợi ý (Tầng 1)');
    const old=cp.token;await click(ap.page,'Khóa tài khoản');await ap.page.type('[role=dialog] textarea','Nghiệm thu: khóa và thu hồi phiên đăng nhập');await click(ap.page,'Xác nhận');await contains(ap.page,'Đã khóa tài khoản và thu hồi');
    await request(old,'/v1/users/me',401);assert.equal((await sql('SELECT count(*)::int n FROM refresh_tokens WHERE user_id=$1',[customer.id]))[0].n,0);await shot(ap.page,'08-admin-user-banned');
    await click(ap.page,'Mở khóa tài khoản');await ap.page.type('[role=dialog] textarea','Nghiệm thu: mở khóa, yêu cầu đăng nhập mới');await click(ap.page,'Xác nhận');await contains(ap.page,'Người dùng cần đăng nhập lại');await request(old,'/v1/users/me',401);
    await cp.context.close();cp=await login(customer);await request(cp.token,'/v1/users/me');
    report.security={oldTokenAfterBan:401,oldTokenAfterUnban:401,newUiLogin:200,...(await sql('SELECT status,security_version FROM users WHERE id=$1',[customer.id]))[0]};
    await shot(ap.page,'09-admin-user-restored');
  });
  await test('11C real recompute button updates persisted timestamp and candidate count from real purchase behavior',async()=>{
    const prev=(await request(ap.token,`/v1/admin/users/${customer.id}`)).recommendation;
    await click(ap.page,'Tính lại gợi ý');
    await waitFor(async()=>{const d=await request(ap.token,`/v1/admin/users/${customer.id}`);return !!d.recommendation.lastComputedAt&&d.recommendation.lastComputedAt!==prev.lastComputedAt},'recompute persisted');
    const detail=await request(ap.token,`/v1/admin/users/${customer.id}`);assert.ok(detail.recommendation.candidateCount>0,'Real checkout PURCHASE should generate candidates');
    await contains(ap.page,String(detail.recommendation.candidateCount));report.recompute=detail.recommendation;
    report.behaviorEvents=await sql('SELECT event_type,count(*)::int n FROM user_events WHERE user_id=$1 GROUP BY event_type',[customer.id]);await shot(ap.page,'10-admin-recomputed');
  });
  await test('11D same approved order keeps SALE, adds RETURN at decision time; real CSV matches displayed asOf',async()=>{
    const after=await request(ap.token,'/v1/admin/dashboard/overview?range=today');
    assert.equal(after.current.deliveredRevenue,before.current.deliveredRevenue);assert.equal(after.current.returnDeduction,270000);assert.equal(after.current.adjustedRevenue,0);report.finance={before:before.current,after:after.current};
    report.financialEvents=await sql('SELECT kind,amount,event_at FROM order_reporting_events WHERE order_id=$1 ORDER BY kind',[order.id]);assert.equal(report.financialEvents.length,2);
    const ops=await request(ap.token,'/v1/admin/dashboard/operations');assert.equal(ops.codPending.count,2);assert.equal(ops.codPending.oldest[0].orderNumber,'QA-COD-OLDEST');assert.ok(ops.codPending.oldest.every(x=>x.paymentMethod==='COD'));report.operations=ops;
    const downloads=path.join(out,`downloads-${runId}`);fs.mkdirSync(downloads,{recursive:true});await ap.context.setDownloadBehavior({policy:'allow',downloadPath:downloads});
    await ap.page.goto(webBase+'/admin',{waitUntil:'networkidle0'});await contains(ap.page,'QA-COD-OLDEST');
    const overviewResponse=ap.page.waitForResponse(r=>r.url().includes('/dashboard/overview?')&&r.request().method()==='GET');await click(ap.page,'Hôm nay');
    const shown=(await(await overviewResponse).json()).data;
    await ap.page.waitForFunction(()=>[...document.querySelectorAll('button')].some(b=>b.textContent==='Xuất CSV'&&!b.disabled));
    const uiKpis=await ap.page.$$eval('article',els=>Object.fromEntries(els.filter(e=>e.querySelector('h2')&&e.querySelector('p')).map(e=>[e.querySelector('h2').childNodes[0].textContent.trim(),e.querySelector('p').textContent])));
    assert.ok(uiKpis['Doanh thu bán hàng'].includes('270.000'));assert.ok(uiKpis['Điều chỉnh hàng trả'].includes('270.000'));assert.match(uiKpis['Doanh thu sau điều chỉnh'],/^0/);
    const exported=ap.page.waitForResponse(r=>r.url().includes('/dashboard/export?')&&r.request().method()==='GET');await click(ap.page,'Xuất CSV');const response=await exported;assert.equal(response.status(),200);
    assert.equal(new URL(response.url()).searchParams.get('asOf'),shown.window.asOf);
    await waitFor(()=>fs.readdirSync(downloads).some(x=>x.endsWith('.csv')),'download');const bytes=fs.readFileSync(path.join(downloads,fs.readdirSync(downloads).find(x=>x.endsWith('.csv')))),csv=bytes.toString('utf8');
    assert.equal(bytes.subarray(0,3).toString('hex'),'efbbbf');assert.ok(csv.includes('Báo cáo kinh doanh'));assert.ok(csv.includes(shown.window.asOf));
    for(const [label,key] of [['Doanh thu giao hàng','deliveredRevenue'],['Điều chỉnh hàng trả','returnDeduction'],['Doanh thu sau điều chỉnh','adjustedRevenue']])assert.match(csv,new RegExp('"'+label+'",'+shown.current[key]+'(?:\\.00)?\\r?\\n'));
    report.csv={bom:'efbbbf',downloaded:true,utf8Vietnamese:true,displayedWindow:shown.window,uiKpis,allThreeFinancialKpisMatch:true};await shot(ap.page,'11-dashboard-csv-reconciled');
  });
  let home,pdp;
  cp.page.on('response',async r=>{if(r.request().method()!=='GET'||!r.url().startsWith(apiBase+'/v1/recommendations'))return;try{const d=(await r.json()).data;if(d?.renderId){if(d.placement==='HOME')home=d;else pdp=d}}catch{}});
  await test('11E real Home/PDP loaded-card dwell and fast navigation persist server-validated signed telemetry',async()=>{
    await cp.page.goto(webBase+'/',{waitUntil:'networkidle0'});await cp.page.waitForSelector('[data-recommendation-source] img.product-img--primary');
    await cp.page.$eval('[data-recommendation-source]',e=>e.scrollIntoView({block:'start'}));
    await waitFor(async()=>home&&(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='IMPRESSION'",[home.renderId]))[0].n>0,'Home dwell');await shot(cp.page,'12-home-viewport');
    assert.ok(home.recommendations.every(i=>!!i.telemetryToken));
    const old=home.renderId;await cp.page.goto(webBase+'/?fast='+runId,{waitUntil:'domcontentloaded'});await cp.page.waitForSelector('[data-recommendation-source] a[href^="/products/"]');await waitFor(()=>home?.renderId!==old,'new render');const fastRender=home.renderId;
    await cp.page.$eval('[data-recommendation-source]',e=>e.scrollIntoView({block:'start'}));await cp.page.click('[data-recommendation-source] a[href^="/products/"]');
    await waitFor(async()=>(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='CLICK' AND is_implicit=true",[fastRender]))[0].n===1,'fast-click implicit');
    await cp.page.waitForSelector('[data-recommendation-source] img.product-img--primary');await cp.page.$eval('[data-recommendation-source]',e=>e.scrollIntoView({block:'start'}));
    await waitFor(async()=>pdp&&(await sql("SELECT count(*)::int n FROM recommendation_telemetry WHERE render_id=$1 AND event_type='IMPRESSION'",[pdp.renderId]))[0].n>0,'PDP dwell');await shot(cp.page,'13-pdp-viewport');
    report.telemetry={signedResponse:true,homeRender:old,fastRender,pdpRender:pdp.renderId,implicitClick:true,byPlacement:await sql('SELECT placement,event_type,count(*)::int n FROM recommendation_telemetry GROUP BY placement,event_type ORDER BY placement,event_type')};
    // Close the customer tab to finish best-effort batches before taking an analytics snapshot.
    await cp.context.close();
  });
  await test('11E Admin UI totals, placement chart and top products reconcile with same customer exposure cohort',async()=>{
    let shown;ap.page.on('response',async r=>{if(r.request().method()==='GET'&&r.url().includes('/recommendation-metrics/overview'))try{shown=(await r.json()).data}catch{}});
    await ap.page.goto(webBase+'/admin/recommendations',{waitUntil:'networkidle0'});await contains(ap.page,'Tổng Impression');await waitFor(()=>!!shown,'metrics');
    await ap.page.$eval('input[type=number]',e=>{Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(e,'1');e.dispatchEvent(new Event('input',{bubbles:true}))});await click(ap.page,'Áp dụng');await contains(ap.page,'Áo QA');
    const dbCounts=(await sql("SELECT count(*)::int impressions,count(*) FILTER(WHERE EXISTS(SELECT 1 FROM recommendation_telemetry c WHERE c.impression_id=i.id AND c.event_type='CLICK' AND c.occurred_at<=$1))::int clicks FROM recommendation_telemetry i WHERE i.event_type='IMPRESSION' AND i.provenance='LIVE' AND i.occurred_at<=$1",[shown.window.asOf]))[0];
    assert.equal(shown.counts.impressions,dbCounts.impressions);assert.equal(shown.counts.clickedImpressions,dbCounts.clicks);assert.equal(shown.counts.ctr,Math.round(dbCounts.clicks/dbCounts.impressions*10000)/100);
    const cards=await ap.page.$$eval('article',es=>Object.fromEntries(es.map(e=>[e.querySelector('h2')?.textContent,e.querySelector('p')?.textContent])));assert.equal(cards['Tổng Impression'],String(dbCounts.impressions));assert.equal(cards['Clicked Impression'],String(dbCounts.clicks));
    const q=`range=custom&from=${shown.window.from}&to=${shown.window.to}&asOf=${encodeURIComponent(shown.window.asOf)}`;
    const series=await request(ap.token,'/v1/admin/recommendation-metrics/series?'+q),top=await request(ap.token,'/v1/admin/recommendation-metrics/products?'+q+'&minImpressions=1');
    assert.equal(series.placements.reduce((n,x)=>n+x.impressions,0),dbCounts.impressions);assert.equal(top.reduce((n,x)=>n+x.impressions,0),dbCounts.impressions);assert.ok(series.placements.some(x=>x.label==='HOME'));assert.ok(series.placements.some(x=>x.label==='PDP'));
    const invalid=(await sql("SELECT count(*)::int n FROM recommendation_telemetry c LEFT JOIN recommendation_telemetry i ON i.id=c.impression_id WHERE c.event_type='CLICK' AND (i.id IS NULL OR i.event_type<>'IMPRESSION')"))[0].n;assert.equal(invalid,0);
    report.metrics={overview:shown,dbCounts,cards,placements:series.placements,top,invalidClickParents:invalid};
    assert.equal((await sql("SELECT count(*)::int n FROM user_events WHERE event_type IN ('IMPRESSION','CLICK')"))[0].n,0);
    await shot(ap.page,'14-admin-recommendation-metrics');await ap.page.setViewport({width:390,height:844});assert.ok(await ap.page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await shot(ap.page,'15-admin-metrics-mobile');
  });
};
