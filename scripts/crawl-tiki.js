/**
 * Tiki Fashion Product Crawler — dùng JSON API trực tiếp (không Puppeteer).
 * Chạy: node scripts/crawl-tiki.js               (full crawl)
 *       node scripts/crawl-tiki.js --test        (smoke: 1 parent × 3 sản phẩm)
 *
 * Quy trình:
 *   1. Đọc crawl-config.json, với mỗi parent category gọi listing API kèm
 *      aggregations=2 để discover child categories thật (lọc bằng childMatch).
 *   2. Mỗi child: gọi listing API lấy danh sách sản phẩm (page cuộn tới mục tiêu).
 *   3. Lọc is_authentic=1 (bỏ hàng OEM/không chính hãng).
 *   4. Mỗi sản phẩm: gọi detail API → images[], configurable_products[],
 *      description, rating v.v.
 *   5. Tải ảnh xuống LOCAL (crawled_data/images/{product_code}/) — chưa upload
 *      Cloudinary (sẽ làm trong seed-products.js ở Phase 0).
 *   6. Ghi crawled_products.json chứa cấu trúc trung gian cho seed-products.js.
 */

const fs = require('fs');
const path = require('path');

const SCRIPT_DIR = __dirname;
const CONFIG = JSON.parse(fs.readFileSync(path.join(SCRIPT_DIR, 'crawl-config.json'), 'utf-8'));

const OUT_DIR = path.join(SCRIPT_DIR, 'crawled_data');
const IMG_DIR = path.join(OUT_DIR, 'images');
const OUT_JSON = path.join(OUT_DIR, 'crawled_products.json');

const UA =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 ' +
  '(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36';
const BASE = 'https://tiki.vn/api';

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function getJson(url) {
  const res = await fetch(url, { headers: { 'User-Agent': UA, Accept: 'application/json' } });
  if (!res.ok) throw new Error(`HTTP ${res.status} for ${url}`);
  return res.json();
}

/** Discover child categories of a parent via the aggregations facet. */
async function discoverChildren(parentId) {
  const url =
    `${BASE}/personalish/v1/blocks/listings?limit=1&aggregations=2&category=${parentId}&page=1`;
  const data = await getJson(url);
  const catFilter = (data.filters || []).find((f) => f.query_name === 'category');
  return (catFilter?.values || []).map((v) => ({
    id: String(v.query_value),
    name: v.display_value,
    count: v.count ?? 0,
  }));
}

/** Fetch one page (200 products) of listing for a category. */
async function fetchListing(categoryId, page) {
  const url = `${BASE}/v2/products?limit=200&category=${categoryId}&page=${page}`;
  const data = await getJson(url);
  const paging = data.paging || {};
  return { items: data.data || [], total: paging.total ?? 0, lastPage: paging.last_page ?? 0 };
}

/** Normalize Vietnamese hex color name -> hex if possible (fallback: leave as-is). */
function colorLabelToHex(label = '') {
  const map = {
    đen: '#000000', trắng: '#FFFFFF', xám: '#808080', ghi: '#B0B0B0',
    navy: '#000080', 'xanh navy': '#000080', xanh: '#0000FF',
    'xanh cổ vịt': '#008080', đỏ: '#FF0000', hồng: '#FFC0CB',
    vàng: '#FFFF00', nâu: '#8B4513', 'nâu đen': '#3d2b1f', cam: '#FFA500',
    tím: '#800080', 'xanh lá': '#008000', be: '#F5F5DC', kem: '#FFFDD0',
  };
  const key = (label || '').toLowerCase().replace(/^màu\s+/i, '').trim();
  if (map[key]) return map[key];
  // "MÀU ĐEN" / "MÀU TRẮNG" lowercased
  if (map[label.trim().toLowerCase()]) return map[label.trim().toLowerCase()];
  return null; // unresolved hex — let seed decide
}

function slugify(text) {
  return String(text || '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/[^a-z0-9\s-]/g, '')
    .trim()
    .replace(/[\s_]+/g, '-')
    .replace(/-+/g, '-')
    .slice(0, 180);
}

/** Strip HTML tags + collapse whitespace from description. */
function plainText(html = '') {
  return html
    .replace(/<[^>]*>/g, ' ')
    .replace(/&nbsp;/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

/** Map Tiki variants into product_variants rows. option1=color, option2=size. */
function buildVariants(detail) {
  const options = detail.configurable_options || [];
  const products = detail.configurable_products || [];
  if (products.length === 0) return [];

  const opt1Name = (options.find((o) => o.code === 'option1') || {}).name || 'Màu sắc';
  const isColorDim = /màu|color/i.test(opt1Name);
  const opt2Name = (options.find((o) => o.code === 'option2') || {}).name || 'Size';
  const isSizeDim = /size|kích|cỡ|giới/i.test(opt2Name);

  return products.slice(0, CONFIG.maxVariantsPerProduct).map((v) => {
    let size = null;
    let color = null;
    if (isSizeDim) size = v.option2 ?? null;
    if (isColorDim) color = v.option1 ?? null;
    // single-dimension (chỉ size) thì option2 nằm ở option1 nếu option1 là size
    if (!color && !size) {
      if (isSizeDim) size = v.option1 ?? null;
      else color = v.option1 ?? null;
    }
    return {
      tikiChildId: v.child_id,
      sku: v.sku,
      size,
      color,
      color_hex: color ? colorLabelToHex(color) : null,
      price: Number(v.price) || null,
      original_price: Number(v.original_price) || null,
      image_url: v.thumbnail_url || null,
      is_active: (v.inventory_status || '').toLowerCase() === 'available',
    };
  });
}

/** Download a set of images to local disk. Returns usable file list. */
async function downloadImages(urls, productDir, code) {
  const saved = [];
  for (let i = 0; i < urls.length; i++) {
    const url = urls[i];
    if (!url) continue;
    const ext = (url.match(/\.(jpg|jpeg|png|webp)/i) || ['', 'jpg'])[1].toLowerCase();
    if (ext === 'webp') continue; // skip webp, keep jpg/png
    const fname = `${code}_${i + 1}.${ext === 'jpeg' ? 'jpg' : ext}`;
    const dest = path.join(productDir, fname);
    try {
      const res = await fetch(url, { headers: { 'User-Agent': UA } });
      if (!res.ok) continue;
      const buf = Buffer.from(await res.arrayBuffer());
      if (buf.length < 10 * 1024) continue; // skip placeholder/tiny
      fs.writeFileSync(dest, buf);
      saved.push({ file: fname, path: dest, sizeBytes: buf.length, sourceUrl: url });
      await sleep(120);
    } catch (e) {
      // ignore single-image download failures
    }
  }
  return saved;
}

async function crawlParent(parent, perCategory) {
  const discovered = await discoverChildren(parent.id);
  const wanted = discovered.filter((c) => parent.childMatch.includes(c.name));
  const matchedNames = wanted.map((c) => c.name).join(', ');
  console.log(
    `[${parent.name}] discovered ${discovered.length}, matched ${wanted.length}: ${matchedNames || '(none)'}`
  );

  const results = [];
  for (const child of wanted) {
    const n = await crawlChild(child, parent, perCategory);
    results.push(...n);
  }
  return results;
}

async function crawlChild(child, parent, perCategory) {
  console.log(`\n=== Child: ${child.name} (id=${child.id}) — target ${perCategory}`);
  const collected = [];
  let page = 1;
  let lastPage = 1;

  while (collected.length < perCategory && page <= lastPage) {
    const { items, lastPage: lp, total } = await fetchListing(child.id, page);
    lastPage = Math.max(lastPage, lp || 1);
    console.log(`  page ${page}: returned ${items.length} (total ${total})`);

    for (const item of items) {
      if (collected.length >= perCategory) break;
      if (CONFIG.requireAuthentic && item.is_authentic !== 1) continue;

      // product_code dùng cho thư mục ảnh + slug
      const code = `${child.id}_${item.id}`;

      let detail = {};
      try {
        const spid = item.seller_product_id ? `&spid=${item.seller_product_id}` : '';
        detail = await getJson(`${BASE}/v2/products/${item.id}?platform=web${spid}`);
        await sleep(CONFIG.delayMs);
      } catch (e) {
        console.log(`  skip id=${item.id} detail fail: ${e.message}`);
        continue;
      }

      const gallery = detail.images || [];
      const galleryUrls = gallery.slice(0, CONFIG.maxGalleryImages).map((g) => g.large_url || g.base_url);

      // tải ảnh local
      const productDir = path.join(IMG_DIR, String(code));
      fs.mkdirSync(productDir, { recursive: true });
      const imgs = await downloadImages(galleryUrls, productDir, String(code));

      const desc = plainText(detail.description);
      const qtySold = detail.quantity_sold?.value ?? item.quantity_sold?.value ?? 0;

      collected.push({
        tikiProductId: item.id,
        productCode: String(code),
        category: { id: Number(child.id), name: child.name, parentId: Number(parent.id), parentName: parent.name },
        brand: { id: detail.brand?.id ?? item.brand_id, name: detail.brand?.name ?? item.brand_name },
        name: item.name,
        slug: slugify(item.name),
        description: desc,
        short_description: plainText(detail.short_description).slice(0, 500),
        gender: null, // inferred by seed from category
        style: null,
        material: null,
        base_price: Number(item.price) || Number(detail.price) || 0,
        avg_rating: Number(detail.rating_average ?? item.rating_average ?? 0),
        review_count: Number(detail.review_count ?? item.review_count ?? 0),
        total_sold: Number(qtySold || 0),
        is_authentic: item.is_authentic,
        is_official_store: item.is_from_official_store,
        origin: item.origin || detail.origin,
        images: imgs,
        primary_image: imgs.length ? imgs[0].path : (item.thumbnail_url || null),
        variants: buildVariants(detail),
      });
      console.log(`  ✓ ${collected.length}/${perCategory} ${item.name.slice(0, 55)}`);
    }
    page += 1;
    await sleep(CONFIG.delayMs);
  }

  console.log(`  → got ${collected.length} products for "${child.name}"`);
  return collected;
}

async function main() {
  fs.mkdirSync(OUT_DIR, { recursive: true });
  fs.mkdirSync(IMG_DIR, { recursive: true });

  // Smoke test: node scripts/crawl-tiki.js --test  → chỉ 1 parent đầu, 3 sản phẩm
  const isTest = process.argv.includes('--test');
  const parents = isTest ? CONFIG.parents.slice(0, 1) : CONFIG.parents;
  const perCategory = isTest ? 3 : CONFIG.perCategory;

  let all = [];
  for (const parent of parents) {
    try {
      const got = await crawlParent(parent, perCategory);
      all.push(...got);
    } catch (e) {
      console.error(`[${parent.name}] FAILED: ${e.message}`);
    }
    await sleep(CONFIG.delayMs);
    if (all.length >= CONFIG.maxTotal) break;
  }

  // dừng sớm & ghi (ít nhất 1 sản phẩm)
  console.log(`\n=== TOTAL crawled: ${all.length} ===`);
  fs.writeFileSync(OUT_JSON, JSON.stringify(all, null, 2));
  console.log(`Saved metadata to: ${OUT_JSON}`);
  console.log(`Images saved to: ${IMG_DIR}`);

  // tóm tắt cho người dùng
  const byCat = {};
  for (const p of all) {
    const k = p.category.name;
    byCat[k] = (byCat[k] || 0) + 1;
  }
  console.log('\nPer-category breakdown:');
  for (const [k, v] of Object.entries(byCat)) console.log(`  ${k}: ${v}`);
}

main().catch((e) => {
  console.error('FATAL', e);
  process.exit(1);
});
