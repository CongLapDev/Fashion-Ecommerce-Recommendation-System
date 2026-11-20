# Design system đang áp dụng

Đồng bộ 17/10/2026. [DESIGN.md](../../DESIGN.md) giữ token và hướng dẫn thiết kế; [index.css](../../frontend/src/index.css), [App.css](../../frontend/src/App.css) và component là implementation. Bản cũ dùng Inter/Cormorant hoặc biến --hcl-* không còn là token hiện hành.

## Token thực tế

| Token CSS | Giá trị |
|---|---|
| --color-primary / primary-dark / primary-soft | #3f5a3c / #324a30 / #e7eee3 |
| --color-sage / earth | #8bbd78 / #8a6d3f |
| --color-accent / burgundy | #b54835 / #6e2e34 |
| --color-canvas / panel / line | #faf8f4 / #f3efe7 / #dfd7c9 |
| --color-ink / muted | #29261f / #6f675b |
| --font-display / --font-sans | Be Vietnam Pro + system fallback |

Font local @fontsource weights 400/500/600/700; không tải Google Fonts runtime. h1/h2 bold, tracking -0.02em; h3/h4 semibold. Sage là accent, không phải nền sage-50 cũ. Ảnh product 3:4, phẳng, không bo góc; giá dùng ink. Tailwind v4 @theme, không copy ví dụ config Tailwind v3.

## UI và feedback

StoreLayout/AdminLayout tách nhau; route thật xem [sitemap](sitemap.md). Cập nhật 05/11/2026: ProductCard lazy-resolve detail khi quick-add; một variant active thêm trực tiếp, nhiều variant mở bộ chọn màu/size chung với PDP. Ảnh phụ lazy-src, hover có touch fallback, reduced-motion theo CSS. Card dùng chung mode default/compact/history, ảnh 3:4 phẳng và giá ink. Header đi thẳng /cart, không drawer/toast/ảnh bay khi thêm; popup là phản hồi chính, trap/restore focus và scroll lock.

RecommendationSection hiện “Xu hướng” khi source trending, “Gợi ý cho bạn” khi personalized; PDP truyền title riêng. Skeleton 4 card lúc chờ, grid 2/3/4 cột; empty/error ẩn widget, không block commerce. Hydrate card theo batch; endpoint cart/sales đã kèm cards. Có signed impression/click Customer-only, suspend nền khi có modal và kiểm tra visibility thật của overflow. Recent history readonly không đo CTR.

Trang giỏ và popup giữ canvas/panel/primary/ink/muted/line/font storefront, không thay theme toàn cục. Banner cảnh báo là ngoại lệ scoped: nền trắng, viền/icon/tiêu đề đỏ, chữ đen; HTML/SVG tĩnh không CTA/role alert. Thứ tự section: cart → đã xem → gợi ý theo giỏ → bán chạy → tiếp tục; banner đứng đầu. Popup có 4 card readonly cuộn ngang mobile, footer dễ tiếp cận. [Bằng chứng desktop/mobile](../progress/2026-11-05-cart-recommendation-upgrade.md). Viewport Chrome 360/390px không thay chứng nhận Safari/iOS hoặc toàn bộ assistive technology.

Home marketing testimonials/benefit text là nội dung tĩnh trong HomePage, không phải review DB hoặc cam kết nghiệp vụ return/carrier đã có. Không dùng chúng làm bằng chứng chức năng.

Luồng ghi event best effort **không toast** khi 429/5xx. Commerce/account failures vẫn cần phản hồi/recovery riêng; không đánh đồng silent analytics với silent checkout.
