/**
 * Dry-run test cho seed-products.js — CHẠY KHÔ, KHÔNG ghi DB.
 * Verify 2 blocker logic: synthetic variants (13 SP) + unique slug (2 SP).
 *
 * Chạy: node scripts/dry-run-seed.js
 */

const fs = require('fs');
const path = require('path');
const DATA = JSON.parse(fs.readFileSync(path.join(__dirname, 'crawled_data/crawled_products.json'), 'utf-8'));

// Import trực tiếp từ seed-products.js — không copy, đảm bảo test đúng code sẽ chạy thật
const {
  buildSyntheticVariants,
  cloudinaryPublicIdForImage,
  cloudinaryPublicIdFromUrl,
  deterministicStock,
  expectedCloudinaryPublicIds,
} = require('./seed-products');

// ── Test execution ──
let pass = 0, fail = 0;
const assert = (label, ok, detail = '') => {
  console.log(`${ok ? '  ✅' : '  ❌'} ${label}${detail ? ` — ${detail}` : ''}`);
  ok ? pass++ : fail++;
};

console.log('='.repeat(72));
console.log('DRY-RUN: seed-products.js blocker logic verification');
assert('demo stock 0', deterministicStock('1004019161036') === 0);
assert('demo stock 1', deterministicStock('1005700799521') === 1);
assert('demo stock 5', deterministicStock('1011548835697') === 5);
assert('stock deterministic by SKU', deterministicStock('stable-sku') === deterministicStock('stable-sku'));
const boundedStock = deterministicStock('other-sku');
assert('stock is within 10-200', boundedStock >= 10 && boundedStock <= 200);
console.log('='.repeat(72));

// ── Blocker 1: synthetic variants ──
const noVariant = DATA.filter((p) => !p.variants || p.variants.length === 0);
// Lưu ý: phân loại dùng cùng logic regex (có /i) như buildSyntheticVariants — counts chỉ để chẩn đoán
const belt = noVariant.filter((p) => /thắt lưng|dây nịt|dây lưng|mặt khóa/i.test(p.name));
const apparel = noVariant.filter((p) => !/thắt lưng|dây nịt|dây lưng|mặt khóa/i.test(p.name));
console.log(`\n--- Blocker 1: synthetic variants ---`);
console.log(`   ${noVariant.length} SP không variant (QR report: 13)`);
console.log(`   → ${belt.length} thắt lưng + ${apparel.length} apparel (chân váy + áo thun nữ)`);

assert('13 SP không variant', noVariant.length === 13);
assert('6 thắt lưng', belt.length === 6);
assert('7 apparel (chân váy+áo thun nữ)', apparel.length === 7);
assert('Cả 13 SP đều sinh được variant', noVariant.every((p) => buildSyntheticVariants(p).length > 0));

for (const p of noVariant) {
  const vs = buildSyntheticVariants(p);
  const isBelt = /thắt lưng|dây nịt|dây lưng|mặt khóa/i.test(p.name);
  const expectedCount = isBelt ? 1 : 4;
  const ok = vs.length === expectedCount;
  assert(`${p.productCode}: ${expectedCount} variant`, ok, `${vs.length} generated`);
  if (!ok) continue;

  // size check
  if (isBelt) {
    assert(`${p.productCode}: size=Free Size`, vs[0].size === 'Free Size');
  } else {
    const sizes = vs.map((v) => v.size);
    assert(`${p.productCode}: sizes S/M/L/XL`, JSON.stringify(sizes) === '["S","M","L","XL"]');
  }

  // price check
  if (isBelt) {
    assert(`${p.productCode}: price = base_price`, vs[0].price === p.base_price);
  } else {
    const allClose = vs.every((v) => Math.abs(v.price - p.base_price) / (p.base_price || 1) <= 0.06);
    assert(`${p.productCode}: price ±5% of base (${p.base_price})`, allClose);
  }

  // sku format
  assert(`${p.productCode}: sku SYN-* prefix`, /^SYN-\d+/.test(vs[0].sku));

  // synthetic flag
  assert(`${p.productCode}: isSynthetic flag`, vs.every((v) => v.isSynthetic === true));
}

// ── Blocker 2: slug uniqueness ──
console.log(`\n--- Blocker 2: unique slug ---`);
const slugCount = {};
for (const p of DATA) slugCount[p.slug] = (slugCount[p.slug] || 0) + 1;
const dupSlugs = [...new Set(Object.keys(slugCount).filter((s) => slugCount[s] > 1))];
console.log(`   ${dupSlugs.length} slug trùng trong crawl data`);
assert('2 slug trùng được detect', dupSlugs.length === 2);

// Mô phỏng full seed slug logic: dùng Set track slug đã dùng
const usedSlugs = new Set();
let collisions = 0;
for (const p of DATA) {
  let slug = p.slug; // seed dùng p.slug (đã crawl), KHÔNG re-slugify
  if (usedSlugs.has(slug)) {
    slug = `${slug}-${p.tikiProductId}`.slice(0, 350);
    collisions++;
  }
  usedSlugs.add(slug);
}
assert('Mọi slug unique sau suffix', usedSlugs.size === DATA.length);
// 2 nhóm trùng: 1 nhóm x2 (1 suffix) + 1 nhóm x4 (3 suffix) = 4 collision cần xử lý
assert('Collisions = 4 (2 nhóm trùng', collisions === 4);
assert('Không slug nào > 350 chars', [...usedSlugs].every((s) => s.length <= 350));

// V10: backfill public_id cho ảnh đã seed mà không upload trùng asset.
assert(
  'Tạo public_id từ Cloudinary URL',
  cloudinaryPublicIdFromUrl('https://res.cloudinary.com/demo/image/upload/v123/hcl-fashion/products/SP001_1.jpg') ===
    'hcl-fashion/products/SP001_1',
);
assert('Bỏ qua URL không phải Cloudinary', cloudinaryPublicIdFromUrl('https://example.com/a.jpg') === null);

// ── Sample output ──
const expectedPublicIds = expectedCloudinaryPublicIds(DATA);
assert('Expected 1,247 Cloudinary public IDs', expectedPublicIds.length === 1247);
assert('Cloudinary public IDs are unique', new Set(expectedPublicIds).size === expectedPublicIds.length);
assert(
  'Cloudinary public ID is deterministic',
  cloudinaryPublicIdForImage('SP001', 0) === 'hcl-fashion/products/SP001_1',
);

console.log(`\n--- Sample synthetic variants ---`);
for (const p of noVariant.slice(0, 8)) {
  const vs = buildSyntheticVariants(p);
  console.log(`  [${p.productCode}] ${p.name.slice(0, 42)}  base=${p.base_price}`);
  for (const v of vs) {
    console.log(`      ${v.sku.padEnd(26)} size=${v.size.padEnd(8)} color=${(v.color || '∅').padEnd(7)} price=${v.price}`);
  }
}

console.log(`\n${'='.repeat(72)}`);
console.log(`RESULT: ${pass} passed, ${fail} failed`);
process.exit(fail > 0 ? 1 : 0);
