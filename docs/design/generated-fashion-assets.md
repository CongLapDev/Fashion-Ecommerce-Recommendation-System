# Generated Fashion Assets Manifest — HCL Fashion Shop

Tài liệu quản lý và theo dõi các asset hình ảnh tạo mới cho storefront thời trang HCL Fashion Shop trong đợt Phase 9.5 Stabilization & UX Hardening.

---

## 1. Nguyên Tắc Thiết Kế & Art Direction

- **Định dạng file:** 100% WebP chuẩn (Magic bytes `RIFF` tại byte 0–3 và `WEBP` tại byte 8–11). Không đổi đuôi từ JPEG/PNG.
- **Phong cách:** Editorial thời trang Việt Nam hiện đại, sang trọng nhưng gần gũi và ứng dụng thực tế.
- **Bảng màu:** Forest Green (xanh rừng), Oatmeal (trắng ngà / be), Charcoal và Pale Stone (đá vôi sáng).
- **Mẫu:** Người mẫu Việt Nam trưởng thành, tỷ lệ cơ thể và thần thái tự nhiên, biểu cảm ấm áp, tự tin.
- **Trang phục:** Lấy loại sản phẩm và chất liệu đang có trong catalog hệ thống làm định hướng (Coolmax, cotton, đầm linen, chân váy midi...), sau đó tạo mới thành bộ ảnh editorial đồng nhất; không sao chép ảnh sản phẩm gốc.
- **Không sử dụng:** Chữ chèn trên ảnh, watermark, logo thương hiệu giả, hiệu ứng neon hoặc sàn diễn xa rời thực tế đời sống.

---

## 2. Bảng Thống Kê Asset Thực Tế (Verified True WebP)

| Tên Asset | Định Dạng Thực | Kích Thước (px) | Dung Lượng | SHA-256 Checksum |
|---|---|---|---|---|
| `auth-fashion-panel.webp` | WEBP | 1080×1440 | 53.8 KB | `2f359b3c85616f1578b55d49ff22295c7b1c1d4d6e44936bf23a5445de0f5c55` |
| `category-ao-so-mi-nam.webp` | WEBP | 900×1200 | 75.3 KB | `02ec4ee71103390714d99fbf9eb62d6e81bac6836c81256b73f52a6b076958eb` |
| `category-ao-thun-nam.webp` | WEBP | 900×1200 | 61.0 KB | `544690f654ab429ecdd2dde2dde88713ff751c6590465d69b866d92cb81bfde7` |
| `category-chan-vay.webp` | WEBP | 900×1200 | 71.2 KB | `e175b20274721af17a678c167af18d9267c9325b59c0964e91b9aa2f14a72063` |
| `category-dam-nu.webp` | WEBP | 900×1200 | 99.7 KB | `037b677954fd886381afb4ce719da8fff3c46c1e6c5c871c92f3cb0f54508d02` |
| `category-phu-kien-thoi-trang-nam.webp` | WEBP | 900×1200 | 250.2 KB | `afe605274db8d3d14e0936d689619e15318cb44748ac23b1a001050ad7d1dbd8` |
| `category-quan-dai-nam.webp` | WEBP | 900×1200 | 73.6 KB | `640ff572437d8ec41fab4ba112af5f40bda900514ab996001b4044cd8f8c9212` |
| `category-thoi-trang-nam.webp` | WEBP | 900×1200 | 94.3 KB | `8443fba7a07ca67b0f723f994d46af14b0041f169f58e06d00c91c21cf129b13` |
| `category-thoi-trang-nu.webp` | WEBP | 900×1200 | 87.4 KB | `88548d5a612c831a57a96e5c17ae4b6300da0e32c8766aca0db031662ba31475` |
| `home-hero-fashion-mobile.webp` | WEBP | 1080×1440 | 114.6 KB | `98ae150c3ffd07b6b1d6bfb34a027904c913e91ec4bbf233ebf1da75ec569bd0` |
| `home-hero-fashion.webp` | WEBP | 1920×1080 | 116.2 KB | `5f61c82b286b2135681e6ce1c67212d9687a8b87416a9890b1d1b56141d11f25` |

---

## 3. Fallback Hierarchy Cho Category Images

Khi hiển thị danh mục trên storefront, hệ thống tuân thủ thứ tự ưu tiên:
1. `category.imageUrl` từ cơ sở dữ liệu nếu có;
2. File generated theo slug: `/generated/category-{slug}.webp`;
3. Fallback riêng theo giới tính/loại sản phẩm (`/cat-men.jpg`, `/cat-women.jpg`, `/cat-skirts.jpg`, `/cat-accessories.jpg`).

Homepage ưu tiên đúng 8 slug có editorial asset trong bảng trên; nếu catalog thiếu một slug, danh mục khác được bổ sung để grid vẫn đủ tối đa 8 ô.
