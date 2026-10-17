# Generated Fashion Assets Manifest — HCL Fashion Shop

Manifest asset storefront; rà soát filesystem/source ngày 17/10/2026. Bộ Phase 9.5 WebP bên dưới vẫn tồn tại; hiện có thêm sáu PNG cutout, không phải toàn bộ generated đều WebP.

---

## 1. Nguyên Tắc Thiết Kế & Art Direction

- **Bộ WebP Phase 9.5:** định dạng WebP như lần xác minh gốc; bộ cutout mới dùng PNG. Không đổi đuôi ảnh để giả định dạng. Hash/size đối chiếu lại ngày 17/10; không coi việc hash trùng là browser smoke mới.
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
1. Với sáu slug được Home chọn: CATEGORY_CUTOUTS trong HomePage.tsx trước;
2. category.imageUrl nếu không có cutout;
3. getCategoryFallback theo slug; nhánh onError dùng fallback đã có trong component.

Home hiện ưu tiên sáu slug cố định và chỉ giữ slug tìm thấy trong catalog, không tự bù đủ tám ô. Các WebP cũ vẫn là asset tồn tại, không có nghĩa mọi asset đều đang được Home tham chiếu.

## 4. PNG cutout hiện hành

SHA-256 và byte size được đọc lại từ frontend/public/generated ngày 17/10/2026.

| File | Bytes | SHA-256 |
|---|---:|---|
| category-accessories-cutout.png | 115511 | cc28d6f92cfab1e6a157752496cc34e8e17ec72f725179f512f4f06ded2a94f1 |
| category-dress-cutout.png | 94296 | cf27c52b05107f7d96cdfe675bd1e7077b7fda7cc6d9bd433c5d93ecf6ea82ce |
| category-shirt-cutout.png | 137678 | 8a8e958b5af20da03a737eda901d709af836c2e2db9714c247ffe8684a889581 |
| category-skirt-cutout.png | 105259 | 9569963e181751a8ae111ca246aecc00bf1d3c25952fa0a8f7cd6b4588dfbe30 |
| category-trousers-cutout.png | 93453 | c5d4556b5ec3b9cabe32387bc588bdf064c68f6a693cc69bee4dc20a8ca7b3ad |
| category-tshirt-cutout.png | 93221 | cdfac0eab2016ae806d0e66685f0dbfa2c90d0e5aee062fd64a7feca54ceeffd |
