/**
 * Seed categories + brands vào DB (chạy ở Phase 0 sau khi migration).
 * Đọc crawled_products.json → tạo cây categories (parent → child) + brands.
 *
 * Cách chạy (khi có DB thật):
 *   node scripts/seed-categories-brands.js
 *
 * Đọc DATABASE_URL từ .env hoặc môi trường; thiếu biến sẽ dừng ngay.
 * KHÔNG tự ý chạy khi chưa có DB — script này express vì Phase 0.
 */

const fs = require('fs');
const path = require('path');

const SCRIPT_DIR = __dirname;
require('dotenv').config({ path: path.join(SCRIPT_DIR, '../.env') });
const CONFIG = JSON.parse(fs.readFileSync(path.join(SCRIPT_DIR, 'crawl-config.json'), 'utf-8'));
const DATA = JSON.parse(fs.readFileSync(path.join(SCRIPT_DIR, 'crawled_data/crawled_products.json'), 'utf-8'));

const DATABASE_URL = (process.env.DATABASE_URL || '').trim();

function databaseConfig() {
  try {
    const parsed = new URL(DATABASE_URL);
    if (parsed.protocol === 'postgres:' || parsed.protocol === 'postgresql:') return { connectionString: DATABASE_URL };
  } catch {
    // Fall through to the same DB_* fields used by Spring Boot.
  }
  return {
    host: process.env.DB_HOST || 'localhost',
    port: Number(process.env.DB_PORT || 5432),
    database: process.env.DB_NAME || 'fashion_ecommerce_db',
    user: process.env.DB_USERNAME || 'fashion_user',
    password: process.env.DB_PASSWORD || '',
  };
}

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
  const config = databaseConfig();
  const client = new pg.Client(config);
  await client.connect();
  console.log(`Connected to PostgreSQL dev database`);

  try {
    await client.query('BEGIN');
    let categoryInserted = 0;
    let categorySkipped = 0;
    let brandInserted = 0;
    let brandSkipped = 0;

    // 1. Categories: build cây từ crawl-config (parents) + data (children thật)
    const parentDefs = CONFIG.parents;
    const parentByName = {};
    for (const p of parentDefs) {
      const slug = slugify(p.name);
      const existing = await client.query('SELECT id, slug FROM categories WHERE slug = $1', [slug]);
      if (existing.rows.length > 0) {
        categorySkipped++;
        parentByName[p.name] = existing.rows[0].slug;
      } else {
        const res = await client.query(
          `INSERT INTO categories (id, parent_id, name, slug, description, sort_order, is_active)
           VALUES (gen_random_uuid(), NULL, $1, $2, $3, $4, TRUE)
           RETURNING id, slug`,
          [p.name, slug, `Danh mục gốc "${p.name}" (từ Tiki)`, 0]
        );
        categoryInserted++;
        parentByName[p.name] = res.rows[0].slug;
      }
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
      const existing = await client.query('SELECT id FROM categories WHERE slug = $1', [childSlug]);
      if (existing.rows.length > 0) {
        categorySkipped++;
      } else {
        await client.query(
          `INSERT INTO categories (id, parent_id, name, slug, description, sort_order, is_active)
           VALUES (gen_random_uuid(), $1, $2, $3, $4, $5, TRUE)`,
          [parentId, c.name, childSlug, `Danh mục "${c.name}"`, 1]
        );
        categoryInserted++;
      }
      console.log(`category child ok: ${c.name} (under ${parentName})`);
    }

    // 2. Brands: unique theo name
    const brandByName = {};
    for (const prod of DATA) {
      const name = prod.brand?.name;
      if (!name || brandByName[name]) continue;
      brandByName[name] = true;
      const slug = slugify(name);
      const existing = await client.query('SELECT id FROM brands WHERE slug = $1', [slug]);
      if (existing.rows.length > 0) {
        brandSkipped++;
      } else {
        await client.query(
          `INSERT INTO brands (id, name, slug, description, is_active)
           VALUES (gen_random_uuid(), $1, $2, NULL, TRUE)`,
          [name, slug]
        );
        brandInserted++;
      }
      console.log(`brand ok: ${name} (${slug})`);
    }

    await client.query('COMMIT');
    console.log(`\nDone. Categories & brands seeded.\n  categories inserted: ${categoryInserted}\n  categories skipped:  ${categorySkipped}\n  brands inserted:     ${brandInserted}\n  brands skipped:      ${brandSkipped}`);
  } catch (error) {
    await client.query('ROLLBACK');
    throw error;
  } finally {
    await client.end();
  }
}

main().catch((e) => {
  console.error('SEED FAILED:', e);
  process.exit(1);
});
