# Yêu cầu phi chức năng và tiêu chí kiểm chứng

Mốc source `d123adf`,24/10/2026. “Hiện có cơ chế” khác “đã đo đạt mọi trường hợp”. Bảng này thay cách lấy mục tiêu lịch sử trong implementation_plan làm kết quả. Không đổi cấu hình hoặc tự đặt production SLO.

| ID | Thuộc tính / tiêu chí | Cơ chế trong source | Kiểm chứng hiện có | Giới hạn / phép đo còn thiếu |
|---|---|---|---|---|
| NFR01 | Không oversell trong transaction cạnh tranh | Inventory row lock, gộp/sort/validate batch | InventoryPostgresIntegrationTest | Không phải chứng minh mọi tải/mọi lỗi DB |
| NFR02 | Mutation nhạy cảm atomic trong DB | Return/inventory/coupon/user ban transaction | Rollback và concurrency tests | Không atomic qua provider/Redis/MQ |
| NFR03 | Không lặp side effect đã có guard | Unique, receipt, state/version, idempotency keys | Callback/return/telemetry/event replay tests | Không exactly-once toàn hệ thống |
| NFR04 | Access control và ownership | ROLE_ADMIN, principal, owner queries, validator | Controller/flow/token tests | Không pentest toàn diện hoặc2FA |
| NFR05 | Bảo vệ credential | BCrypt12, token hash, HMAC, environment secrets | Signer/sensitive string/auth tests | JS storage có XSS risk; reset password chưa revoke access JWT ngay |
| NFR06 | HTTP error không lộ kỹ thuật | Envelope/AppException/handler và dịch UI | Exception/controller/UI tests | Cần rà log/Actuator profile deploy |
| NFR07 | Hành vi UI rõ khi lỗi/race | Stale notice,409 refresh, single-flight, dirty guard | Component + Chrome smoke | Chưa visual regression/cross-browser đầy đủ |
| NFR08 | Truy vấn/response có giới hạn | Paging, bounded K12–20, top150, bulk metadata | Ranking/bulk SQL/API validation tests | Một query không đồng nghĩa nhanh ở mọi dataset |
| NFR09 | Serving chịu lỗi cache | Trending/catalog fallback, best-effort cache | Redis-failure tests | DB/broker/provider outage không đều fail-open |
| NFR10 | Freshness cấu hình có giới hạn | Threshold/cooldown, RAM sweeper60s, scheduler opt-in | Tracker/coordinator/live sweeper tests | Không SLA refresh đúng60s; map chưa eviction/restart persistence |
| NFR11 | Hiệu năng có bằng chứng theo workload | Benchmark compute30 mẫu sau warmup ở mốc16/10 | Progress rec-improvement | Chưa load/stress/soak; không lấy latency local làm P95 production |
| NFR12 | Responsive/keyboard cho luồng chính | Drawer/mobile, focus trap, Escape, gallery zoom | Một số smoke390px và component tests | Chưa audit WCAG/screen reader toàn site |
| NFR13 | Báo cáo nhất quán | window/asOf/cohort, snapshots/reporting views, CSV BOM | Dashboard/telemetry SQL/UI tests | asOf không time-travel mọi bảng mutable |
| NFR14 | Khả năng phục hồi và bảo toàn dữ liệu | Flyway version, backup/runbook, cache rebuild | Metadata/evidence theo mốc | RPO/RTO chưa đo restore drill trên môi trường đích |
| NFR15 | Bảo trì và kiểm thử | Module owner/read ports, test phân mức, source docs | Inventory95 lớp/26 file tại mốc hiện tại | Còn Auth↔User import cycle, Order→AddressRepository; chưa coverage/mutation report |
| NFR16 | Dữ liệu riêng tư có phạm vi | Phân quyền, audience Customer-only, ignored fixtures | Ownership/telemetry/audit tests | Chưa consent/erasure/retention end-to-end đã chứng nhận |

## Mục tiêu hiệu năng: cách dùng đúng

Các giá trị P95<500ms API thường, <100ms cache-hit, <2000ms cache-miss hoặc page-load<3s trong kế hoạch cũ là **mục tiêu lịch sử**, không trạng thái đã đạt. Muốn đưa vào luận văn: chốt dataset, cấu hình máy, concurrency/rate, warm/cold, sample count, percentile method và thời gian; chạy workload rồi báo pass/fail theo tiêu chí đã định trước. Không điều chỉnh tiêu chí sau khi nhìn kết quả để gọi là pass.

Tương tự, “≥60% relevant” cần định nghĩa relevance, ground truth và sampling; không suy từ4/12 fixture hoặc CTR. Xem [protocol đánh giá](../thesis/02-recommendation-evaluation.md).

## RPO/RTO và khả dụng

Chưa có cam kết RPO/RTO được đo. Có thể đặt **mục tiêu đề xuất** sau khi biết lịch backup và diễn tập restore; không ghi số giờ tự nghĩ ra như kết quả. Tắt VM demo để tiết kiệm chi phí làm ứng dụng không khả dụng trong thời gian đó, khác hệ thống24/7.

## Source/test

[SecurityConfig](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java), [InventoryService](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryService.java), [application.yml](../../backend/src/main/resources/application.yml), [test report](../testing/01-comprehensive-testing-report.md), [transaction](../architecture/10-transaction-consistency-and-locking.md), [runbook](../deployment/operations-runbook.md).
