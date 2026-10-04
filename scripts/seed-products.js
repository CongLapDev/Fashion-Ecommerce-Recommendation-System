/**
 * Seed products, variants, images, tags, và inventory vào DB.
 * Chạy SAU Phase 0 migration + seed-categories-brands.js.
 *
 * Cách chạy:
 *   node scripts/seed-products.js
 *
 * Thuộc tính:
 *   - Đọc crawled_products.json (output của crawl-tiki.js)
 *   - Upload ảnh local → Cloudinary (bắt buộc khi seed)
 *   - stock_item.qty = 1000 là giả — gán deterministic 10-200 theo SKU
 *   - Slugify tên → product slug; prefix slug brand/category để tránh trùng
 *   - gender suy luận từ parent category: "Thời trang nam"→MALE, "Thời trang nữ"→FEMALE, UNISEX cho女装/配饰
 *
 * ENV:
 *   DATABASE_URL        (bắt buộc)
 *   CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET (bắt buộc)
 */

const fs = require("fs");
const path = require("path");
const crypto = require("crypto");

const SCRIPT_DIR = __dirname;
require("dotenv").config({ path: path.join(SCRIPT_DIR, "../.env") });
const DATA_PATH = path.join(SCRIPT_DIR, "crawled_data/crawled_products.json");
const IMAGES_DIR = path.join(SCRIPT_DIR, "crawled_data/images");
const DATA = JSON.parse(fs.readFileSync(DATA_PATH, "utf-8"));

const DATABASE_URL = (process.env.DATABASE_URL || "").trim();

function databaseConfig() {
  try {
    const parsed = new URL(DATABASE_URL);
    if (parsed.protocol === "postgres:" || parsed.protocol === "postgresql:") return { connectionString: DATABASE_URL };
  } catch {
    // Fall through to the same DB_* fields used by Spring Boot.
  }
  return {
    host: process.env.DB_HOST || "localhost",
    port: Number(process.env.DB_PORT || 5432),
    database: process.env.DB_NAME || "fashion_ecommerce_db",
    user: process.env.DB_USERNAME || "fashion_user",
    password: process.env.DB_PASSWORD || "",
  };
}

const CLOUDINARY_FIELDS = {
  cloud_name: process.env.CLOUDINARY_CLOUD_NAME || "",
  api_key: process.env.CLOUDINARY_API_KEY || "",
  api_secret: process.env.CLOUDINARY_API_SECRET || "",
};

const REUSE_EXISTING_CLOUDINARY = /^(1|true|yes)$/i.test(
  process.env.CLOUDINARY_REUSE_EXISTING || "",
);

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

const DEMO_STOCK_BY_SKU = new Map([
  ["1004019161036", 0],
  ["1005700799521", 1],
  ["1011548835697", 5],
]);

function deterministicStock(sku) {
  const demoStock = DEMO_STOCK_BY_SKU.get(String(sku));
  if (demoStock !== undefined) return demoStock;
  const hash = crypto.createHash("sha256").update(String(sku)).digest();
  return 10 + (hash.readUInt32BE(0) % 191);
}

function randomFloat(min, max) {
  return Math.round((Math.random() * (max - min) + min) * 100) / 100;
}

function fitVariantLabel(value) {
  if (!value) return null;
  return String(value).split("(")[0].trim().slice(0, 20) || null;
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

async function ensureCloudinaryConfigured() {
  const hasFields = Object.values(CLOUDINARY_FIELDS).every(Boolean);
  if (!hasFields) {
    throw new Error("Cloudinary config is required: CLOUDINARY_CLOUD_NAME, CLOUDINARY_API_KEY, and CLOUDINARY_API_SECRET");
  }

  if (!ensureCloudinaryConfigured._lib) {
    try {
      const { v2 } = require("cloudinary");
      ensureCloudinaryConfigured._lib = v2;
      v2.config({ ...CLOUDINARY_FIELDS, secure: true });
      console.log("[seed] Cloudinary configured ✓");
    } catch (error) {
      throw new Error(`Cloudinary dependency/config failed: ${error.message}`);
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
    return { url: res.secure_url, publicId: res.public_id };
  } catch (e) {
    throw new Error(`Cloudinary upload failed for ${publicId}: ${e.message}`);
  }
}

function cloudinaryPublicIdForImage(productCode, imageIndex) {
  return `hcl-fashion/products/${productCode}_${imageIndex + 1}`;
}

function expectedCloudinaryPublicIds(data = DATA) {
  return data.flatMap((product) =>
    (product.images || []).map((_, imageIndex) =>
      cloudinaryPublicIdForImage(product.productCode, imageIndex),
    ),
  );
}

async function loadExistingCloudinaryAssets(prefix = "hcl-fashion/products/") {
  const cld = ensureCloudinaryConfigured._lib;
  if (!cld) throw new Error("Cloudinary is not configured");

  const assets = new Map();
  let nextCursor;
  do {
    const result = await cld.api.resources({
      type: "upload",
      resource_type: "image",
      prefix,
      max_results: 500,
      next_cursor: nextCursor,
    });
    for (const resource of result.resources || []) {
      assets.set(resource.public_id, {
        url: resource.secure_url,
        publicId: resource.public_id,
      });
    }
    nextCursor = result.next_cursor;
  } while (nextCursor);

  return assets;
}

function cloudinaryPublicIdFromUrl(imageUrl) {
  try {
    const pathname = decodeURIComponent(new URL(imageUrl).pathname);
    const match = pathname.match(/\/image\/upload\/(?:[^/]+\/)*v\d+\/(.+)\.[a-z0-9]+$/i);
    return match?.[1] || null;
  } catch {
    return null;
  }
}

async function backfillCloudinaryPublicIds(client) {
  const result = await client.query(
    "SELECT id, image_url FROM product_images WHERE cloudinary_public_id IS NULL",
  );
  let updated = 0;
  for (const row of result.rows) {
    const publicId = cloudinaryPublicIdFromUrl(row.image_url);
    if (!publicId) continue;
    await client.query(
      "UPDATE product_images SET cloudinary_public_id = $1 WHERE id = $2",
      [publicId, row.id],
    );
    updated++;
  }
  return updated;
}

async function deleteFromCloudinary(publicId) {
  const cld = ensureCloudinaryConfigured._lib;
  if (!cld || !publicId) return;
  await cld.uploader.destroy(publicId, { resource_type: "image", invalidate: true });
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
  let existingCloudinaryAssets = null;
  if (REUSE_EXISTING_CLOUDINARY) {
    existingCloudinaryAssets = await loadExistingCloudinaryAssets();
    const expectedPublicIds = expectedCloudinaryPublicIds();
    const missingPublicIds = expectedPublicIds.filter(
      (publicId) => !existingCloudinaryAssets.has(publicId),
    );
    if (missingPublicIds.length > 0) {
      throw new Error(
        `Cloudinary reuse preflight failed: ${missingPublicIds.length} assets missing; first missing: ${missingPublicIds[0]}`,
      );
    }
    console.log(
      `[seed] Reusing ${expectedPublicIds.length} existing Cloudinary assets; uploads disabled`,
    );
  }
  const client = new pg.Client(databaseConfig());
  await client.connect();
  console.log(`Connected to DB`);

  const uploadedPublicIds = [];

  try {
    await client.query("BEGIN");
    const publicIdsBackfilled = await backfillCloudinaryPublicIds(client);
    console.log(`[seed] Backfilled ${publicIdsBackfilled} Cloudinary public IDs`);
    let productCount = 0;
    let productSkipped = 0;
    let variantCount = 0;
    let imageCount = 0;
    let inventoryCount = 0;
    let tagCount = 0;
    const runSlugs = new Set();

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

      const baseSlug = slugify(p.slug || p.name);
      let slug = baseSlug;
      if (runSlugs.has(slug)) {
        slug = `${baseSlug}-${p.tikiProductId}`.slice(0, 350);
      }
      runSlugs.add(slug);
      const existingProduct = await client.query(
        "SELECT id FROM products WHERE slug = $1",
        [slug],
      );
      if (existingProduct.rows.length > 0) {
        productSkipped++;
        continue;
      }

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

      // ── insert product (slug ổn định cho phép chạy lại an toàn) ──
      const gender = inferGender(
        p.category?.parentName || "",
        p.category?.name || "",
      );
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
        const expectedPublicId = cloudinaryPublicIdForImage(p.productCode, i);
        const existingAsset = existingCloudinaryAssets?.get(expectedPublicId);
        // img.path là absolute path của máy đã crawl → resolve lại theo máy hiện tại
        let imageUrl = img.file
          ? path.join(IMAGES_DIR, p.productCode, img.file)
          : null;

        if (!existingAsset && (!hasCloudinary || !imageUrl || !fs.existsSync(imageUrl))) {
          throw new Error(`Missing local image for ${p.productCode} index ${i}`);
        }
        const storedImage = existingAsset ||
          (await uploadToCloudinary(
            imageUrl,
            "products",
            `${p.productCode}_${i + 1}`,
          ));
        if (!existingAsset) uploadedPublicIds.push(storedImage.publicId);

        await client.query(
          `INSERT INTO product_images (id, product_id, image_url, cloudinary_public_id, sort_order, is_primary)
           VALUES (gen_random_uuid(), $1, $2, $3, $4, $5)`,
          [productId, storedImage.url, storedImage.publicId, i, i === 0],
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
            fitVariantLabel(v.size),
            fitVariantLabel(v.color),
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
        const stockQty = deterministicStock(v.sku);
        await client.query(
          `INSERT INTO inventory (id, variant_id, quantity, reserved_quantity)
           VALUES (gen_random_uuid(), $1, $2, 0)
           ON CONFLICT (variant_id) DO UPDATE
           SET quantity = EXCLUDED.quantity,
               reserved_quantity = EXCLUDED.reserved_quantity`,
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
              fitVariantLabel(v.size),
              fitVariantLabel(v.color),
              v.color_hex,
              v.price,
              v.original_price,
              v.image_url,
              v.is_active ?? true,
            ],
          );
          const variantId = varRes.rows[0].id;
          variantCount++;

          const stockQty = deterministicStock(v.sku);
          await client.query(
            `INSERT INTO inventory (id, variant_id, quantity, reserved_quantity)
             VALUES (gen_random_uuid(), $1, $2, 0)
             ON CONFLICT (variant_id) DO UPDATE
             SET quantity = EXCLUDED.quantity,
                 reserved_quantity = EXCLUDED.reserved_quantity`,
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
  products skipped: ${productSkipped}
  variants:     ${variantCount}
  images:       ${imageCount}
  inventory:    ${inventoryCount}
  tags created: ${tagCount}
 `);
    await client.query("COMMIT");
  } catch (error) {
    await client.query("ROLLBACK");
    console.error(`[seed] DB transaction failed; deleting ${uploadedPublicIds.length} uploaded Cloudinary assets`);
    const cleanup = await Promise.allSettled(uploadedPublicIds.map(deleteFromCloudinary));
    const cleanupFailed = cleanup.filter((result) => result.status === "rejected").length;
    if (cleanupFailed > 0) console.error(`[seed] ${cleanupFailed} Cloudinary assets could not be cleaned up`);
    throw error;
  } finally {
    await client.end();
  }
}

module.exports = {
  slugify,
  inferGender,
  inferTags,
  randomInt,
  deterministicStock,
  randomFloat,
  COLOR_PATTERNS,
  detectColorFromName,
  buildSyntheticVariants,
  fitVariantLabel,
  cloudinaryPublicIdFromUrl,
  cloudinaryPublicIdForImage,
  expectedCloudinaryPublicIds,
  loadExistingCloudinaryAssets,
  backfillCloudinaryPublicIds,
  ensureCloudinaryConfigured,
  uploadToCloudinary,
  deleteFromCloudinary,
  main,
  databaseConfig,
};

if (require.main === module) {
  main().catch((e) => {
    console.error("SEED FAILED:", e);
    process.exit(1);
  });
}
