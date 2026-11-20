# Hiệu chỉnh sơ đồ phân rã chức năng — 06/11/2026

Theo phản hồi của người dùng về sơ đồ sai, thiếu và dùng nhiều thuật ngữ kỹ thuật, viết lại [nguồn](../diagrams/analysis/01-functional-decomposition.puml) và [hình SVG](../diagrams/rendered/analysis/01-functional-decomposition.svg), đồng thời xuất lại file Word tổng hợp.

## Nội dung sửa

Sơ đồ cũ chia theo tác nhân rồi ghép nhiều chức năng trong một nhãn, trộn nghiệp vụ với cơ chế triển khai và công việc phát triển phần mềm. Sơ đồ mới là cây phân rã ba mức: hệ thống → nhóm chức năng → chức năng con. Cây có 14 nhóm và 81 chức năng con, đánh số để tra cứu; trình bày hai phía để tránh quá rộng. Dùng tên hành động bằng tiếng Việt, bỏ các nhãn Auth, PDP, serving, snapshot, consumer, migration và tests khỏi cây nghiệp vụ.

Bổ sung chi tiết tài khoản/địa chỉ, tìm kiếm/lọc, giỏ hàng khi chưa đăng nhập và gộp khi đăng nhập, lịch sử xem, gợi ý theo giỏ, bán chạy, quản lý hình ảnh/màu/kích cỡ, kho, mã giảm giá, xử lý đơn/trả hàng, đánh giá, báo cáo và thông báo quản trị. Các thao tác được ghép ở mức nghiệp vụ hợp lý; không chuyển mọi endpoint hoặc thao tác kỹ thuật thành một chức năng độc lập.

## Nguồn đối chiếu

Đọc trực tiếp [khai báo màn hình](../../frontend/src/App.tsx), các controller hiện có và [danh mục ca sử dụng](../requirements/07-use-case-catalog.md), kết hợp [hợp đồng giỏ hàng mới](../requirements/10-cart-recommendation-upgrade.md). Đây là kiểm tra tài liệu với source, không phải kiểm thử thực thi.

| Nhóm | Nguồn chính |
|---|---|
| 1. Tài khoản cá nhân | AuthController, UserController; UC01–UC07 |
| 2. Tra cứu sản phẩm | CatalogController, RecentlyViewedController; UC08–UC09 và hợp đồng lịch sử xem |
| 3. Giỏ hàng và yêu thích | CartController, WishlistController; UC10–UC11 |
| 4. Đặt hàng và thanh toán | OrderController, các controller Payment; UC12–UC15 |
| 5. Theo dõi đơn và trả hàng | OrderController, OrderReturnController; UC16–UC18 |
| 6. Gợi ý sản phẩm | RecommendationController, CartRecommendationController, BestsellerController, RecommendationAdminController, TelemetryController; UC20–UC22, UC31 |
| 7. Quản lý sản phẩm | AdminCatalogController; UC23–UC24 |
| 8. Tồn kho | AdminInventoryController và xử lý tồn kho trong đơn; UC25 |
| 9. Mã giảm giá | AdminCouponController, CouponController; UC26 |
| 10. Xử lý đơn và hoàn hàng | AdminOrderController, AdminReturnController; UC27–UC28 |
| 11. Người dùng | AdminUserController; UC30 |
| 12. Đánh giá | ReviewController, AdminReviewController; UC19, UC29 |
| 13. Báo cáo | AdminDashboardController, RecommendationMetricsController; UC32–UC33 |
| 14. Thông báo | AdminNotificationController, NotificationController, BrevoEmailService; UC34 và thông báo quản trị hiện có |

## Giới hạn và kiểm tra

Không bổ sung nghiệp vụ chưa có như quản lý nhà cung cấp, nhập hàng theo phiếu, quản lý nhiều kho, thiết kế trang nội dung hoặc tự động hoàn tiền qua cổng thanh toán. Chấp nhận trả hàng vẫn khác xác nhận đã hoàn tiền. Thông báo chung có phần chỉ cung cấp qua API; không suy ra khách hàng đã có màn hình trung tâm thông báo. Các tác vụ tự động phục vụ chức năng được thể hiện qua kết quả nghiệp vụ; không đưa cấu hình, migration hay kiểm thử vào phân rã chức năng bán hàng.

Kiểm cú pháp và render bằng PlantUML local; kiểm XML và xem hình SVG sau render. Xuất lại Word có đủ 85 hình, cập nhật mục lục và kiểm phân trang bằng Microsoft Word. Bằng chứng xuất Word tại `backups/diagram-compilation/`. Không sửa ứng dụng, không chạy migration hoặc ghi dữ liệu, không commit/push/deploy.
