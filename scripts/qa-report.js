/**
 * Sinh report kiểm tra chất lượng dữ liệu đã crawl.
 * Chạy: node scripts/qa-report.js
 * Output: scripts/crawled_data/QA-REPORT.md
 *
 * Kiểm tra:
 *   - Thống kê theo category (số SP, ảnh, biến thể, giá)
 *   - Sample tên + đường dẫn ảnh mỗi category (để mắt người soi nhanh)
 *   - Brand bất thường: OEM/no-name, brand chỉ có 1 SP, brand chiếm ưu thế
 *   - Cảnh báo: SP không ảnh, không biến thể, giá bất thường, tên/slug trùng
 */

const fs = require('fs');
const path = require('path');

const SCRIPT_DIR = __dirname;
const DATA_PATH = path.join(SCRIPT_DIR, 'crawled_data/crawled_products.json');
const OUT_PATH = path.join(SCRIPT_DIR, 'crawled_data/QA-REPORT.md');

const DATA = JSON.parse(fs.readFileSync(DATA_PATH, 'utf-8'));

const vnd = (n) => Number(n || 0).toLocaleString('vi-VN') + 'đ';
const L = [];
const w = (s = '') => L.push(s);

// ── Tổng quan ────────────────────────────────────────────────────────────────
const totalImages = DATA.reduce((s, p) => s + (p.images?.length || 0), 0);
const totalVariants = DATA.reduce((s, p) => s + (p.variants?.length || 0), 0);
const totalBytes = DATA.reduce(
  (s, p) => s + (p.images || []).reduce((a, i) => a + (i.sizeBytes || 0), 0),
  0
);

w('# QA Report — Dữ liệu crawl từ Tiki');
w('');
w(`> Sinh lúc: ${new Date().toISOString()}`);
w('> Nguồn: `scripts/crawled_data/crawled_products.json`');
w('');
w('## 1. Tổng quan');
w('');
w('| Chỉ số | Giá trị |');
w('|--------|---------|');
w(`| Tổng sản phẩm | ${DATA.length} |`);
w(`| Tổng ảnh đã tải | ${totalImages} (${(totalBytes / 1024 / 1024).toFixed(1)} MB) |`);
w(`| Ảnh trung bình / SP | ${(totalImages / DATA.length).toFixed(2)} |`);
w(`| Tổng biến thể | ${totalVariants} |`);
w(`| Biến thể trung bình / SP | ${(totalVariants / DATA.length).toFixed(1)} |`);
w('');

// ── Theo category ────────────────────────────────────────────────────────────
const byCat = {};
for (const p of DATA) {
  const k = p.category?.name || '(không rõ)';
  byCat[k] = byCat[k] || { items: [], parent: p.category?.parentName };
  byCat[k].items.push(p);
}

w('## 2. Thống kê theo danh mục');
w('');
w('| Danh mục | Parent | SP | Ảnh | Biến thể | Giá min–max | Rating > 0 |');
w('|----------|--------|----|-----|----------|-------------|------------|');
for (const [cat, { items, parent }] of Object.entries(byCat)) {
  const imgs = items.reduce((s, p) => s + (p.images?.length || 0), 0);
  const vars = items.reduce((s, p) => s + (p.variants?.length || 0), 0);
  const prices = items.map((p) => p.base_price).filter((n) => n > 0);
  const rated = items.filter((p) => (p.avg_rating || 0) > 0).length;
  const range = prices.length
    ? `${vnd(Math.min(...prices))} – ${vnd(Math.max(...prices))}`
    : 'n/a';
  w(`| ${cat} | ${parent} | ${items.length} | ${imgs} | ${vars} | ${range} | ${rated}/${items.length} |`);
}
w('');

// ── Sample mỗi category ──────────────────────────────────────────────────────
w('## 3. Sample tên + ảnh mỗi danh mục');
w('');
w('Mở đường dẫn ảnh để mắt thường kiểm tra sản phẩm có đúng chủ đề & mẫu ảnh người Việt hay không.');
w('');
for (const [cat, { items }] of Object.entries(byCat)) {
  w(`### ${cat} (${items.length} SP)`);
  w('');
  for (const p of items.slice(0, 5)) {
    const img = p.images?.[0];
    w(`- **${p.name}**`);
    w(`  - brand: \`${p.brand?.name}\` · giá: ${vnd(p.base_price)} · rating: ${p.avg_rating} · đã bán: ${p.total_sold}`);
    w(`  - biến thể: ${p.variants?.length || 0} · ảnh: ${p.images?.length || 0}`);
    if (img) {
      const rel = path.relative(path.join(SCRIPT_DIR, '..'), img.path).replace(/\\/g, '/');
      w(`  - ảnh: [${img.file}](${rel}) (${(img.sizeBytes / 1024).toFixed(0)} KB)`);
    } else {
      w(`  - ảnh: ⚠️ KHÔNG CÓ ẢNH`);
    }
  }
  w('');
}

// ── Brand analysis ───────────────────────────────────────────────────────────
const brandCount = {};
for (const p of DATA) {
  const b = p.brand?.name || '(trống)';
  brandCount[b] = (brandCount[b] || 0) + 1;
}
const brandsSorted = Object.entries(brandCount).sort((a, b) => b[1] - a[1]);

w('## 4. Phân tích thương hiệu');
w('');
w(`Tổng số brand khác nhau: **${brandsSorted.length}**`);
w('');
w('### Top 15 brand theo số sản phẩm');
w('');
w('| Brand | SP | % |');
w('|-------|----|---|');
for (const [b, c] of brandsSorted.slice(0, 15)) {
  w(`| ${b} | ${c} | ${((c / DATA.length) * 100).toFixed(1)}% |`);
}
w('');

// Brand bất thường
const suspiciousNames = brandsSorted.filter(([b]) =>
  /^(oem|no ?name|unknown|khác|other|\(trống\))$/i.test(b.trim())
);
const dominant = brandsSorted.filter(([, c]) => c / DATA.length > 0.15);
const singletons = brandsSorted.filter(([, c]) => c === 1);
const asciiOnlyBrands = brandsSorted.filter(([b]) => /^[A-Za-z0-9\s.&'-]+$/.test(b) && b.length > 2);

w('### Brand cần chú ý');
w('');
if (suspiciousNames.length) {
  w(`- ⚠️ **Brand chung/no-name** (${suspiciousNames.length}): ` +
    suspiciousNames.map(([b, c]) => `\`${b}\` (${c} SP)`).join(', '));
} else {
  w('- ✅ Không có brand OEM/no-name (filter `is_authentic=1` hoạt động)');
}
if (dominant.length) {
  w(`- ⚠️ **Brand chiếm > 15% dữ liệu** (dễ làm demo trông thiếu đa dạng): ` +
    dominant.map(([b, c]) => `\`${b}\` (${c} SP = ${((c / DATA.length) * 100).toFixed(0)}%)`).join(', '));
} else {
  w('- ✅ Không brand nào chiếm quá 15% — phân bố đa dạng');
}
w(`- ℹ️ Brand chỉ có 1 SP: **${singletons.length}** brand (bình thường với dữ liệu marketplace)`);
w(`- ℹ️ Brand tên thuần ASCII (có thể là brand nước ngoài, không phải VN): **${asciiOnlyBrands.length}** — ` +
  asciiOnlyBrands.slice(0, 10).map(([b]) => `\`${b}\``).join(', ') +
  (asciiOnlyBrands.length > 10 ? ', …' : ''));
w('');

// ── Cảnh báo dữ liệu ─────────────────────────────────────────────────────────
const noImage = DATA.filter((p) => !p.images || p.images.length === 0);
const oneImage = DATA.filter((p) => p.images?.length === 1);
const noVariant = DATA.filter((p) => !p.variants || p.variants.length === 0);
const noSize = DATA.filter((p) => (p.variants || []).length > 0 && p.variants.every((v) => !v.size));
const noColor = DATA.filter((p) => (p.variants || []).length > 0 && p.variants.every((v) => !v.color));
const noDesc = DATA.filter((p) => !p.description || p.description.length < 50);
const zeroPrice = DATA.filter((p) => !p.base_price || p.base_price <= 0);
const weirdPrice = DATA.filter((p) => p.base_price > 5000000 || (p.base_price > 0 && p.base_price < 20000));
const noHex = DATA.reduce(
  (s, p) => s + (p.variants || []).filter((v) => v.color && !v.color_hex).length, 0
);

const slugSeen = {};
const dupSlugs = [];
for (const p of DATA) {
  if (slugSeen[p.slug]) dupSlugs.push(p.slug);
  slugSeen[p.slug] = true;
}
const skuSeen = {};
const dupSkus = [];
for (const p of DATA) {
  for (const v of p.variants || []) {
    if (skuSeen[v.sku]) dupSkus.push(v.sku);
    skuSeen[v.sku] = true;
  }
}

w('## 5. Cảnh báo chất lượng dữ liệu');
w('');
w('| Vấn đề | Số lượng | Ảnh hưởng khi seed |');
w('|--------|----------|--------------------|');
w(`| SP không có ảnh nào | ${noImage.length} | ⛔ nên loại bỏ trước khi seed |`);
w(`| SP chỉ có 1 ảnh | ${oneImage.length} | ⚠️ gallery nghèo, demo kém |`);
w(`| SP không có biến thể | ${noVariant.length} | ⛔ không tạo được variant/inventory |`);
w(`| SP có biến thể nhưng thiếu size | ${noSize.length} | ⚠️ variant.size = NULL |`);
w(`| SP có biến thể nhưng thiếu color | ${noColor.length} | ⚠️ variant.color = NULL |`);
w(`| Biến thể có color nhưng không map được hex | ${noHex} | ⚠️ color_hex NULL, cần bổ sung map |`);
w(`| SP description ngắn (< 50 ký tự) | ${noDesc.length} | ⚠️ trang chi tiết trống |`);
w(`| SP giá = 0 | ${zeroPrice.length} | ⛔ vi phạm CHECK base_price >= 0 nếu âm |`);
w(`| SP giá bất thường (< 20k hoặc > 5tr) | ${weirdPrice.length} | ⚠️ kiểm tra thủ công |`);
w(`| Slug trùng | ${dupSlugs.length} | ⛔ vi phạm uk_products_slug |`);
w(`| SKU trùng | ${dupSkus.length} | ⛔ vi phạm uk_variants_sku |`);
w('');

if (dupSlugs.length) {
  w('### Slug trùng (cần xử lý — schema có UNIQUE constraint)');
  w('');
  [...new Set(dupSlugs)].slice(0, 20).forEach((s) => w(`- \`${s}\``));
  w('');
  w('> `seed-products.js` cần thêm suffix (vd `-2`, hoặc dùng `tikiProductId`) để tránh vi phạm `uk_products_slug`.');
  w('');
}
if (dupSkus.length) {
  w('### SKU trùng');
  w('');
  [...new Set(dupSkus)].slice(0, 20).forEach((s) => w(`- \`${s}\``));
  w('');
  w('> `seed-products.js` hiện đã skip SKU trùng **trong cùng 1 sản phẩm**, nhưng trùng **giữa các sản phẩm** sẽ fail. Cần dedupe toàn cục.');
  w('');
}
if (noImage.length) {
  w('### SP không có ảnh');
  w('');
  noImage.slice(0, 15).forEach((p) => w(`- ${p.name.slice(0, 80)} (\`${p.productCode}\`)`));
  w('');
}
if (noVariant.length) {
  w('### SP không có biến thể');
  w('');
  noVariant.slice(0, 15).forEach((p) => w(`- ${p.name.slice(0, 80)} (\`${p.productCode}\`)`));
  w('');
}
if (weirdPrice.length) {
  w('### SP giá bất thường');
  w('');
  weirdPrice.slice(0, 15).forEach((p) => w(`- ${vnd(p.base_price)} — ${p.name.slice(0, 70)}`));
  w('');
}

// ── Off-topic detection ──────────────────────────────────────────────────────
const OFFTOPIC = /điều hòa|sạc|cáp|pin|tai nghe|chuột|bàn phím|máy|điện thoại|ốp lưng|kính cường lực|usb|thẻ nhớ|đèn|quạt/i;
const offtopic = DATA.filter((p) => OFFTOPIC.test(p.name));

w('## 6. Sản phẩm lệch chủ đề (không phải thời trang)');
w('');
if (offtopic.length === 0) {
  w('✅ Không phát hiện sản phẩm lệch chủ đề theo từ khóa.');
} else {
  w(`⚠️ Phát hiện **${offtopic.length}** SP có tên chứa từ khóa không thuộc thời trang — nên loại bỏ:`);
  w('');
  w('| Danh mục | Tên sản phẩm | productCode |');
  w('|----------|--------------|-------------|');
  for (const p of offtopic.slice(0, 30)) {
    w(`| ${p.category?.name} | ${p.name.slice(0, 65)} | \`${p.productCode}\` |`);
  }
}
w('');

// ── Vietnamese content check ─────────────────────────────────────────────────
const VN_CHARS = /[àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ]/i;
const nonVnNames = DATA.filter((p) => !VN_CHARS.test(p.name));

w('## 7. Kiểm tra nội dung tiếng Việt');
w('');
w(`- SP có tên chứa dấu tiếng Việt: **${DATA.length - nonVnNames.length}/${DATA.length}** ` +
  `(${(((DATA.length - nonVnNames.length) / DATA.length) * 100).toFixed(1)}%)`);
if (nonVnNames.length) {
  w(`- ⚠️ SP tên không có dấu tiếng Việt (${nonVnNames.length}) — kiểm tra xem có phải hàng nhập/tên tiếng Anh:`);
  w('');
  nonVnNames.slice(0, 15).forEach((p) => w(`  - ${p.name.slice(0, 80)}`));
}
w('');

w('---');
w('');
w('## Kết luận & việc cần làm trước khi seed');
w('');
const blockers = [];
if (noImage.length) blockers.push(`loại ${noImage.length} SP không ảnh`);
if (noVariant.length) blockers.push(`loại ${noVariant.length} SP không biến thể`);
if (dupSlugs.length) blockers.push(`xử lý ${new Set(dupSlugs).size} slug trùng`);
if (dupSkus.length) blockers.push(`dedupe ${new Set(dupSkus).size} SKU trùng`);
if (offtopic.length) blockers.push(`loại ${offtopic.length} SP lệch chủ đề`);

if (blockers.length === 0) {
  w('✅ Dữ liệu sạch, có thể seed trực tiếp ở Phase 0.');
} else {
  w('Cần xử lý trước khi chạy `seed-products.js`:');
  w('');
  blockers.forEach((b, i) => w(`${i + 1}. ${b}`));
}
w('');

fs.writeFileSync(OUT_PATH, L.join('\n'), 'utf-8');
console.log(`QA report written to: ${OUT_PATH}`);
console.log(`  ${DATA.length} products · ${totalImages} images · ${totalVariants} variants`);
if (blockers.length) console.log(`  ${blockers.length} blocker(s) found — xem mục 5 & 6 trong report`);
