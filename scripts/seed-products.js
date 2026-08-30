/**
 * Seed products, variants, images, tags, và inventory vào DB.
 * Chạy SAU Phase 0 migration + seed-categories-brands.js.
 *
 * Cách chạy:
 *   node scripts/seed-products.js
 *
 * Thuộc tính:
 *   - Đọc crawled_products.json (output của crawl-tiki.js)
 *   - Upload ảnh local → Cloudinary (nếu CLOUDINARY_URL có trong env)
 *     hoặc giữ nguyên đường dẫn local (dev mode)
 *   - stock_item.qty = 1000 là giả — gán random 10-200 khi seed inventory
 *   - Slugify tên → product slug; prefix slug brand/category để tránh trùng
 *   - gender suy luận từ parent category: "Thời trang nam"→MALE, "Thời trang nữ"→FEMALE, UNISEX cho女装/配饰
 *
 * ENV:
 *   DATABASE_URL        (bắt buộc)
 *   CLOUDINARY_URL      (tuỳ chọn — format: cloudinary://KEY:SECRET@CLOUD)
 */

const fs = require("fs");
const path = require("path");

const SCRIPT_DIR = __dirname;
const DATA_PATH = path.join(SCRIPT_DIR, "crawled_data/crawled_products.json");
const IMAGES_DIR = path.join(SCRIPT_DIR, "crawled_data/images");
const DATA = JSON.parse(fs.readFileSync(DATA_PATH, "utf-8"));

const DATABASE_URL =
  process.env.DATABASE_URL ||
  "postgresql://postgres:postgres@localhost:5432/fashion_ecommerce";

// Cloudinary is lazy-loaded only if env present
const CLOUDINARY_URL = process.env.CLOUDINARY_URL || "";

function slugify(text) {
  return String(text || "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/đ/g, "d")
    .replace(/[^a-z0-9\s-]/g, "")
    .trim()
    .replace(/[\s_]+/g, "-")
    .replace(/-+/g, "-")
    .slice(0, 180);
}

function inferGender(parentName, categoryName) {
  const s = `${parentName} ${categoryName}`.toLowerCase();
  if (/nam/.test(s) && !/nữ/.test(s)) return "MALE";
  if (/nữ/.test(s) && !/nam/.test(s)) return "FEMALE";
  if (/unisex|đôi|cả hai/.test(s)) return "UNISEX";
  return "UNISEX";
}

function randomInt(min, max) {
  return Math.floor(Math.random() * (max - min + 1)) + min;
}

function randomFloat(min, max) {
  return Math.round((Math.random() * (max - min) + min) * 100) / 100;
}

// ─── Blocker 1: Detect color from product name ────────────────────────────────
const COLOR_PATTERNS = [
  [/đen|black/i, "#000000"],
  [/trắng|white/i, "#FFFFFF"],
  [/xám|gry|gray|xanh xám/i, "#808080"],
  [/ghi|beige/i, "#B0B0B0"],
  [/navy/i, "#000080"],
  [/xanh dương|blue|cobalt/i, "#0066CC"],
  [/xanh cổ vịt|teal|cyan/i, "#008080"],
  [/xanh lá|green|olive|két/i, "#008000"],
  [/đỏ|red/i, "#FF0000"],
  [/hồng|pink|fuchsia/i, "#FF69B4"],
  [/vàng|yellow|gold/i, "#FFD700"],
  [/cam|orange/i, "#FF8C00"],
  [/nâu|brown/i, "#8B4513"],
  [/tím|purple/i, "#800080"],
  [/be|kem|cream/i, "#F5F5DC"],
  [/kaki|khaki/i, "#C3B091"],
  [/da bò|da bò thật|leather/i, "#8B4513"],
  [/da bò_đen/i, "#3B2F2F"],
];

function detectColorFromName(name) {
  const s = (name || "").toLowerCase();
  for (const [pattern, hex] of COLOR_PATTERNS) {
    if (pattern.test(s)) return { label: s.match(pattern)?.[0] || "", hex };
  }
  return { label: null, hex: null };
}

// ─── Blocker 1: Synthetic variant generation ──────────────────────────────────
function buildSyntheticVariants(product) {
  const name = product.name || "";
  const basePrice = product.base_price || 0;
  const isBelt = /thắt lưng|dây nịt|dây lưng|mặt khóa/.test(name.toLowerCase());
  const catChild = (product.category?.name || "").toLowerCase();
  const isApparel =
    /chân váy|áo thun/.test(name.toLowerCase()) ||
    catChild.includes("chân váy") ||
    catChild.includes("áo thun nữ");

  const detected = detectColorFromName(name);

  if (isBelt) {
    // Thắt lưng → 1 variant "Free Size"
    return [
      {
        isSynthetic: true,
        sku: `SYN-${product.tikiProductId}-FREESIZE`,
        size: "Free Size",
        color: detected.label || null,
        color_hex: detected.hex,
        price: basePrice,
        original_price: product.variants?.[0]?.original_price || null,
        image_url: null,
        is_active: true,
      },
    ];
  }

  if (isApparel) {
    // Chân váy / Áo thun nữ → 4 variant S/M/L/XL, giá ±5%
    return ["S", "M", "L", "XL"].map((size) => ({
      isSynthetic: true,
      sku: `SYN-${product.tikiProductId}-${size}`,
      size,
      color: detected.label || null,
      color_hex: detected.hex,
      price: Math.round(basePrice * randomFloat(0.95, 1.05)),
      original_price: product.variants?.[0]?.original_price || null,
      image_url: null,
      is_active: true,
    }));
  }

  return [];
}

// ─── Cloudinary stub ──────────────────────────────────────────────────────────
// Khi CLOUDINARY_URL có: upload ảnh, trả về URL CDN.
// Khi không có: giữ nguyên đường dẫn local (dùng cho dev/startup demo).
async function ensureCloudinaryConfigured() {
  if (!CLOUDINARY_URL) {
    console.log(
      "[seed] CLOUDINARY_URL not set — image_url will stay as local path",
    );
    return false;
  }
  // Cache import để chỉ import 1 lần
  if (!ensureCloudinaryConfigured._lib) {
    try {
      const { v2 } = require("cloudinary");
      ensureCloudinaryConfigured._lib = v2;
      v2.config({ secure: true });
      console.log("[seed] Cloudinary configured ✓");
    } catch {
      console.error("[seed] install cloudinary: npm install cloudinary");
      return false;
    }
  }
  return true;
}

async function uploadToCloudinary(localPath, folder, publicId) {
  const cld = ensureCloudinaryConfigured._lib;
  if (!cld) return null;
  try {
    const res = await cld.uploader.upload(localPath, {
      folder: `hcl-fashion/${folder}`,
      public_id: publicId,
      overwrite: true,
      resource_type: "image",
      transformation: [
        { width: 1200, crop: "limit", format: "jpg", quality: "auto:low" },
      ],
    });
    return res.secure_url;
  } catch (e) {
    console.log(`  [seed] cloudinary upload fail ${publicId}: ${e.message}`);
    return null;
  }
}

// ─── Tag generation ───────────────────────────────────────────────────────────
function inferTags(product) {
  const tags = new Set();
  const name = (product.name || "").toLowerCase();

  // style tags
  if (/sport|thể thao|thao/.test(name)) tags.add("thể thao");
  if (/polo|cổ bẻ/.test(name)) tags.add("polo");
  if (/casual|phong cách|đơn giản/.test(name)) tags.add("casual");
  if (/công sở|văn phòng|áo sơ mi/.test(name)) tags.add("công sở");
  if (/korean|hàn/.test(name)) tags.add("hàn quốc");
  if (/thun|phông/.test(name)) tags.add("áo thun");
  if (/nỉ|len/.test(name)) tags.add("áo nỉ");
  if (/kaki/.test(name)) tags.add("kaki");
  if (/jeans|bò/.test(name)) tags.add("jeans");
  if (/sandal|dép/.test(name)) tags.add("dép");
  if (/thắt lưng|dây nịt/.test(name)) tags.add("thắt lưng");

  // material tags
  if (/cotton/.test(name)) tags.add("cotton");
  if (/thun lạnh/.test(name)) tags.add("thun lạnh");
  if (/cá sấu/.test(name)) tags.add("cá sấu");
  if (/coolmax/.test(name)) tags.add("coolmax");
  if (/da bò|da thật/.test(name)) tags.add("da thật");
  if (/nylon/.test(name)) tags.add("nylon");
  if (/polyester/.test(name)) tags.add("polyester");

  return [...tags];
}

// ─── Main seed ────────────────────────────────────────────────────────────────
async function main() {
  let pg;
  try {
    pg = require("pg");
  } catch {
    console.error('Thiếu "pg": npm install pg');
    process.exit(1);
  }

  const hasCloudinary = await ensureCloudinaryConfigured();
  const client = new pg.Client({ connectionString: DATABASE_URL });
  await client.connect();
  console.log(`Connected to DB`);

  try {
    let productCount = 0;
    let variantCount = 0;
    let imageCount = 0;
    let inventoryCount = 0;
    let tagCount = 0;

    for (const p of DATA) {
      // ── lookup category_id ──
      const catSlug = slugify(p.category?.name || "");
      const catRes = await client.query(
        "SELECT id FROM categories WHERE slug = $1",
        [catSlug],
      );
      if (catRes.rows.length === 0) {
        console.log(
          `  SKIP ${p.name.slice(0, 50)}: category "${p.category?.name}" not found`,
        );
        continue;
      }
      const categoryId = catRes.rows[0].id;

      // ── lookup brand_id ──
      const brandSlug = slugify(p.brand?.name || "");
      let brandId;
      const brandRes = await client.query(
        "SELECT id FROM brands WHERE slug = $1",
        [brandSlug],
      );
      if (brandRes.rows.length === 0) {
        const ins = await client.query(
          `INSERT INTO brands (id, name, slug, is_active) VALUES (gen_random_uuid(), $1, $2, TRUE) RETURNING id`,
          [p.brand?.name || "Unknown", brandSlug || "unknown"],
        );
        brandId = ins.rows[0].id;
      } else {
        brandId = brandRes.rows[0].id;
      }

      // ── insert product (slug đảm bảo unique qua suffix) ──
      const gender = inferGender(
        p.category?.parentName || "",
        p.category?.name || "",
      );
      // Blocker 2: nếu slug đã tồn tại trong DB, thêm suffix từ tikiProductId
      let slug = p.slug;
      const slugCheck = await client.query(
        "SELECT 1 FROM products WHERE slug = $1",
        [slug],
      );
      if (slugCheck.rows.length > 0) {
        slug = `${slug}-${p.tikiProductId}`.slice(0, 350);
      }
      const prodRes = await client.query(
        `INSERT INTO products (
          id, category_id, brand_id, name, slug, description, status, gender, style, material,
          base_price, avg_rating, review_count, total_sold
        ) VALUES (
          gen_random_uuid(), $1, $2, $3, $4, $5, 'ACTIVE', $6, $7, $8, $9, $10, $11, $12
        ) RETURNING id`,
        [
          categoryId,
          brandId,
          p.name,
          slug,
          p.description || p.short_description || null,
          gender,
          p.style || null,
          p.material || null,
          p.base_price || 0,
          p.avg_rating || 0,
          p.review_count || 0,
          p.total_sold || 0,
        ],
      );
      const productId = prodRes.rows[0].id;
      productCount++;

      // ── images ──
      for (let i = 0; i < (p.images || []).length; i++) {
        const img = p.images[i];
        // img.path là absolute path của máy đã crawl → resolve lại theo máy hiện tại
        let imageUrl = img.file
          ? path.join(IMAGES_DIR, p.productCode, img.file)
          : null;

        if (hasCloudinary && imageUrl && fs.existsSync(imageUrl)) {
          const cloudUrl = await uploadToCloudinary(
            imageUrl,
            "products",
            `${p.productCode}_${i + 1}`,
          );
          imageUrl = cloudUrl || imageUrl;
        }

        await client.query(
          `INSERT INTO product_images (id, product_id, image_url, sort_order, is_primary)
           VALUES (gen_random_uuid(), $1, $2, $3, $4)`,
          [productId, imageUrl, i, i === 0],
        );
        imageCount++;
      }

      // ── variants ──
      const seenSkus = new Set();
      let realVariantCount = 0;
      for (const v of p.variants || []) {
        if (!v.sku || seenSkus.has(v.sku)) continue;
        seenSkus.add(v.sku);

        const price = v.price || p.base_price || 0;
        const origPrice = v.original_price || null;

        const varRes = await client.query(
          `INSERT INTO product_variants (
            id, product_id, sku, size, color, color_hex, price, original_price, image_url, is_active
          ) VALUES (
            gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7, $8, $9
          ) RETURNING id`,
          [
            productId,
            v.sku,
            v.size,
            v.color,
            v.color_hex,
            price,
            origPrice,
            v.image_url || null,
            v.is_active ?? true,
          ],
        );
        const variantId = varRes.rows[0].id;
        variantCount++;
        realVariantCount++;

        // ── inventory (random 10-200, ghi chú stock_item.qty=1000 là giả) ──
        const stockQty = randomInt(10, 200);
        await client.query(
          `INSERT INTO inventory (id, variant_id, quantity, reserved_quantity)
           VALUES (gen_random_uuid(), $1, $2, 0)`,
          [variantId, stockQty],
        );
        inventoryCount++;
      }

      // Blocker 1: SP không có variant thật → sinh variant synthetic
      if (realVariantCount === 0) {
        const synthetic = buildSyntheticVariants(p);
        if (synthetic.length === 0) {
          console.log(
            `  ⚠️ ${p.name.slice(0, 50)}: không tạo được synthetic variant — bỏ qua`,
          );
          continue;
        }
        for (const v of synthetic) {
          const varRes = await client.query(
            `INSERT INTO product_variants (
              id, product_id, sku, size, color, color_hex, price, original_price, image_url, is_active
            ) VALUES (
              gen_random_uuid(), $1, $2, $3, $4, $5, $6, $7, $8, $9
            ) RETURNING id`,
            [
              productId,
              v.sku,
              v.size,
              v.color,
              v.color_hex,
              v.price,
              v.original_price,
              v.image_url,
              v.is_active ?? true,
            ],
          );
          const variantId = varRes.rows[0].id;
          variantCount++;

          const stockQty = randomInt(10, 200);
          await client.query(
            `INSERT INTO inventory (id, variant_id, quantity, reserved_quantity)
             VALUES (gen_random_uuid(), $1, $2, 0)`,
            [variantId, stockQty],
          );
          inventoryCount++;
          console.log(
            `  [synthetic] ${p.name.slice(0, 50)} → variant ${v.sku} ` +
              `(size=${v.size}, color=${v.color || "∅"}, price=${v.price})`,
          );
        }
      }

      // ── tags ──
      const tagSlugs = inferTags(p);
      for (const tagName of tagSlugs) {
        const tagSlug = slugify(tagName);
        let tagRes = await client.query("SELECT id FROM tags WHERE slug = $1", [
          tagSlug,
        ]);
        let tagId;
        if (tagRes.rows.length === 0) {
          tagRes = await client.query(
            `INSERT INTO tags (id, name, slug) VALUES (gen_random_uuid(), $1, $2) RETURNING id`,
            [tagName, tagSlug],
          );
          tagId = tagRes.rows[0].id;
          tagCount++;
        } else {
          tagId = tagRes.rows[0].id;
        }
        await client.query(
          `INSERT INTO product_tags (product_id, tag_id) VALUES ($1, $2) ON CONFLICT DO NOTHING`,
          [productId, tagId],
        );
      }

      process.stdout.write(`\r  product ${productCount}/${DATA.length} done`);
    }

    console.log(`\n\nSeed complete:
  products:     ${productCount}
  variants:     ${variantCount}
  images:       ${imageCount}
  inventory:    ${inventoryCount}
  tags created: ${tagCount}
`);
  } finally {
    await client.end();
  }
}

module.exports = {
  slugify,
  inferGender,
  inferTags,
  randomInt,
  randomFloat,
  COLOR_PATTERNS,
  detectColorFromName,
  buildSyntheticVariants,
  main,
};

if (require.main === module) {
  main().catch((e) => {
    console.error("SEED FAILED:", e);
    process.exit(1);
  });
}
