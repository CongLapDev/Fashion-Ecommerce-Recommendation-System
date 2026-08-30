/**
 * Tải lại ảnh sản phẩm từ Tiki CDN dựa trên crawled_products.json.
 *
 * Dùng khi: clone repo trên máy mới (ảnh không được commit vì nặng 632MB).
 * JSON đã lưu sourceUrl của từng ảnh nên tái tạo lại đúng bộ ảnh cũ.
 *
 * Chạy: node scripts/download-images.js
 * Bỏ qua file đã tồn tại → chạy lại nhiều lần an toàn (idempotent).
 */

const fs = require("fs");
const path = require("path");

const SCRIPT_DIR = __dirname;
const DATA_PATH = path.join(SCRIPT_DIR, "crawled_data/crawled_products.json");
const IMAGES_DIR = path.join(SCRIPT_DIR, "crawled_data/images");
const UA =
  "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36";

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function main() {
  const DATA = JSON.parse(fs.readFileSync(DATA_PATH, "utf-8"));

  let skipped = 0;
  let downloaded = 0;
  let failed = 0;
  const total = DATA.reduce((s, p) => s + (p.images?.length || 0), 0);

  for (const p of DATA) {
    const productDir = path.join(IMAGES_DIR, p.productCode);
    fs.mkdirSync(productDir, { recursive: true });

    for (const img of p.images || []) {
      const dest = path.join(productDir, img.file);
      if (fs.existsSync(dest) && fs.statSync(dest).size > 10 * 1024) {
        skipped++;
        continue;
      }
      try {
        const res = await fetch(img.sourceUrl, { headers: { "User-Agent": UA } });
        if (!res.ok) {
          failed++;
          continue;
        }
        const buf = Buffer.from(await res.arrayBuffer());
        fs.writeFileSync(dest, buf);
        downloaded++;
        await sleep(120);
      } catch {
        failed++;
      }
      process.stdout.write(
        `\r  ${downloaded + skipped + failed}/${total} — tải ${downloaded}, có sẵn ${skipped}, lỗi ${failed}`,
      );
    }
  }

  console.log(`\n\nXong: ${downloaded} tải mới · ${skipped} đã có · ${failed} lỗi`);
  if (failed > 0) {
    console.log("Ảnh lỗi thường do CDN đã xoá — chạy lại script để thử tiếp.");
  }
}

if (require.main === module) {
  main().catch((e) => {
    console.error("DOWNLOAD FAILED:", e);
    process.exit(1);
  });
}
