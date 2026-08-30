/**
 * Seed categories + brands vào DB (chạy ở Phase 0 sau khi migration).
 * Đọc crawled_products.json → tạo cây categories (parent → child) + brands.
 *
 * Cách chạy (khi có DB thật):
 *   node scripts/seed-categories-brands.js
 *
 * Đọc DATABASE_URL từ môi trường hoặc mặc định dev compose.
 * KHÔNG tự ý chạy khi chưa có DB — script này express vì Phase 0.
 */

const fs = require('fs');
const path = require('path');

const SCRIPT_DIR = __dirname;
const CONFIG = JSON.parse(fs.readFileSync(path.join(SCRIPT_DIR, 'crawl-config.json'), 'utf-8'));
const DATA = JSON.parse(fs.readFileSync(path.join(SCRIPT_DIR, 'crawled_data/crawled_products.json'), 'utf-8'));

const DATABASE_URL =
  process.env.DATABASE_URL ||
  'postgresql://postgres:postgres@localhost:5432/fashion_ecommerce';

// node-postgres không phải dependency của project; yêu cầu cài thêm khi chạy.
let pg;
try {
  pg = require('pg');
} catch (e) {
  console.error(
    'Thiếu dependency "pg". Cài bằng: npm install pg (chạy từ thư mục gốc repo)'
  );
  process.exit(1);
}

function slugify(text) {
  return String(text || '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/[^a-z0-9\s-]/g, '')
    .trim()
    .replace(/[\s_]+/g, '-')
    .replace(/-+/g, '-')
    .slice(0, 120);
}

async function main() {
  const client = new pg.Client({ connectionString: DATABASE_URL });
  await client.connect();
  console.log(`Connected: ${DATABASE_URL.split('@').pop()}`);

  try {
    // 1. Categories: build cây từ crawl-config (parents) + data (children thật)
    const parentDefs = CONFIG.parents;
    const parentByName = {};
    for (const p of parentDefs) {
      const slug = slugify(p.name);
      const res = await client.query(
        `INSERT INTO categories (id, parent_id, name, slug, description, sort_order, is_active)
         VALUES (gen_random_uuid(), NULL, $1, $2, $3, $4, TRUE)
         ON CONFLICT (slug) DO UPDATE SET name = EXCLUDED.name
         RETURNING id, slug`,
        [p.name, slug, `Danh mục gốc "${p.name}" (từ Tiki)`, 0]
      );
      parentByName[p.name] = res.rows[0].slug;
      console.log(`category parent ok: ${p.name} (${slug})`);
    }

    // children xuất hiện trong dữ liệu crawl
    const childSeen = {};
    for (const prod of DATA) {
      const c = prod.category;
      if (!c) continue;
      const parentName = c.parentName;
      if (!parentByName[parentName]) continue; // parent không thuộc config → bỏ
      const key = `${parentName}|${c.name}`;
      if (childSeen[key]) continue;
      childSeen[key] = true;

      const parentRes = await client.query(
        `SELECT id FROM categories WHERE slug = $1`,
        [parentByName[parentName]]
      );
      if (parentRes.rows.length === 0) continue;
      const parentId = parentRes.rows[0].id;

      const childSlug = slugify(c.name);
      await client.query(
        `INSERT INTO categories (id, parent_id, name, slug, description, sort_order, is_active)
         VALUES (gen_random_uuid(), $1, $2, $3, $4, $5, TRUE)
         ON CONFLICT (slug) DO UPDATE SET name = EXCLUDED.name, parent_id = EXCLUDED.parent_id`,
        [parentId, c.name, childSlug, `Danh mục "${c.name}"`, 1]
      );
      console.log(`category child ok: ${c.name} (under ${parentName})`);
    }

    // 2. Brands: unique theo name
    const brandByName = {};
    for (const prod of DATA) {
      const name = prod.brand?.name;
      if (!name || brandByName[name]) continue;
      brandByName[name] = true;
      const slug = slugify(name);
      await client.query(
        `INSERT INTO brands (id, name, slug, description, is_active)
         VALUES (gen_random_uuid(), $1, $2, NULL, TRUE)
         ON CONFLICT (slug) DO UPDATE SET name = EXCLUDED.name`,
        [name, slug]
      );
      console.log(`brand ok: ${name} (${slug})`);
    }

    console.log('\nDone. Categories & brands seeded.');
  } finally {
    await client.end();
  }
}

main().catch((e) => {
  console.error('SEED FAILED:', e);
  process.exit(1);
});