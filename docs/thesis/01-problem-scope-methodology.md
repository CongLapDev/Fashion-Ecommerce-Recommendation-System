# Bài toán, phạm vi và phương pháp thực hiện

Mốc source `d123adf`,24/10/2026. Đây là phần diễn giải cho luận văn từ sản phẩm đã triển khai, không phải kết quả khảo sát thị trường hay phỏng vấn người dùng.

## Bài toán

Website thời trang cần hỗ trợ khách khám phá sản phẩm, lựa chọn màu/size, mua hàng và theo dõi đơn; Admin cần quản lý catalog/tồn kho/coupon, xử lý đơn, hoàn hàng và xem báo cáo. Danh sách sản phẩm chung có thể thiếu ngữ cảnh; dự án bổ sung engine gợi ý dựa hành vi có thể giải thích mà không huấn luyện ML. Gợi ý không thay thế quyền quyết định của khách hoặc validation giá/kho phía server.

Không tuyên bố “mọi sàn hiện có gặp vấn đề này” hoặc “người dùng hài lòng tăng X%” khi chưa có khảo sát. Những sửa UX trong progress là quan sát nghiệm thu của dự án, không phải nghiên cứu người dùng có mẫu đại diện.

## Mục tiêu và sản phẩm đầu ra

| Mục tiêu | Kết quả có trong source | Cách xác minh |
|---|---|---|
| Commerce xuyên suốt | Catalog, giỏ, coupon, checkout COD/ZaloPay, đơn, review, toàn đơn return | API, test PostgreSQL, browser acceptance |
| Dữ liệu nhất quán | Stock reservations, snapshots giá/địa chỉ, coupon quota, receipts và guards | Transaction/lock tests; đối soát DB |
| Gợi ý có thể giải thích | Hai tầng,5 tín hiệu, price preference, session boost/diversity và context PDP | Spec09, test vector và serving tests |
| Quản trị dễ thao tác | Workbench COD, return inbox, users/security, KPI/CSV, telemetry metrics | Admin routes/components và UI smoke |
| Khả năng bàn giao | Migration, docs, sơ đồ, hướng dẫn và bộ test | Bộ tài liệu này; không đồng nghĩa đã deploy production |

## Actor và phạm vi

- Guest: xem/tìm/lọc/PDP, giỏ local, đăng ký/đăng nhập, nhận gợi ý theo session/fallback.
- Customer: chức năng Guest + profile/địa chỉ/avatar, wishlist, checkout, theo dõi/hủy đơn đúng trạng thái, yêu cầu trả hàng và review đủ điều kiện.
- Admin: catalog/reference/inventory/coupon, workbench đơn, return decisions, review moderation, ban/restore/recompute và dashboard/CSV/CTR. Không có UI cấp role động.
- Hệ thống ngoài: Google ID-token verification, ZaloPay sandbox, Cloudinary và SMTP. PostgreSQL/Redis/RabbitMQ là hạ tầng nội bộ, không phải actor nghiệp vụ trong use case.

Ngoài phạm vi: sàn multi-vendor, vận chuyển thật, hoàn một phần, gateway tự chuyển tiền hoàn, ML/collaborative filtering, A/B online, WebSocket,2FA, inventory nhập/xuất kế toán đầy đủ. `REFUNDED` của một số đường hủy/late payment là marker cần xử lý thủ công, không chứng minh gateway refund.

## Phương pháp làm dự án

1. Phân tích actor/yêu cầu và giới hạn commerce; chia phase để tránh đổi contract tùy tiện.
2. Thiết kế modular monolith, owner/read port, schema/migration, state và transaction trước mutation quan trọng.
3. Cài đặt theo phase; frontend/API dùng cùng contract, giữ validation server.
4. Kiểm thử đơn vị/component/tích hợp, case biên/race/rollback; smoke trình duyệt có phạm vi rõ.
5. Nghiệm thu và sửa UX theo quan sát: charts, workbench, tạo sản phẩm một trang, màu/size/SKU và ảnh nguồn lớn.
6. Tài liệu hóa source và evidence theo mốc; ghi rõ debt, phần chưa đo và hướng cải tiến.

Đây là quá trình phát triển gia tăng thể hiện qua [roadmap](../implementation-roadmap.md) và progress; không tự nhận đã tổ chức Scrum chuẩn hoặc có nhóm người dùng khảo sát khi repo không chứng minh.

## Đóng góp có thể trình bày

- Phối hợp commerce với engine gợi ý có trọng số và hai tầng mà giữ owner/module boundary.
- Xử lý tính đúng trong stock/payment/return/user ban dưới đồng thời, có kiểm thử và receipts.
- Tách pipeline hành vi phục vụ scoring khỏi pipeline đo exposure/click; báo cáo CTR theo cohort và coverage có audience rõ.
- Thiết kế UX Admin theo công việc: COD queue, drawer, conflict refresh và catalog authoring có checkpoint.

Những điểm này là đóng góp kỹ thuật của **sản phẩm đồ án**, không tuyên bố thuật toán mới về khoa học. Các công thức/metric phổ biến cần trích [nguồn tham khảo](05-references-and-glossary.md); quy tắc đặc thù dự án dẫn Spec09 và source.

## Dẫn chứng

[App.tsx](../../frontend/src/App.tsx), [SecurityConfig](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java), [module ownership](../architecture/03-modular-monolith.md), [spec09](../architecture/09-two-tier-recommendation-engine.md), [phạm vi](../requirements/01-project-overview.md), [test](../testing/01-comprehensive-testing-report.md).
