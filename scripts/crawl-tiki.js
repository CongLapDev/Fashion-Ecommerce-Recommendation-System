/**
 * Tiki Product Crawler - Lấy sản phẩm thời trang từ Tiki
 * Run: node scripts/crawl-tiki.js
 */
const puppeteer = require('puppeteer-core');
const fs = require('fs');

const CHROME_PATH = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';

async function crawlTiki(keyword, pageLimit = 3) {
  console.log(`\n=== Crawling Tiki: "${keyword}" ===`);
  
  const browser = await puppeteer.launch({
    executablePath: CHROME_PATH,
    headless: true,
    args: ['--no-sandbox', '--disable-setuid-sandbox']
  });

  const page = await browser.newPage();
  await page.setViewport({ width: 1920, height: 1080 });
  
  await page.setRequestInterception(true);
  page.on('request', (request) => {
    if (request.resourceType() === 'image' || request.resourceType() === 'media') {
      request.abort();
    } else {
      request.continue();
    }
  });

  const allProducts = [];
  
  for (let pageNum = 1; pageNum <= pageLimit; pageNum++) {
    console.log(`  Page ${pageNum}...`);
    const url = `https://tiki.vn/search?q=${encodeURIComponent(keyword)}&page=${pageNum}`;
    
    try {
      await page.goto(url, { waitUntil: 'networkidle2', timeout: 30000 });
      await new Promise(r => setTimeout(r, 3000));
      
      const products = await page.evaluate(() => {
        const results = [];
        const containers = document.querySelectorAll('[class*="product"], [class*="Item"], [class*="item"]');
        
        containers.forEach(el => {
          try {
            let name = '';
            let price = 0;
            let thumbnail = '';
            
            const nameEl = el.querySelector('[class*="name"], [class*="title"], p, span');
            if (nameEl) name = nameEl.textContent.trim();
            
            const priceEl = el.querySelector('[class*="price"]');
            if (priceEl) {
              const priceText = priceEl.textContent.replace(/[^\d]/g, '');
              price = parseInt(priceText) || 0;
            }
            
            const imgEl = el.querySelector('img');
            if (imgEl) thumbnail = imgEl.src || imgEl.getAttribute('data-src') || '';
            
            if (name && name.length > 5 && price > 0) {
              results.push({ name, price, thumbnail });
            }
          } catch (e) {}
        });
        
        return results;
      });
      
      console.log(`  Found ${products.length} products`);
      
      const validProducts = products.filter(p => 
        p.name.length > 10 && p.price > 10000 && p.price < 100000000
      );
      
      allProducts.push(...validProducts);
      await new Promise(r => setTimeout(r, 2000));
      
    } catch (error) {
      console.log(`  Error: ${error.message}`);
    }
  }
  
  await browser.close();
  
  const unique = allProducts.filter((p, i, arr) => 
    arr.findIndex(x => x.name === p.name) === i
  );
  
  return unique;
}

async function main() {
  const keywords = ['áo thun nam', 'áo polo nam', 'quần jeans nam'];
  
  let allProducts = [];
  
  for (const keyword of keywords.slice(0, 1)) {
    const products = await crawlTiki(keyword, 2);
    allProducts.push(...products);
    await new Promise(r => setTimeout(r, 3000));
  }
  
  console.log(`\n=== RESULTS ===`);
  console.log(`Total: ${allProducts.length}`);
  
  if (allProducts.length > 0) {
    allProducts.slice(0, 3).forEach((p, i) => {
      console.log(`\n${i+1}. ${p.name}`);
      console.log(`   Price: ${p.price.toLocaleString()}đ`);
    });
    
    fs.writeFileSync('scripts/crawled_products.json', JSON.stringify(allProducts, null, 2));
    console.log(`\nSaved to: scripts/crawled_products.json`);
  }
}

main().catch(console.error);
