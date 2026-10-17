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

StoreLayout/AdminLayout tách nhau; route thật xem [sitemap](sitemap.md). ProductCard lazy-resolve variant khi quick-add, ảnh phụ lazy-src, hover có touch fallback, reduced-motion theo CSS. Đây là quy tắc/source review, không phải chứng nhận accessibility toàn bộ trình duyệt.

RecommendationSection hiện “Xu hướng” khi source trending, “Gợi ý cho bạn” khi personalized; PDP truyền title riêng. Skeleton 4 card lúc chờ, grid 2/3/4 cột; empty/error ẩn widget, không block commerce. Frontend hydrate từng product bằng các request detail song song, có bỏ item lỗi; chưa có endpoint hydrate bulk. Không có impression/click tracking.

Home marketing testimonials/benefit text là nội dung tĩnh trong HomePage, không phải review DB hoặc cam kết nghiệp vụ return/carrier đã có. Không dùng chúng làm bằng chứng chức năng.

Luồng ghi event best effort **không toast** khi 429/5xx. Commerce/account failures vẫn cần phản hồi/recovery riêng; không đánh đồng silent analytics với silent checkout.
