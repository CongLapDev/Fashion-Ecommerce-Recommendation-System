# Wireframe — Trang chủ (Homepage)

> ASCII low-fidelity, chỉ mô tả khối bố cục. Tham chiếu token tại [`../design-system.md`](../design-system.md).

```
┌─────────────────────────────────────────────────────────────────────────────┐
│  HEADER (sticky, nền: surface, border dưới 1px)                            │
│  [LOGO]  [Nam] [Nữ] [Giảm giá]    [🔍 Search] [♡] [🛒2] [👤]             │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  HERO SECTION                                                              │
│  ┌─────────────────────────────────────────────────────────────────────┐    │
│  │  nền: sage-50                                                      │    │
│  │                                                                     │    │
│  │     display 44-48px                                                │    │
│  │     "BẢN SẮC VIỆT"                                                 │    │
│  │     [Mô tả ngắn slogan] — body-lg                                  │    │
│  │                                                                     │    │
│  │              [ KHÁM PHÁ NGAY ]  (button-primary)                   │    │
│  │                                                                     │    │
│  └─────────────────────────────────────────────────────────────────────┘    │
│  — max-width 1280px, căn giữa —                                             │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  DANH MỤC NỔI BẬT                                                        │
│  ┌─────────────┐ ┌─────────────┐ ┌─────────────┐ ┌─────────────┐          │
│  │   [img 1:1] │ │   [img 1:1] │ │   [img 1:1] │ │   [img 1:1] │          │
│  │   Áo Polo   │ │    Đầm     │ │  Quần Jeans  │ │   Giày      │          │
│  └─────────────┘ └─────────────┘ └─────────────┘ └─────────────┘          │
│  — grid 4 cột trên desktop, cuộn ngang trên mobile —                        │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  SẢN PHẨM BÁN CHẠY NHẤT    (h2)                           [Xem tất cả]  │
│  ─────────────────────────────────────────────────────────────────          │
│  (Guest/cold-start dùng rec:trending làm pool, TTL 15 phút;                │
│   kết quả có thể được re-rank theo session hiện tại)                       │
│                                                                            │
│  ┌─────────┐  ┌─────────┐  ┌─────────┐  ┌─────────┐  ┌─────────┐         │
│  │ [img 3:4]│  │ [img 3:4]│  │ [img 3:4]│  │ [img 3:4]│  │ [img 3:4]│       │
│  │          │  │ [Sale🔴]│  │          │  │          │  │ [Mới🟤] │         │
│  │ Tên SP 1 │  │ Tên SP 2 │  │ Tên SP 3 │  │ Tên SP 4 │  │ Tên SP 5 │       │
│  │ 199.000đ │  │ 399.000đ │  │ 249.000đ │  │ 599.000đ │  │ 159.000đ │      │
│  │ ★★★★☆   │  │ ★★★★☆   │  │ ★★★★★   │  │ ★★★★☆   │  │ ★★★★★   │       │
│  └─────────┘  └─────────┘  └─────────┘  └─────────┘  └─────────┘         │
│  — grid sản phẩm desktop: 4–5 cột, gap 24px.                              │
│  — hover: nút quick-action trượt lên từ phía dưới ảnh (không che ảnh).  │
│  — mobile: 2 cột.                                                          │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  ⭐ DÀNH CHO BẠN (Personalized) — Customer đã đăng nhập và có snapshot   │
│  ─────────────────────────────────────────────────────────────────          │
│  Chỉ hiện khi Customer đã đăng nhập VÀ có preference snapshot.             │
│  Guest hoặc Customer cold-start: KHÔNG hiện section này — section trên     │
│  dùng rec:trending pool và có thể session re-rank.                          │
│                                                                            │
│  [Logic — chỉ render khi isPersonalized = true]                            │
│  ┌─────────────────────────────────────────────────────────────────┐       │
│  │  (cùng layout grid sản phẩm, 4–5 sản phẩm, scoring từ snapshot) │       │
│  └─────────────────────────────────────────────────────────────────┘       │
│                                                                            │
│  Track Impression/Click (C11, Should Have): request nền, chạy sau khi      │
│  section render, chỉ dành cho Customer, không block core response, không  │
│  dùng làm input cho scoring.                                                │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  GỢI Ý THEO PHONG CÁCH  (desktop: 2 cột — trái ảnh lớn, phải grid nhỏ;  │
│  mobile: xếp dọc)                                                          │
│                                                                            │
│  ┌──────────────────────┐  ┌────────────┐                                 │
│  │                      │  │ [img 1:1]  │                                 │
│  │   [img 3:4 lớn]    │  │ Tên SP A   │                                 │
│  │   Tên SP Featured    │  │ 299.000đ   │                                 │
│  │   "Phong cách văn     │  ├────────────┤                                 │
│  │    phòng thanh lịch"  │  │ [img 1:1]  │                                 │
│  │   [Xem ngay]        │  │ Tên SP B   │                                 │
│  │                      │  │ 450.000đ   │                                 │
│  └──────────────────────┘  └────────────┘                                 │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  MÃ GIẢM GIÁ NỔI BẬT                                                     │
│  ┌──────────────────────────────────┐  ┌─────────────────────────────────┐ │
│  │  🔥 FREESHIP50                   │  │  💰 GIAM50K                    │ │
│  │  Miễn phí ship đơn từ 500K       │  │  Giảm 50K đơn từ 1.200.000đ    │ │
│  │  HSD: 31/12/2026                 │  │  HSD: 30/09/2026               │ │
│  └──────────────────────────────────┘  └─────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────────────────┐
│  FOOTER                                                                    │
│  ┌────────────┐ ┌──────────────┐ ┌───────────────┐ ┌────────────────────┐ │
│  │ HCL Fashion│ │ Hỗ trợ       │ │ Chính sách    │ │ Liên hệ            │ │
│  │ [logo]     │ │ FAQs         │ │ Đổi trả       │ │ Hotline            │ │
│  │             │ │ Hướng dẫn    │ │ Vận chuyển    │ │ Email              │ │
│  │ [fb] [ig]  │ │ Giới thiệu   │ │ Bảo mật      │ │ Địa chỉ           │ │
│  └────────────┘ └──────────────┘ └───────────────┘ └────────────────────┘ │
│  nền: surface-subtle                                                       │
└─────────────────────────────────────────────────────────────────────────────┘
```

## Ghi chú (Notes)

### 1. Header — danh mục

Header chỉ có **Nam**, **Nữ**, **Giảm giá**. Phạm vi Must Have trong `01-project-overview.md` chỉ gồm Nam/Nữ với 3 nhóm Apparel/Footwear/Accessories — **không có category trẻ em**. Các mục hiển thị trên desktop; trên mobile rút gọn thành bottom tab bar (Home / Danh mục / Search / Wishlist / Account) cùng drawer cho danh mục.

### 2. Hero

- Nền hero dùng `sage-50`, tiêu đề dùng type `display` (44–48px, Be Vietnam Pro 700) — đây là nơi duy nhất được phép dùng `display` ngoài campaign title.
- Nút chính dùng `button-primary` (nền `primary` #3F5A3C).

### 3. Phân biệt Recommendation (quan trọng)

- Section **"DÀNH CHO BẠN"** chỉ render khi Customer đã đăng nhập **và** có `user_preference_snapshots`. Scoring theo công thức chuẩn (5 signal + multiplier).
- Trường hợp **Guest hoặc Customer chưa có snapshot (cold-start)**: không hiện section "Dành cho bạn"; homepage dùng **rec:trending** TTL 15 phút làm candidate pool, sau đó vẫn có thể session re-rank và diversity ở online layer.
- **Tracking (C11)**: request ghi impression/click chạy ở background sau khi section render, chỉ cho Customer, không block core response và **không** dùng làm input cho snapshot/scoring. Guest không ghi log này.
- **Track Page View (G12/G13)**: gửi optional header `X-Session-Id` với UUID sinh trong `localStorage`; logout xoay UUID mới.

### 4. Product card & ảnh

- Ảnh sản phẩm dùng tỷ lệ **dọc 3:4** (portrait), aspect ratio cố định để hover/loading không làm dịch chuyển layout.
- Card: tên sản phẩm (`h4`) → giá (`label-md` semibold) + giá gốc gạch ngang nếu sale → rating → tín hiệu còn hàng.
- Badge: **Sale** (accent đỏ gạch), **Mới** (burgundy đỏ đô), **Hết hàng** (surface-strong, ảnh mờ).
- Hover: quick-action trượt lên từ dưới ảnh, không che ảnh chính.

### 5. Layout

- Content max-width 1280px, gutter 24px desktop / 16px mobile. Grid 12 cột desktop, 8 tablet, 4 mobile.
- Nền trang `surface-warm` (#FAF8F4); card dùng `surface` trắng để sản phẩm nổi.

---

*Wireframe v1.0 — 2026-08-30*
