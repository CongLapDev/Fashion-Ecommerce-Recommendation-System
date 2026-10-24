# Bản đồ34 sơ đồ bổ sung phục vụ phản biện

Ngày24/10/2026, source `d123adf`.34 hình bổ sung vào48 nguồn đã có, tổng82. Source `.puml` và SVG của từng hình ở [index tổng](../README.md); bảng này liên kết trực tiếp hình. Đây là mô hình giải thích source, không phải runtime evidence mới.

| Hình | Câu hỏi phản biện / giới hạn |
|---|---|
| [Phân rã chức năng](../rendered/analysis/01-functional-decomposition.svg) | Hệ thống giải quyết những nhóm công việc nào? |
| [Truy vết](../rendered/analysis/02-requirements-test-traceability.svg) | Từ yêu cầu đến test/evidence thế nào? Xem [RTM](../../requirements/08-traceability-matrix.md). |
| [Azure/Vercel](../rendered/architecture/10-demo-azure-vercel.svg) | Tách frontend/backend demo thế nào? **Topology chuẩn bị, chưa xác nhận deploy.** |
| [Trust boundary](../rendered/architecture/11-security-trust-boundaries.svg) | Client/provider nào không được tin? |
| [Transaction consistency](../rendered/architecture/12-transaction-consistency.svg) | DB atomic tới đâu, ngoại lệ ở đâu? |
| [Test environments](../rendered/architecture/13-test-environments.svg) | Mock/H2/PostgreSQL/browser khác nhau thế nào? |
| [Frontend components](../rendered/architecture/14-frontend-components.svg) | UI/auth/API/storage liên hệ ra sao? |
| [Behavior và telemetry](../rendered/data-flow/03-behavior-vs-telemetry.svg) | Vì sao click không tự cộng điểm sở thích? |
| [Protocol đánh giá](../rendered/data-flow/04-recommendation-evaluation-protocol.svg) | Đo ranking không rò tương lai? **Đề xuất, chưa có bảng điểm thực nghiệm.** |
| [Data lifecycle](../rendered/data-flow/05-data-lifecycle.svg) | Dữ liệu nào gốc, cache, backup hoặc nằm dịch vụ ngoài? |
| [Refresh rotation](../rendered/sequence/17-refresh-token-rotation.svg) | Hai refresh đồng thời xử lý thế nào? |
| [Password reset](../rendered/sequence/18-password-reset.svg) | Token one-use và thu hồi phiên tới mức nào? |
| [Avatar lifecycle](../rendered/sequence/19-avatar-asset-lifecycle.svg) | DB rollback thì asset mới/cũ ra sao? |
| [Guest/cart merge](../rendered/sequence/20-guest-identity-cart-merge.svg) | Login có bắt buộc merge thành công mọi dữ liệu? |
| [Inventory concurrency](../rendered/sequence/21-inventory-reservation-concurrency.svg) | Hai người mua SKU cuối, chống oversell ra sao? |
| [Coupon concurrency](../rendered/sequence/22-coupon-consume-concurrency.svg) | Preview có giữ quota không? |
| [Order workbench](../rendered/sequence/23-admin-order-workbench.svg) | Quick action,409 và polling hoạt động sao? |
| [Frontend refresh](../rendered/sequence/24-frontend-auth-refresh-single-flight.svg) | Nhiều API401 có refresh đồng thời? |
| [Cold cache](../rendered/sequence/25-recommendation-cold-cache.svg) | Cache miss có chờ tính gợi ý mới trả? |
| [Async delivery](../rendered/sequence/26-async-event-delivery.svg) | afterCommit/retry có exactly-once không? |
| [Customer journey](../rendered/activity/06-customer-purchase-journey.svg) | Khách từ xem tới mua/hoàn thế nào? |
| [Admin workbench activity](../rendered/activity/07-admin-order-workbench.svg) | Admin xử lý queue/confirmation ra sao? |
| [Account recovery](../rendered/activity/08-account-recovery.svg) | Quên mật khẩu/email hết hạn làm gì? |
| [Restore drill](../rendered/activity/09-backup-restore-drill.svg) | Backup có khôi phục được? **Quy trình đề xuất, chưa chạy drill.** |
| [Frontend auth state](../rendered/state/08-frontend-auth-session.svg) | Restore/refresh/expired khác nhau? **Mô hình UI, không enum DB.** |
| [Freshness state](../rendered/state/09-recommendation-freshness.svg) |60s so với6h, RAM pending qua restart? **Không phải bảng mới.** |
| [Viewability timing](../rendered/timing/01-impression-viewability.svg) | Nhìn500ms hai lần có đủ1s không? |
| [Storefront navigation](../rendered/ui/01-storefront-navigation.svg) | Các route của khách kết nối thế nào? |
| [Admin navigation](../rendered/ui/02-admin-navigation.svg) | Từ dashboard tới xử lý nghiệp vụ thế nào? |
| [Auth class](../rendered/class/05-auth-credentials.svg) | User, token, securityVersion liên hệ thế nào? |
| [Cart/promotion class](../rendered/class/06-cart-promotion-contracts.svg) | Cart/facade/coupon có trách nhiệm nào? |
| [Payment attempt class](../rendered/class/07-payment-attempt-contracts.svg) | PaymentFacade/callback port tách module ra sao? |
| [Review class](../rendered/class/08-review-moderation-contracts.svg) | Eligibility/moderation/rating aggregate liên hệ gì? |
| [Order-return object](../rendered/object/01-order-return-money-example.svg) | Tiền hàng/ship/discount/hoàn kho khác nhau? **Ví dụ giả định, không row DB thật.** |

## Tài liệu giải thích và nguồn

- [Transaction/khóa](../../architecture/10-transaction-consistency-and-locking.md), [threat model](../../architecture/11-security-threat-model.md), [lifecycle](../../architecture/12-data-lifecycle-and-retention.md), [event delivery](../../architecture/13-event-catalog-and-delivery.md).
- [35 use case](../../requirements/07-use-case-catalog.md), [screen catalog](../../design/01-screen-behavior-catalog.md), [guides/demo](../../user-guide/03-demo-and-troubleshooting.md), [runbook](../../deployment/operations-runbook.md).
- [Đánh giá gợi ý](../../thesis/02-recommendation-evaluation.md), [42 câu hỏi](../../thesis/03-design-decisions-and-defense.md), [test report](../../testing/01-comprehensive-testing-report.md).

Chương chính chọn khoảng12–18 hình theo mạch context/module/use case/ERD rút gọn/checkout/return/order state/recommendation/security/UI/tests, tùy mẫu trường. Đưa ERD lớn, bảng API và sequence chi tiết vào phụ lục. Không cần đặt cả82 hình vào thân bài.

Mỗi hình ghi nguồn/commit và nhãn hiện trạng, minh họa hay đề xuất; giải thích invariant/quyết định thay vì đọc từng mũi tên. Render thành công không tự chứng minh đúng nghiệp vụ.
