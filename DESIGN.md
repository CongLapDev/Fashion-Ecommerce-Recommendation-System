---
version: "1.3"
updated: "2026-10-17"
name: HCL Fashion Commerce
description: >
  Ngôn ngữ thị giác editorial phẳng, lấy cảm hứng từ phong cách thời trang đương đại Việt Nam.
  Ưu tiên ảnh sản phẩm thật, bố cục gọn gàng, typography thuần sans-serif hỗ trợ tiếng Việt hoàn chỉnh.
  Dùng cho cả storefront (khách hàng) và admin panel.

# ── DESIGN TOKENS ──────────────────────────────────────────────────
colors:
  # Gam màu thực tế đang dùng trong index.css @theme
  primary: "#3f5a3c"          # xanh rừng đậm — nav, action chính (HCL identity)
  primary-dark: "#324a30"     # hover của primary
  primary-soft: "#e7eee3"     # nền nhạt, fill badge/tag
  sage: "#8bbd78"             # sage-green accent: border hairline, icon — KHÔNG dùng làm nền section lớn
  earth: "#8a6d3f"            # màu đất — dùng tiết chế
  accent: "#b54835"           # đỏ gạch — eyebrow, promotion, rating sao (HCL identity)
  burgundy: "#6e2e34"         # tối hơn accent
  canvas: "#faf8f4"           # nền trang chính (HCL identity)
  panel: "#f3efe7"            # nền card / panel / hero section
  line: "#dfd7c9"             # border
  ink: "#29261f"              # text chính — GIÁ SẢN PHẨM phải dùng ink, không dùng primary
  muted: "#6f675b"            # text phụ / label

typography:
  # Cập nhật ngày 2026-10-08: Thống nhất toàn bộ storefront sang font sans-serif Be Vietnam Pro
  # Loại bỏ Cormorant Garamond serif nhằm tối ưu hiển thị dấu tiếng Việt và chuẩn hóa thương hiệu hiện đại.
  fontFamily: "Be Vietnam Pro"
  weights: [400, 500, 600, 700]
  display:
    fontFamily: "Be Vietnam Pro"
    fontWeight: 700          # bold / extra-bold cho heading editorial
    letterSpacing: "-0.02em"
    usage: "h1/h2/h3/h4 editorial — thuần sans-serif, tạo hierarchy bằng size, weight và tracking"
  body:
    fontFamily: "Be Vietnam Pro"
    fontWeight: 400–600
    usage: "Body text, label, form, table, button"
  eyebrow:
    fontFamily: "Be Vietnam Pro"
    fontSize: "12px"
    fontWeight: 700
    letterSpacing: "0.10em"
    textTransform: uppercase
    color: "{colors.accent}"
    usage: "Label nhỏ phía trên headline section — tối đa 1 per 3 sections"

rounded:
  # HỆ THỐNG NÀY PHẲNG — ảnh sản phẩm KHÔNG bo góc
  image: "0px"          # ảnh, khung ảnh product card
  control: "4–6px"      # input, select, filter
  modal: "8px"          # modal, panel admin
  pill: "999px"         # badge status, color swatch

spacing:
  # Tailwind scale, đơn vị rem
  section-y-mobile: "3.5rem"    # py-14
  section-y-desktop: "5rem"     # lg:py-20
  card-gap-x: "1rem–1.5rem"    # gap-x-4 / lg:gap-x-6
  card-gap-y: "2.5rem"          # gap-y-10

# ── ANIMATION TOKENS ────────────────────────────────────────────────
animation:
  # Easing chuẩn editorial (ease-out-expo)
  ease-editorial: "cubic-bezier(0.16, 1, 0.3, 1)"
  # Easing ảnh (smooth zoom/crossfade)
  ease-image: "cubic-bezier(0.25, 0.1, 0.25, 1)"
  # Easing quick-add slide-up
  ease-slide: "cubic-bezier(0.16, 1, 0.3, 1)"

  durations:
    crossfade: "450ms"          # image swap opacity
    zoom: "700ms"               # scale ảnh khi hover
    quick-add-slide: "300ms"    # translateY nút thêm nhanh
    quick-add-fade: "250ms"     # opacity nút thêm nhanh
    scroll-reveal: "650ms"      # reveal-item card
    scroll-reveal-hero: "800ms" # reveal-item section/hero
    marquee: "50s"              # announcement bar loop

  scroll-reveal:
    initial: "opacity 0, translateY 24px"
    final: "opacity 1, translateY 0"
    threshold: "0.15"
    stagger: "100ms per item, tối đa 500ms"

# ── COMPONENTS ──────────────────────────────────────────────────────
components:
  product-card:
    imageRatio: "3/4"
    imageRadius: "0px"
    imageShadow: "none"
    primaryImgBehavior: "opacity 1, z-index 1"
    secondaryImgBehavior: >
      Lazy-load src chỉ khi onMouseEnter lần đầu.
      Trên thiết bị chuột (hover:hover): crossfade 450ms.
      Trên touch: ẩn hoàn toàn (không swap).
    quickAddLabel: "Thêm nhanh +"   # TIẾNG VIỆT — không dùng "Quick Add"
    quickAddBehavior:
      touch: "Hiển thị tĩnh, opacity 0.72, không slide"
      pointer: "ẩn (translateY 100%), slide lên khi hover 300ms"

  announcement-bar:
    type: "marquee liên tục"
    technique: "translateX animation (KHÔNG dùng margin)"
    speed: "50s/vòng"
    behavior: "dừng khi hover/focus (trợ năng)"

  category-card:
    zoom: "scale 1 → 1.05 khi hover, 700ms"
    technique: "overflow:hidden + .zoom-wrap"
    condition: "chỉ trên (hover:hover) and (pointer:fine)"

  hero-section:
    revealDuration: "800ms"
    revealEasing: "{animation.ease-editorial}"
---

# HCL Fashion — Ngôn ngữ Thị giác

> **Phong cách tham chiếu:** wearsubset.com — editorial phẳng, ảnh chính, breathing room.
> **Đồng bộ source:** 2026-10-17; token implementation: frontend/src/index.css và App.css. Quy tắc thiết kế không phải bằng chứng mọi màn đã được kiểm a11y.

---

## Nguyên tắc cốt lõi

1. **Ảnh sản phẩm là trung tâm.** Giao diện phục vụ ảnh, không cạnh tranh với ảnh.
2. **Hệ thống phẳng hoàn toàn.** Không đổ bóng, không gradient trang trí, không glassmorphism.
3. **Không bo góc ảnh.** `border-radius: 0` cho mọi ảnh sản phẩm và khung ảnh.
4. **Animation thở.** Mọi hiệu ứng phải chậm rãi, mượt, editorial — không bounce, không flashy.
5. **Thiết bị cảm ứng là ngang hàng.** Hover-effect quan trọng (image swap, quick-add) phải có fallback touch phù hợp.
6. **Ngôn ngữ thuần Việt.** Mọi label user-facing: "Thêm nhanh +", "Xem chi tiết", "Lọc sản phẩm"…

---

## Màu sắc

| Token | Hex | Vai trò |
|---|---|---|
| `--color-primary` | `#3f5a3c` | Navigation, action chính, wordmark |
| `--color-primary-dark` | `#324a30` | Hover của primary |
| `--color-primary-soft` | `#e7eee3` | Nền nhạt, badge |
| `--color-sage` | `#8bbd78` | Accent border/icon, không nền section lớn |
| `--color-accent` | `#b54835` | Eyebrow, promotion, lỗi |
| `--color-canvas` | `#faf8f4` | Nền trang chính |
| `--color-panel` | `#f3efe7` | Nền card, skeleton |
| `--color-line` | `#dfd7c9` | Border, divider |
| `--color-ink` | `#29261f` | Text chính |
| `--color-muted` | `#6f675b` | Text phụ, label |

**Quy tắc màu:**
- Không thêm màu mới khi chưa cập nhật token vào `index.css @theme`.
- Không truyền thông tin quan trọng (stock, lỗi, trạng thái) chỉ bằng màu sắc.
- Không dùng gradient trang trí. Không dùng teal `#145C5A` cũ (đã thay bằng `#3f5a3c`).

---

## Kiểu chữ

- **Display và body:** Be Vietnam Pro, self-hosted @fontsource 400/500/600/700; cùng system fallback.
- **h1/h2:** 700, tracking -0.02em; **h3/h4:** 600.
- **Eyebrow:** Be Vietnam Pro 700 uppercase, tracking 0.10em, màu accent.
- Inter/Cormorant/Manrope không còn là font implementation hiện tại.

---

## Layout

- Max-width: `max-w-7xl` (1280px), padding ngang 20px mobile / 24px desktop.
- Product grid: `grid-cols-2 md:grid-cols-3 lg:grid-cols-4`, `gap-x-4 gap-y-10`.
- Aspect ratio ảnh sản phẩm: `3/4` cố định — không thay đổi.
- Không dùng floating card lồng trong card khác.

---

## Animation — Quy tắc bắt buộc

### Hover effects (image swap, zoom, quick-add)

```
@media (hover: hover) and (pointer: fine) { ... }
```

**PHẢI** bọc trong media query này. Không áp dụng `:hover` đơn thuần cho hành vi chức năng.

### Touch fallback

| Hiệu ứng | Pointer device | Touch device |
|---|---|---|
| Image crossfade | ✅ crossfade 450ms | ❌ không swap — giữ ảnh chính |
| Image zoom | ✅ scale 1.04 | ❌ không zoom |
| Nút "Thêm nhanh +" | Ẩn → slide lên khi hover | Hiển thị tĩnh, opacity 72% |

### Ảnh phụ — lazy-src

Không load src ảnh phụ khi render. Gán src lần đầu khi `onMouseEnter`. Dùng `fetchPriority="low"` để không tranh băng thông với ảnh chính.

### Scroll reveal

- Class: `.reveal-item` + hook `useScrollReveal`
- Stagger: `--reveal-delay: N * 100ms`, tối đa 500ms (index ≤ 5)
- Threshold IntersectionObserver: `0.15`
- Initial: `opacity 0, translateY 24px` → Final: `opacity 1, translateY 0`

### Easing chuẩn

| Tình huống | Easing |
|---|---|
| Scroll reveal, slide-up | `cubic-bezier(0.16, 1, 0.3, 1)` (ease-out-expo) |
| Image zoom, crossfade | `cubic-bezier(0.25, 0.1, 0.25, 1)` |
| Marquee bar | `linear` (chỉ trường hợp này) |

### Accessibility

- `prefers-reduced-motion: reduce` → tắt toàn bộ animation, marquee dừng.
- `will-change: transform, opacity` chỉ đặt trên phần tử thực sự animate.

---

## Components

### Logo thương hiệu

- Logo hiển thị: `frontend/public/brand/hcl-fashion-logo.png`, nền trong suốt, giữ biểu tượng xanh đã duyệt. Bản JPG nền kem được giữ làm ảnh gốc.
- Dùng `BrandLogo` cho header/footer storefront, khung xác thực, tài khoản và sidebar quản trị; giữ tên HCL FASHION cạnh ảnh để nhận diện rõ và cung cấp tên truy cập cho liên kết.
- Kích thước ảnh: header 40–48px, footer 64px, xác thực 64–80px, quản trị 40px. Giữ tỷ lệ vuông; không kéo giãn hoặc cắt hình. Trên nền tối của khung xác thực, tài khoản và quản trị, dùng CSS filter để hiển thị cùng biểu tượng màu trắng; không thêm ô nền hoặc viền.
- Favicon dùng `frontend/public/brand/hcl-fashion-icon-32.png`; biểu tượng màn hình chính dùng `hcl-fashion-icon-180.png`, xuất từ `hcl-fashion-favicon.png`: biểu tượng sáng trên nền xanh, cắt sát để dễ đọc ở 16–32px. Logo trong giao diện giữ nền trong suốt. Các câu văn, bản quyền và nội dung sản phẩm giữ dạng văn bản.

### Product Card

- Ảnh: `aspect-[3/4]`, `object-fit: cover`, `border-radius: 0`, không shadow.
- Dual image: primary + secondary absolute-stacked. Secondary lazy-load.
- Nút: **"Thêm nhanh +"** (tiếng Việt). Trên touch: hiển thị tĩnh.
- Scroll reveal: `reveal-item` với stagger delay.

### Announcement Bar

- Marquee liên tục dùng `translateX` animation.
- Không dùng `margin-left` hay `left` animation (gây jank).
- Dừng khi hover/focus (trợ năng).

### Category Card / Hero

- Zoom `scale(1.05)` khi hover, bọc trong `.zoom-wrap` có `overflow: hidden`.
- Chỉ bật trên `(hover: hover) and (pointer: fine)`.

---

## Khung quản trị HCL Fashion

- Sidebar desktop rộng 240px, cố định toàn chiều cao viewport, nền `primary` (#3f5a3c).
- Logo và topbar cao 64px; topbar trắng, chữ `ink`, viền dưới `line`; nội dung nền `canvas`.
- Menu sidebar cuộn riêng, footer chứa Xem cửa hàng / Đăng xuất luôn ở chân khung.
- Dưới 1024px dùng drawer có overlay, khóa cuộn nền, bẫy focus, Escape và trả focus về nút mở.
- Avatar tròn 36px, tên thật và nhãn Quản trị viên; ảnh rỗng/hỏng dùng chữ cái đầu.
- Nút tìm kiếm tối đa 384px mở palette bằng click/gõ hoặc Ctrl+K/Cmd+K; trên mobile thu thành nút kính lúp 40px. Chuông 40px dùng badge `accent`, số lớn hiển thị 99+.
- Sidebar dùng cùng state thông báo chưa đọc với chuông: Đơn hàng/Hoàn hàng/Đánh giá/Tồn kho. Badge viên thuốc cao 18px, chữ 11px semibold, padding ngang 8px; lần lượt amber/orange/sky/rose với nền 20%, viền 30%, chữ mức 200. Số 0 ẩn; trên 99 hiển thị 99+. Không dùng số yêu cầu nghiệp vụ chờ xử lý hoặc ký hiệu tải/lỗi làm badge. Chuyển động 200ms, tôn trọng reduced motion.
- Palette tìm kiếm nền trắng, viền `line`, bo 8px, rộng tối đa 720px; mobile dưới 640px dùng dialog toàn màn hình. Kết quả nhóm Sản phẩm / Đơn hàng / Người dùng, mỗi nhóm tối đa 5; highlight bàn phím dùng nền `primary-soft`.
- Panel thông báo rộng tối đa 400px, giới hạn theo viewport; header/filter cố định, danh sách cuộn riêng; nền trắng, viền `line`, bo 8px. Mobile neo trong khung topbar với lề 12px.
- Thông báo chưa đọc dùng nền `primary-soft` nhạt và chấm `primary`; bộ lọc có trạng thái được chọn, không tự đánh dấu đọc khi mở panel.
- Giữ `--admin-topbar-height: 64px` để thanh lưu sản phẩm sticky không bị topbar che.
- Trạng thái focus trên nền sidebar dùng viền trắng; chuyển động drawer tắt khi reduced motion.

## Lỗi thiết kế cần tránh

- ❌ Hướng dẫn dùng lại font Cormorant/Inter/Manrope thay cho Be Vietnam Pro hiện hành.
- ❌ Màu primary teal `#145C5A` (đã thay bằng xanh rừng `#3f5a3c`).
- ❌ Bo góc ảnh sản phẩm (editorial flat = `border-radius: 0`).
- ❌ Đổ bóng card sản phẩm (`box-shadow: none`).
- ❌ Hover effect quan trọng không có fallback touch.
- ❌ Label tiếng Anh cho user-facing button ("Quick Add", "View Detail"…).
- ❌ Gradient trang trí, glassmorphism, blob.
- ❌ Animation bounce hoặc elastic.
- ❌ Load toàn bộ ảnh phụ ngay khi render grid (phải lazy-src).
- ❌ Dùng `bg-sage` làm nền section lớn — sage (#8bbd78) là accent xanh lá, chỉ dùng cho border/icon.
- ❌ Dùng `text-primary` cho giá sản phẩm — giá phải dùng `text-ink`.
- ❌ Cart badge border-radius > 2px (badges phải gần vuông theo Subset spec).
- ❌ Eyebrow/microlabel tracking > 0.10em (0.18em là quá rộng).

---

*Phiên bản đồng bộ 1.3 — 2026-10-17: prose và front-matter thống nhất với Be Vietnam Pro/sage hiện tại; không đổi UI/token code.*
