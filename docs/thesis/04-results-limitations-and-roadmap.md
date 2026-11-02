# Kết quả, giới hạn và hướng phát triển

Mốc tổng hợp24/10/2026, source `d123adf`. Đây là tổng hợp bằng chứng có sẵn và audit source; không chạy lại full regression hoặc nghiệm thu production trong đợt viết docs.

## 1. Kết quả chức năng và sản phẩm bàn giao

| Nhóm | Đã có trong source | Tài liệu/bằng chứng |
|---|---|---|
| Tài khoản | Đăng ký/email verification, password reset, Google, profile/address/avatar, refresh rotation | [UC](../requirements/07-use-case-catalog.md), [security](../architecture/11-security-threat-model.md) |
| Catalog/UX | Tìm/lọc/PDP, ảnh màu/zoom, SKU/size, Admin tạo một trang và tham chiếu | [nghiệm thu Catalog](../progress/2026-10-23-admin-catalog-refactor.md), [UX](../progress/2026-10-23-catalog-unified-create-color-images.md) |
| Commerce | Guest cart/merge, wishlist, checkout/reservation/coupon, COD/ZaloPay, trạng thái/expiry | [API](../api/01-current-api.md), [transaction](../architecture/10-transaction-consistency-and-locking.md) |
| Sau bán | Review moderation, hoàn toàn đơn7ngày, receipts/stock/coupon | [11B acceptance](../progress/2026-10-21-phase-11b-3-acceptance.md) |
| Admin | Users/ban/token guard, order workbench, business CSV, recommendation metrics | [hướng dẫn Admin](../user-guide/02-admin-guide.md), [11F](../../phase-11-admin-dashboard.md) |
| Recommendation | Hybrid hai tầng, cache/fallback/context, freshness opt-in, signed telemetry | [spec09](../architecture/09-two-tier-recommendation-engine.md), [evaluation](02-recommendation-evaluation.md) |
| Thiết kế/báo cáo | Use case, RTM, NFR, UML/DFD, guides/runbook, test report, defense | [mục lục](README.md), [diagrams](../diagrams/README.md) |

Source có112 API mappings và32 route cụ thể; schema audit22/10 ghi36 bảng nghiệp vụ/295 cột/6 view/V22. Đây là số đo có phạm vi, không phải KPI chất lượng hoặc query schema mới24/10.

## 2. Bằng chứng kiểm thử cần dẫn đúng mốc

| Mốc | Kết quả ghi trong báo cáo gốc | Cách sử dụng |
|---|---|---|
| Phase11F21/10 | Backend458 test:455 pass/3 skip; frontend111 test/18files; acceptance7 | Lịch sử phase, không dùng làm số test hiện hành |
| Catalog refactor23/10 | Backend469:466 pass/3 skip, có browser smoke; frontend149/24files | Chỉ rõ profile/database/provider của báo cáo gốc |
| Catalog UX mới | Frontend178/26files; sau chỉnh design có20 test mục tiêu, lint/build và Chrome8 nhóm thao tác | Không ghép các lượt thành198 test độc lập; không tự thêm full backend mới |
| Tổng kiểm kê test source |95 class Java/455 phương thức khai báo;26file FE/163 khai báo, có parameterized mở rộng | Declaration count khác test execution count |
| Đợt docs24/10 | Kiểm tra tài liệu, syntax/render/link/inventory | Không thay runtime regression |

Chi tiết, command, opt-in/skipped và mock boundary ở [báo cáo kiểm thử](../testing/01-comprehensive-testing-report.md). Cảnh báo bundle chính vượt500KB vẫn phải ghi là giới hạn, không tuyên bố build “không có cảnh báo”.

## 3. Giới hạn đã xác định

| ID | Giới hạn | Hệ quả / hướng xử lý |
|---|---|---|
| L01 | Reset/change password revoke refresh nhưng không tăng securityVersion | Access JWT cũ có thể dùng đến expiry; thống nhất chính sách invalidation và test phiên cũ |
| L02 | afterCommit chưa có outbox | Có cửa sổ mất sự kiện sau DB commit; thêm durable outbox/consumer dedup |
| L03 | Auth↔User import, Order đọc AddressRepository | Chưa đạt dependency một chiều hoàn toàn; thiết kế port khi refactor |
| L04 | Freshness state RAM, lease60s chưa đầy đủ fencing/renewal | Restart mất pending, job dài có rủi ro overlap; durable coordination và fault tests |
| L05 | Provider HTTP trong một payment transaction | Giữ lock lâu khi provider chậm; đo contention, tách với state/attempt protocol nếu cần |
| L06 | Chưa có ranking benchmark/A-B đầy đủ | Không kết luận uplift; thực nghiệm theo protocol |
| L07 | Local latency/sample và browser profile giới hạn | Không suy ra SLO/tải production; thêm load/fault/real-provider gates |
| L08 | Hoàn hàng xử lý tiền ngoài hệ thống | APPROVED/RETURNED không là REFUNDED; cần quy trình đối soát khi vận hành |
| L09 | Cloudinary ngoài DB transaction, backup/retention chưa toàn diện | Có thể có orphan/mất liên kết; runbook/reconciliation/restore drill |
| L10 | Client publish guard không thay invariant backend toàn diện | Xem API contract thực tế; không coi UI là security boundary |
| L11 | Chưa có chứng cứ deploy/restore production ở đợt này | Gói cấu hình chỉ là readiness; cần evidence độc lập |
| L12 | Bundle lớn, chưa có audit accessibility toàn diện | Tách chunk/lazy route sau đo; kiểm keyboard/screen reader thực tế |

## 4. Roadmap đề xuất, chưa triển khai trong đợt này

| Ưu tiên | Việc | Điều kiện nghiệm thu |
|---|---|---|
| P0 trước public demo | Chốt policy revoke access khi reset/change password; kiểm secrets/CORS/proxy; backup | Token cũ bị từ chối theo policy, smoke và restore rehearsal có log an toàn |
| P0 bàn giao | Chạy lại gate đúng nhánh, DB/provider và profile dự kiến | Manifest commit/môi trường/pass/skip, screenshots đã che dữ liệu |
| P1 tính tin cậy | Outbox, retry/dedup, durable freshness, lease fencing | Crash/replay/timeout không tạo double side effect |
| P1 chất lượng khoa học | Temporal offline baseline/ablation và latency/load | Dataset/protocol tái lập, kết quả thật và khoảng tin cậy |
| P1 vận hành | Monitoring, retention, backup rotation, migration rehearsal | RPO/RTO được đo, alert và rollback drill |
| P2 mở rộng | Import catalog/bulk operations/đối soát hoàn tiền nếu có nhu cầu | Requirement mới, quyền/audit/test; không suy diễn đã có |

Không đề xuất thay toàn bộ stack chỉ để tăng độ phức tạp. Chọn việc theo rủi ro và thời gian đồ án.

## 5. Khung viết kết luận luận văn

Nêu bài toán, phạm vi đã giải quyết, chức năng và quyết định nổi bật; dẫn đúng số kiểm thử ở mốc chốt; tách đóng góp kỹ thuật khỏi hiệu quả kinh doanh chưa đo; công khai giới hạn và kế hoạch kiểm chứng. Tránh câu “bảo mật tuyệt đối”, “không có lỗi”, “AI tăng doanh thu” hoặc “đã production-ready” nếu không có bằng chứng tương ứng.
