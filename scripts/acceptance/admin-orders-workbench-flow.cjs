// Every order action uses the actual APIs/UI. SQL seeds only isolated accounts/catalog and an unpaid gateway fixture.
module.exports=async function(c){
 const {fs,path,out,runId,sql,account,randomUUID,assert,service,root,apiBase,webBase,password,waitFor,request,mutate,click,contains,test,report,openBrowser}=c;
 const admin=await account('qa-workbench-admin','ROLE_ADMIN'),customer=await account('qa-workbench-customer','ROLE_CUSTOMER');
 const category=randomUUID(),brand=randomUUID(),product=randomUUID(),variant=randomUUID();
 await sql("INSERT INTO categories(id,name,slug) VALUES ($1,'Áo nghiệm thu','orders-qa')",[category]);
 await sql("INSERT INTO brands(id,name,slug) VALUES ($1,'HCL QA','orders-qa')",[brand]);
 await sql("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES ($1,$2,$3,'Áo nghiệm thu workbench','orders-qa',100000,'ACTIVE')",[product,category,brand]);
 await sql("INSERT INTO product_variants(id,product_id,sku,price,size,color) VALUES ($1,$2,'ORDERS-QA-M',100000,'M','Xanh')",[variant,product]);
 await sql('UPDATE inventory SET quantity=100 WHERE variant_id=$1',[variant]);
 service(process.execPath,[path.join(root,'frontend/node_modules/vite/bin/vite.js'),'--host','localhost','--port','45197','--strictPort'],{cwd:path.join(root,'frontend'),env:{...process.env,VITE_API_URL:apiBase,VITE_GOOGLE_CLIENT_ID:''}},'live-vite.log');
 await waitFor(async()=>(await fetch(webBase)).ok,'Vite');
 const browser=await openBrowser();report.chromeVersion=await browser.version();
 async function login(person){
  const context=await browser.createBrowserContext(),page=await context.newPage();page.setDefaultTimeout(45000);await page.setViewport({width:1440,height:1050});
  page.on('pageerror',e=>report.browserErrors.push(e.message));
  await page.goto(webBase+'/login',{waitUntil:'networkidle0'});await page.type('input[name=email]',person.email);await page.type('input[name=password]',password);await click(page,'Đăng nhập');
  await page.waitForFunction(()=>!!sessionStorage.getItem('accessToken'));return {page,token:await page.evaluate(()=>sessionStorage.getItem('accessToken'))};
 }
 const cp=await login(customer),ap=await login(admin),page=ap.page;
 const address=await mutate(cp.token,'/v1/users/me/addresses','POST',{fullName:'Khách nghiệm thu',phone:'0900000000',province:'HCM',district:'Q1',street:'Địa chỉ nghiệm thu',defaultAddress:true},201);
 async function checkout(){await mutate(cp.token,'/v1/cart/items','POST',{variantId:variant,quantity:2},201);return mutate(cp.token,'/v1/orders/checkout','POST',{addressId:address.id,paymentMethod:'COD',shippingMethod:'STANDARD'},201)}
 const first=await checkout();
 const online=randomUUID();
 await sql("INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,total_amount,payment_method,ordered_at) VALUES ($1,'QA-UNPAID-ZALO',$2,'Khách QA','0900000000','HCM','Q1','Địa chỉ QA',100000,100000,'ZALOPAY',now()-interval '1 hour')",[online,customer.id]);
 async function shot(name){await page.screenshot({path:path.join(out,name+'.png'),fullPage:true});(report.screenshots??=[]).push(name+'.png')}
 const rowSelector=id=>`tr[data-order-id="${id}"]`;
 await test('COD oldest-first queue, recipient/unit information and quick confirmation without opening detail',async()=>{
  await page.goto(webBase+'/admin/orders',{waitUntil:'networkidle0'});await contains(page,first.orderNumber);
  assert.equal(await page.$eval('[aria-label="Sắp xếp đơn hàng"]',e=>e.value),'oldest');
  assert.equal((await page.$$('tbody tr')).length,1);await contains(page,'2 sản phẩm');await shot('01-orders-desktop');
  await click(page,'Xác nhận đơn');await contains(page,`Đã chuyển ${first.orderNumber}`);
  assert.equal((await request(ap.token,`/v1/admin/orders/${first.id}`)).status,'CONFIRMED');assert.equal((await page.$$('[role=dialog]')).length,0);
 });
 await test('Drawer products/contact/history, editable note and prepare action',async()=>{
  await page.click('button[aria-pressed][data-queue="confirmed"]');await page.waitForSelector(rowSelector(first.id));await click(page,'Xem đơn');
  await contains(page,'Lịch sử xử lý');await contains(page,'Áo nghiệm thu workbench');await page.type('[role=dialog] textarea','Đã kiểm tra và chuẩn bị hàng');await shot('02-order-drawer');
  await click(page,'Chuẩn bị hàng');await contains(page,'sang “Đang chuẩn bị”');await page.keyboard.press('Escape');
  assert.equal((await request(ap.token,`/v1/admin/orders/${first.id}`)).status,'PROCESSING');
 });
 await test('Shipping and explicit COD delivery confirmation consume stock once and record PAID',async()=>{
  await page.click('[data-queue="processing"]');await page.waitForSelector(rowSelector(first.id));await click(page,'Bàn giao vận chuyển');await contains(page,'sang “Đang giao”');
  await page.click('[data-queue="shipped"]');await page.waitForSelector(rowSelector(first.id));await click(page,'Xác nhận đã giao');await contains(page,'Khách đã nhận hàng và đã thanh toán đủ tiền COD.');
  assert.equal(await page.$eval('[role=dialog] button[type=submit]',e=>e.disabled),true);await page.click('[role=dialog] input[type=checkbox]');await shot('03-delivery-confirmation');
  await page.click('[role=dialog] button[type=submit]');await contains(page,'sang “Đã giao”');
  const state=await request(ap.token,`/v1/admin/orders/${first.id}`);assert.equal(state.status,'DELIVERED');assert.equal(state.paymentStatus,'PAID');
  const stock=(await sql('SELECT quantity,reserved_quantity FROM inventory WHERE variant_id=$1',[variant]))[0];assert.deepEqual(stock,{quantity:98,reserved_quantity:0});report.delivered={status:state.status,paymentStatus:state.paymentStatus,stock};
 });
 let second;
 await test('Real 30-second polling announces a new customer checkout without replacing rows/search draft',async()=>{
  await page.click('[data-queue="cod"]');await contains(page,'Không có đơn hàng phù hợp');await page.type('input[placeholder="Ví dụ: HCL…"]','Đang soạn tìm kiếm');
  second=await checkout();await contains(page,'Có đơn hàng mới.');assert.equal((await page.$$('tbody tr')).length,0);
  assert.equal(await page.$eval('input[placeholder="Ví dụ: HCL…"]',e=>e.value),'Đang soạn tìm kiếm');await shot('04-new-order-notice');
  await click(page,'Cập nhật danh sách');await contains(page,second.orderNumber);
 });
 await test('Two-admin stale action returns HTTP409 and refreshes the row without replay',async()=>{
  await mutate(ap.token,`/v1/admin/orders/${second.id}/status`,'PATCH',{status:'CONFIRMED',expectedStatus:'PENDING'});
  const response=page.waitForResponse(r=>r.url().endsWith(`/orders/${second.id}/status`)&&r.request().method()==='PATCH');await click(page,'Xác nhận đơn');assert.equal((await response).status(),409);
  await contains(page,'Dữ liệu đã được tải lại');assert.equal((await request(ap.token,`/v1/admin/orders/${second.id}`)).status,'CONFIRMED');report.staleActionHttp=409;
 });
 await test('Cancellation requires reason and releases reservation, unpaid ZaloPay has no confirm button',async()=>{
  const third=await checkout();await click(page,'Làm mới');await contains(page,third.orderNumber);await page.click('tbody summary');await click(page,'Hủy đơn');
  assert.equal(await page.$eval('[role=dialog] button[type=submit]',e=>e.disabled),true);await page.type('[role=dialog] textarea','Khách yêu cầu hủy sau khi liên hệ');await page.click('[role=dialog] button[type=submit]');await contains(page,`Đã chuyển ${third.orderNumber}`);
  assert.equal((await request(ap.token,`/v1/admin/orders/${third.id}`)).status,'CANCELLED');
  const stock=(await sql('SELECT quantity,reserved_quantity FROM inventory WHERE variant_id=$1',[variant]))[0];assert.deepEqual(stock,{quantity:98,reserved_quantity:2});report.afterCancellation=stock;
  await page.click('[data-queue="all"]');await contains(page,'QA-UNPAID-ZALO');assert.equal(await page.$eval(rowSelector(online),e=>[...e.querySelectorAll('button')].some(b=>b.textContent==='Xác nhận đơn')),false);await shot('05-orders-all');
 });
 await test('Mobile drawer fits viewport, no document overflow, keyboard dismissal works',async()=>{
  await page.setViewport({width:390,height:844});await page.click(`${rowSelector(first.id)} td button`);await contains(page,'Lịch sử xử lý');
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);const bounds=await page.$eval('[role=dialog]',e=>({width:e.getBoundingClientRect().width,height:e.getBoundingClientRect().height,top:e.getBoundingClientRect().top,left:e.getBoundingClientRect().left}));assert.ok(bounds.width<=390&&bounds.height<=844&&bounds.top===0&&bounds.left>=0);
  await page.screenshot({path:path.join(out,'06-order-mobile.png'),fullPage:false});report.screenshots.push('06-order-mobile.png');await page.keyboard.press('Escape');assert.equal((await page.$$('[role=dialog]')).length,0);
 });
 report.mockedApi=false;report.gatewayProviderCalls=false;
};
