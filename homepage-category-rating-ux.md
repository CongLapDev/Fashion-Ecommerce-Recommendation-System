# Homepage Category Navigation and Product Rating UX

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Make product discovery faster without duplicating category sections, reduce continuous motion, and show real rating aggregates on every product card.

## Tasks
- [x] Move six product-type category links into a compact circular-image navigation below the brand strip and remove the duplicate lower category grid.
- [x] Generate isolated product cutouts for the circular navigation instead of cropping model photography.
- [x] Keep the accessible brand marquee with an explicit pause/resume control and reduced-motion support.
- [x] Restore the customer review marquee as requested.
- [x] Show visual stars, the numeric average, and the approved review count from `Product.avgRating` and `Product.reviewCount` on product cards.
- [x] Add focused component/page tests for category navigation, marquee controls, and rating states.
- [x] Run frontend test, lint, and production build gates.

## Done When
- [x] Homepage offers direct category URLs before the product preview without repeating the same taxonomy later.
- [x] Product cards display `★★★★★ 5,0 (100 đánh giá)` for rated products and a clear unrated state for zero reviews.
- [x] Automated frontend gates pass.

## Notes
Category labels and links must map to real catalog categories. No promotional destination is introduced without backend support.
