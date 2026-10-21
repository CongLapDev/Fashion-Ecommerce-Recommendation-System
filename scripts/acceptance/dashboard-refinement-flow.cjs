// Reuse the continuous Phase 11 flow, then inspect charts with varied isolated data and real stock links.
module.exports=async function(c){
  let browser;
  await require('./phase11-flow.cjs')({...c,openBrowser:async()=>{browser=await c.openBrowser();return browser}});
  const {sql,randomUUID,report,test,assert,webBase,apiBase,request,waitFor,click,contains,path,out}=c;
  const page=(await browser.pages()).find(p=>p.url().includes('/admin/recommendations'));
  await page.bringToFront();
  await page.setViewport({width:1440,height:1050});
  const token=await page.evaluate(()=>sessionStorage.getItem('accessToken'));
  const customer=(await sql("SELECT id FROM users WHERE username='qa-phase11-customer'"))[0].id;
  const admin=(await sql("SELECT id FROM users WHERE username='qa-phase11-admin'"))[0].id;
  const product=(await sql('SELECT id,category_id FROM products ORDER BY slug LIMIT 1'))[0];
  const variants=await sql('SELECT id,product_id FROM product_variants ORDER BY sku');
  const today=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Ho_Chi_Minh',year:'numeric',month:'2-digit',day:'2-digit'}).format(new Date());
  const dayAt=n=>new Date(Date.parse(today+'T05:00:00Z')-n*86400000);
  async function sale(code,at,amount,method='COD'){
    const id=randomUUID();
    await sql(`INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,discount_amount,shipping_fee,total_amount,status,payment_status,payment_method,ordered_at,paid_at)
      VALUES ($1,$2,$3,'QA Receiver','0900000000','HCM','Q1','QA Street',$4::numeric,0,30000,$4::numeric+30000,'DELIVERED','PAID',$5,$6,$6)`,[id,code,customer,amount,method,at]);
    await sql("INSERT INTO order_status_history(order_id,status,created_at) VALUES ($1,'DELIVERED',$2)",[id,at]);
    await sql(`INSERT INTO order_items(order_id,product_id,variant_id,product_name_snapshot,variant_sku_snapshot,unit_price_snapshot,quantity,subtotal,category_id_snapshot,category_name_snapshot,net_amount_snapshot)
      VALUES ($1,$2,$3,'Áo QA','PH11-CHART',$4,1,$4,$5,'Áo nghiệm thu',$4)`,[id,product.id,variants[0].id,amount,product.category_id]);
    return id;
  }
  for(let n=1;n<=29;n++){
    for(let k=0;k<(n%5)+1;k++)await sale(`QA-CHART-${n}-${k}`,dayAt(n),120000+((n*7)%17)*80000+k*30000,k%2===0?'COD':'ZALOPAY');
    for(let k=0;k<n%7;k++)await sql("INSERT INTO users(email,username,password_hash,full_name,status,created_at) VALUES ($1,$2,'!disabled','QA Growth','INACTIVE',$3)",[`qa-growth-${n}-${k}@acceptance.example`,`qa-growth-${n}-${k}`,dayAt(n)]);
  }
  const old=await sale('QA-CHART-OLD-RETURN',dayAt(12),12000000);
  await sql("UPDATE orders SET status='RETURNED' WHERE id=$1",[old]);
  await sql("INSERT INTO order_returns(order_id,user_id,status,reason,requested_at,decided_at,decided_by,version) VALUES ($1,$2,'APPROVED','QA chart fixture',$3,$4,$5,1)",[old,customer,dayAt(11),dayAt(9),admin]);
  await sql('UPDATE inventory SET quantity=10,reserved_quantity=7,reorder_threshold=5 WHERE variant_id=$1',[variants[0].id]);
  await sql('UPDATE inventory SET quantity=5,reserved_quantity=5,reorder_threshold=5 WHERE variant_id=$1',[variants[1].id]);
  await sql('UPDATE inventory SET quantity=1,reorder_threshold=5 WHERE variant_id=$1',[variants[2].id]);
  await sql('UPDATE product_variants SET is_active=false WHERE id=$1',[variants[2].id]);
  await sql('UPDATE inventory SET quantity=0,reorder_threshold=5 WHERE variant_id=$1',[variants[3].id]);
  await sql("UPDATE products SET status='INACTIVE' WHERE id=$1",[variants[3].product_id]);
  const shot=async(name)=>{await page.screenshot({path:path.join(out,name+'.png'),fullPage:true});report.screenshots.push(name+'.png')};
  await test('Dashboard Recharts: real 30-day bars/line, negative values, payment donut, growth and hover tooltip',async()=>{
    const overview=await request(token,'/v1/admin/dashboard/overview?range=30days');
    await page.goto(webBase+'/admin',{waitUntil:'networkidle0'});await contains(page,'Tăng trưởng khách hàng');
    await page.waitForSelector('.recharts-bar-rectangle path');await page.waitForSelector('.recharts-pie-sector');
    assert.ok((await page.$$('.recharts-bar-rectangle path')).length>10);
    const negative=await page.$$eval('.recharts-bar-rectangle path',paths=>paths.some(p=>p.getAttribute('fill')==='#b54835'));assert.ok(negative,'Negative net revenue must be brick red');
    const rect=await page.$('[aria-label^="Biểu đồ cột"]');await rect.evaluate(element=>element.scrollIntoView({block:'center',behavior:'instant'}));
    await page.waitForFunction(()=>{const r=document.querySelector('[aria-label^="Biểu đồ cột"]').getBoundingClientRect();return r.top>=40&&r.bottom<=innerHeight});
    const box=await rect.boundingBox();await page.mouse.move(box.x+box.width*0.6,box.y+box.height*0.45);
    report.hoverDiagnostics=await page.evaluate(({x,y})=>({hidden:document.hidden,point:{x,y},target:document.elementFromPoint(x,y)?.tagName,chartBounds:document.querySelector('[aria-label^="Biểu đồ cột"]')?.getBoundingClientRect().toJSON()}),{x:box.x+box.width*0.6,y:box.y+box.height*0.45});
    await page.waitForFunction(()=>[...document.querySelectorAll('.recharts-tooltip-wrapper')].some(e=>getComputedStyle(e).visibility==='visible'&&e.innerText.includes('Doanh thu sau điều chỉnh')));
    await shot('16-dashboard-charts-desktop');
    const revenuePanel=await rect.evaluateHandle(element=>element.closest('section'));
    await revenuePanel.asElement().screenshot({path:path.join(out,'22-revenue-chart-detail.png')});report.screenshots.push('22-revenue-chart-detail.png');
    const donut=await page.$('[aria-label^="Biểu đồ donut"]'),paymentPanel=await donut.evaluateHandle(element=>element.closest('section'));
    await paymentPanel.asElement().screenshot({path:path.join(out,'23-payment-donut-detail.png')});report.screenshots.push('23-payment-donut-detail.png');
    await page.$eval('[aria-label^="Biểu đồ tăng trưởng"]',e=>e.scrollIntoView({block:'center'}));
    await click(page,'Lũy kế trong kỳ');await page.waitForFunction(()=>document.querySelector('[aria-pressed=true]')&&document.body.innerText.includes('Lũy kế đăng ký mới tính từ đầu kỳ báo cáo'));
    await shot('17-customer-growth-cumulative');
    report.chartRefinement={library:'Recharts',negativeRevenueColored:true,hoverTooltip:true,paymentDonut:true,zeroFilledGrowth:true,cumulativeToggle:true,window:overview.window};
  });
  await test('Real dashboard stock links apply LOW/OUT_OF_STOCK and ACTIVE filters; rows reconcile with counters',async()=>{
    const ops=await request(token,'/v1/admin/dashboard/operations');assert.equal(ops.stock.lowStockSkus,1);assert.equal(ops.stock.outOfStockSkus,1);
    for(const [status,count,name] of [['LOW',ops.stock.lowStockSkus,'18-stock-low-filter'],['OUT_OF_STOCK',ops.stock.outOfStockSkus,'19-stock-out-filter']]){
      await page.goto(webBase+'/admin',{waitUntil:'networkidle0'});
      const response=page.waitForResponse(r=>r.url().includes('/v1/admin/inventory?')&&r.request().method()==='GET');
      await page.click(`a[href="/admin/inventory?stockStatus=${status}&activeOnly=true"]`);
      const r=await response;assert.equal(r.status(),200);const data=(await r.json()).data;assert.equal(data.totalElements,count);
      assert.ok(data.content.every(row=>row.variantActive&&(status==='LOW'?row.availableQuantity>0&&row.availableQuantity<=row.reorderThreshold:row.availableQuantity<=0)));
      await waitFor(()=>page.$('tbody tr'),'filtered rows');assert.equal(await page.$eval('select[aria-label="Trạng thái tồn kho"]',e=>e.value),status);
      await shot(name);
    }
    report.stockLinks={low:ops.stock.lowStockSkus,out:ops.stock.outOfStockSkus,inactiveExcluded:true,rowsMatchCounters:true};
  });
  await test('Charts remain usable on mobile and a single-day zero-net period',async()=>{
    await page.goto(webBase+'/admin',{waitUntil:'networkidle0'});await click(page,'Hôm nay');await contains(page,'Tăng trưởng khách hàng');await page.waitForSelector('.recharts-line-dot');
    await shot('20-dashboard-single-day');await page.setViewport({width:390,height:844});await waitFor(async()=>await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),'no mobile overflow');
    await shot('21-dashboard-mobile');report.chartRefinement.mobileNoOverflow=true;report.chartRefinement.singleDayVisible=true;
  });
};
