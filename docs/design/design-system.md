# HCL Fashion — Design System

> **Ngôn ngữ thị giác:** hiện đại nhưng mang chất Việt Nam — **ấm, gần gũi, đáng tin cậy**.
> **Phiên bản:** 1.0 (thay thế baseline teal cũ ở `DESIGN.md` root)
>
> Nguồn cảm hứng tổng hợp từ các thương hiệu thời trang Việt (Canifa, Coolmate, Routine, Owen & Aristino, IVY moda, NEM Fashion) — **không sao chép 1:1** bất kỳ thương hiệu nào, chỉ rút tinh thần chung rồi tự phối thành một bộ nhận diện riêng, thống nhất.

---

## 1. Tinh thần thiết kế (Design Principles)

| Nguyên tắc | Diễn giải |
|-----------|-----------|
| **Ấm & gần gũi** | Tông màu đất/thiên nhiên thay vì xanh công nghiệp; texture và surface phủ màu ấm. Tránh tông lạnh/lạnh lùng kiểu phương Tây. |
| **Sạch, tối giản nhưng không lạnh lùng** | Bố cục gọn, white space nhiều, ít chi tiết trang trí — nhưng giữ chất liệu ấm (surface mộc, border nhẹ, bo góc vừa phải) để vẫn có hồn. |
| **Một hệ thống, cả hai dòng sản phẩm** | Cùng một palette/token thể hiện được cả basic (áo thun, jeans) lẫn formal (sơ mi, đầm) — không tách 2 bộ nhận diện. Formal/công sở dùng surface trung tính mộc hơn, ít accent; basic dùng nhiều màu ấm hơn. |
| **Cá nhân hóa là trung tâm** | Giao diện dành quỹ đạo nổi bật cho Recommendation (homepage + PDP) theo use case đã chốt: Guest/cold-start nhận `rec:trending`, Customer nhận personalized. |
| **Đáng tin cậy** | Phân cấp rõ, trạng thái semantic minh bạch, đối xứng tôn trọng tiền/giá/trạng thái đơn hàng. |

---

## 2. Bảng màu (Color Palette)

### 2.1 Lựa chọn màu chủ đạo — và lý do

**Primary = Xanh rêu trầm (moss green) `#3F5A3C`.**

Lý do chọn xanh rêu thay vì nâu/đất hoặc đỏ đô:

- **Tông ấm, thuần Việt:** gợi cánh đồng lúa, lá, chè, cây xanh đồng quê — đúng tinh thần "ấm, đáng tin cậy, chất Việt", không bị tông lạnh/công nghiệp.
- **Không dull như nâu thuần:** nâu/be làm primary dễ thiếu sức sống và khó cho accent (vàng/đỏ) bật lên. Xanh rêu vẫn trầm, lịch, nhưng đủ "sống" để làm brand color.
- **Trung lập theo giới/độ tuổi:** dùng được cho cả nam/nữ, đời thường lẫn công sở — phù hợp việc gộp mọi dòng sản phẩm vào một hệ thống. (Đỏ đô thiên nữ, lịch lãm hơn → chỉ làm accent.)
- **Tương phản tốt:** đủ tối để chữ trắng trên primary đạt WCAG AA, dễ tạo scale hover/disabled.

Với scale nhẹ nhàng hơn (hero, section nền) dùng variant sáng `sage`.

### 2.2 Bảng màu chính

| Vai trò | Token | Hex | Dùng cho |
|---------|-------|-----|----------|
| **Primary** | `--hcl-primary` | `#3F5A3C` | Navigation, button chính, link, control đang chọn |
| Primary hover | `--hcl-primary-600` | `#324A30` | Hover/focus của primary |
| Primary light | `--hcl-primary-100` | `#E7EEE3` | Badge nền nhẹ, section highlight |
| Sage (nền nhạt) | `--hcl-sage-50` | `#F1F4EC` | Nền hero, vùng nhấn nhẹ giữa các section |
| **Secondary** | `--hcl-secondary` | `#8A6D3F` | Nâu đất — khung trang trọng cho dòng công sở nam/nữ, secondary action bổ sung |
| **Accent** | `--hcl-accent` | `#B54835` | Sale badge, CTA sale, coupon, điểm nhấn khuyến mãi |
| Accent hover | `--hcl-accent-600` | `#913929` | Hover của accent |
| **Accent 2 (đỏ đô trầm)** | `--hcl-burgundy` | `#6E2E34` | Điểm nhấn công sở nữ/thanh lịch, tag "Mới", một số CTA formal |

### 2.3 Neutral scale (surface & text)

| Token | Hex | Dùng cho |
|-------|-----|----------|
| `--hcl-surface` | `#FFFFFF` | Nền chính / card |
| `--hcl-surface-warm` | `#FAF8F4` | Nền trang ấm (không trắng tinh — tránh lạnh lùng) |
| `--hcl-surface-subtle` | `#F3EFE7` | Khối mộc, panel, mảng màu nhẹ |
| `--hcl-surface-strong` | `#E5DED2` | Border mạnh, pills, input nền |
| `--hcl-border` | `#DFD7C9` | Border chung |
| `--hcl-text` | `#29261F` | Text chính (đen ấm, không đen tinh) |
| `--hcl-text-secondary` | `#5C554A` | Text phụ |
| `--hcl-text-muted` | `#8A8275` | Text mờ, placeholder |

### 2.4 Semantic colors

| Token | Hex | Dùng cho |
|-------|-----|----------|
| `--hcl-success` | `#2F6B46` | Còn hàng, đơn thành công, thanh toán OK |
| `--hcl-warning` | `#9A6A07` | Hết hàng gần, low stock, cảnh báo |
| `--hcl-error` | `#B3261E` | Lỗi, hết hàng, hủy đơn |
| `--hcl-info` | `#1D6FD6` | Thông tin chung |

> **Nguyên tắc:** trạng thái không bao giờ truyền tải chỉ bằng màu — luôn kèm text (VD: "Còn 3 sản phẩm" + badge màu warning). WCAG AA cho text.

### 2.5 Quy tắc dùng màu

- Storefront nền dùng `surface-warm`; card dùng `surface` trắng để sản phẩm nổi.
- **Accent đỏ gạch chỉ dùng cho cú CTA bán hàng / sale** — không phủ toàn trang, giữ sự tiết chế (đúng tinh thần Coolmate/Canifa).
- Formal/công sở: ưu tiên primary + secondary + neutral + ít accent; basic/đời thường có thể nhiều accent và màu ấm hơn.
- Không dùng gradient, blob trang trí, glass effect, palette bị một hue chi phối.

---

## 3. Typography

### 3.1 Font

- **Heading:** **Be Vietnam Pro** (Google Fonts, hỗ trợ tiếng Việt có dấu xuất sắc, hiện đại, gọn). Dùng cho H1–H4.
- **Body/UI:** **Inter** (dễ đọc, hỗ trợ tiếng Việt tốt). Dùng cho body, form, table, dữ liệu Admin.
- Fallback: `Inter, 'Be Vietnam Pro', system-ui, -apple-system, sans-serif`.

> Cả hai font hỗ trợ tiếng Việt đầy đủ dấu (̣́̀̉̃ + ă/â/đ/ê/ô/ơ/ư). Số tiền dùng **tabular-numeral** (font-feature `tnum`) để cột giá thắng hàng.

### 3.2 Type scale

| Token | Font | Size | Weight | Line-height | Dùng cho |
|-------|------|------|--------|-------------|----------|
| `display` | Be Vietnam Pro | 44–48px | 700 | 1.15 | Hero trang chủ, campaign title (storefront hero — **không** dùng trong card/admin) |
| `h1` | Be Vietnam Pro | 32px | 700 | 1.2 | Tiêu đề trang (PDP, Category, Checkout) |
| `h2` | Be Vietnam Pro | 26px | 700 | 1.25 | Section title |
| `h3` | Be Vietnam Pro | 22px | 650 | 1.3 | Card title lớn, recommendation section |
| `h4` | Be Vietnam Pro | 18px | 650 | 1.3 | Tên sản phẩm, sub-heading |
| `body-lg` | Inter | 18px | 400 | 1.55 | Giới thiệu, mô tả dài |
| `body-md` | Inter | 16px | 400 | 1.5 | Nội dung mặc định, input |
| `body-sm` | Inter | 14px | 400 | 1.45 | Mô tả phụ, meta |
| `label-md` | Inter | 14px | 600 | 1.3 | Button, menu, label, giá |
| `label-sm` | Inter | 12px | 600 | 1.3 | Badge, caption, tax |
| `caption` | Inter | 12px | 400 | 1.3 | Chú thích, note pháp lý, placeholder |

> Cỡ chữ không scale liên tục theo viewport — dùng media query breakpoint. Tên sản phẩm dài clamp số dòng (line-clamp 2). Giá dùng label/body semibold.

---

## 4. Component Style Guide

### 4.1 Radius & spacing tokens

| Token | Giá trị | Dùng cho |
|-------|---------|----------|
| `radius-sm` | 4px | Product card, image frame |
| `radius-md` | 6px | Control (button, input) |
| `radius-lg` | 8px | Panel, modal, admin card |
| `radius-full` | 999px | Pill, status badge, swatch, avatar |
| Spacing | 4/8/12/16/24/32/48/72px | Chuẩn 4px scale |

> **Elevation:** thiết kế **phẳng** là chủ đạo. Border + surface tone tạo phân cấp. **Shadow chỉ dùng** cho: overlay, sticky header, menu, modal. **Product card không có shadow** — không làm dịch chuyển layout khi hover.

### 4.2 Button

| Variant | Nền | Chữ | Border | Bo góc | Shadow |
|---------|-----|-----|--------|--------|--------|
| **Primary** | `primary` (#3F5A3C) | `surface` | — | 6px | Không |
| **Primary hover** | `primary-600` | `surface` | — | 6px | Không |
| **Secondary** | `surface` | `text` | `border` 1px | 6px | Không |
| **Outline** | trong suốt | `primary` | `primary` 1px | 6px | Không |
| **Accent (CTA sale)** | `accent` (#B54835) | `surface` | — | 6px | Không |
| **Text/ghost** | trong suốt | `text` | — | 6px | Không |

- **Chiều cao chuẩn:** 44px (touch target tối thiểu), padding ngang 16px; có variant nhỏ 36px trong table admin/form đậm.
- **Radius 6px** (control chuẩn), bo góc vừa phải — đủ ấm nhưng không quá tròn kiểu vui nhộn.
- Mỗi vùng quyết định chỉ **1 action chính** nổi bật về thị giác.

### 4.3 Input field

- **Nền:** `surface` trắng (bật trên `surface-warm`); **border** 1px `border`; **radius 6px**; **height 44px**.
- **Label** luôn hiển thị phía trên field. **Focus** dùng ring màu `primary` + bỏ border, hiển thị rõ cho keyboard.
- **Error:** border `error` + message cạnh control + ring nhẹ. **Disabled:** nền `surface-subtle`, chữ `text-muted`.

### 4.4 Product card

- **Ảnh:** **dọc (portrait)** — chuẩn ảnh thời trang, tỷ lệ **3:4** (hoặc 2:3), aspect ratio cố định để hover/loading không reflow. Không crop mất phần quan trọng.
- **Cấu trúc:** ảnh → tên sản phẩm (`h4`) → giá (`label-md` semibold) + original price gạch ngang (nếu sale) → rating → tín hiệu availability.
- **Hover effect:** ảnh zoom nhẹ trong khung (scale 1.03, ~200ms), nút quick-action (Add to Cart / Xem nhanh) trượt lên dưới ảnh — **không che ảnh, không reflow layout, không nâng elevation**.
- **Radius 4px** cho card, ảnh bo theo card. Không lồng card trong card.
- **Nền:** `surface` trắng trên nền trang `surface-warm`.

### 4.5 Badge

| Badge | Nền | Chữ | Trạng thái |
|-------|-----|-----|-----------|
| **Sale** | `accent` (#B54835) | `surface` | Giảm giá |
| **Mới** | `burgundy` (#6E2E34) | `surface` | Mới về |
| **Hết hàng** | `surface-strong` + overlay ảnh | `text-muted` | Hết hàng, ảnh làm mờ |
| **Còn hàng** | `success` (nền nhẹ `success/15`) | `success` | Còn hàng |
| **Status đơn hàng** | theo semantic, pill | text | PENDING/CONFIRMED/... |

- Dạng **pill** (`radius-full`) cho status/filter/màu/size; **góc nhọn 4px** cho Sale/Mới gắn góc ảnh.
- Trạng thái luôn kèm text, không truyền tải chỉ bằng màu.

### 4.6 Navigation

- **Header desktop:** logo + danh mục chính (category dropdown) + search + account + wishlist + cart. Cart icon kèm **badge số lượng** (accent).
- **Nền header:** `surface` (hoặc `surface-warm`) với **border dưới** 1px; sticky, được phép shadow nhẹ khi cuộn.
- **Mobile:** header cô đọng + **bottom tab bar** (Home / Danh mục / Search / Wishlist / Account) + drawer cho category — không che giấu đường mua sắm chính.
- **Màu active nav:** `primary`; text nav `text-secondary`, hover → `primary`.

---

## 5. Layout & Grid

- Grid 12 cột desktop, 8 cột tablet, 4 cột mobile. Content max-width 1280px, gutter 24px desktop / 16px mobile.
- Storefront nền `surface-warm`. Section header có `h2` + link "Xem tất cả".
- Danh sách sản phẩm: filter là **sidebar ổn định trên desktop**, **drawer trên mobile**.
- PDP: image gallery + purchase control trong viewport đầu; spec + review phía dưới.
- Checkout: main column tuyến tính + **order summary sticky**.

---

## 6. Feedback & States

- **Loading:** skeleton khớp geometry cuối (ảnh 3:4, chữ, nút).
- **Empty state:** nêu rõ điều kiện + 1 action phù hợp.
- **Toast** cho side effect chạy nền; **inline error** cho transaction failure, giữ cho tới khi xử lý.
- Phân biệt rõ: focus, selected, disabled, loading, empty, error, success.

---

## 7. Token reference (CSS variables)

```css
:root {
  /* Primary */
  --hcl-primary:        #3F5A3C;
  --hcl-primary-600:    #324A30;
  --hcl-primary-100:    #E7EEE3;
  --hcl-sage-50:        #F1F4EC;
  /* Secondary & accents */
  --hcl-secondary:      #8A6D3F;
  --hcl-accent:         #B54835;
  --hcl-accent-600:     #913929;
  --hcl-burgundy:       #6E2E34;
  /* Neutrals */
  --hcl-surface:        #FFFFFF;
  --hcl-surface-warm:   #FAF8F4;
  --hcl-surface-subtle: #F3EFE7;
  --hcl-surface-strong: #E5DED2;
  --hcl-border:         #DFD7C9;
  --hcl-text:           #29261F;
  --hcl-text-secondary: #5C554A;
  --hcl-text-muted:     #8A8275;
  /* Semantic */
  --hcl-success:        #2F6B46;
  --hcl-warning:        #9A6A07;
  --hcl-error:          #B3261E;
  --hcl-info:           #1D6FD6;
  /* Radius & spacing */
  --hcl-radius-sm: 4px;
  --hcl-radius-md: 6px;
  --hcl-radius-lg: 8px;
  --hcl-radius-full: 999px;
  --hcl-space: 4px; /* ×1..×18 */
}
```

---

*Design System v1.0 — 2026-08-30. Thay thế baseline teal tại `DESIGN.md` root (teal `#145C5A` là tông lạnh, trái tinh thần ấm/Việt).*
