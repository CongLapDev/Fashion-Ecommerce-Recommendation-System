# Luồng Dữ liệu Recommendation

Góc nhìn này mô tả nơi dữ liệu đi qua; mọi công thức, TTL, cache shape, event contract và test vector thuộc [09 — Đặc tả Engine Gợi ý Hai tầng](09-two-tier-recommendation-engine.md).

## Sơ đồ

Nguồn PlantUML: [`../diagrams/architecture/07-recommendation-data-flow.puml`](../diagrams/architecture/07-recommendation-data-flow.puml)

## Pipeline xử lý

1. Event API bắt buộc qua cả identity limit `60/phút` và IP limit `300/phút`, rồi ghi `user_events` vào PostgreSQL trước; cập nhật `sess:{sessionId}:recent` chỉ là best effort. Forwarded IP chỉ được tin từ proxy đã cấu hình. PURCHASE đến từ `payment.completed` của ZaloPay hoặc lần đầu COD chuyển `DELIVERED`; consumer khử trùng bằng business key.
2. `PreferenceComputationService` đọc event qua `UserBehaviorReader`, chạy theo lịch 6 giờ, Admin recompute hoặc sau PURCHASE, rồi lưu snapshot và top 150 candidate vào `rec:{userId}`. Cache miss dùng `rec:compute:{userId}` để single-flight.
3. Request lấy `CandidateRecord` từ personalized cache hoặc `rec:trending`, sau đó gọi `InventoryAvailabilityReader`, Catalog boundary và `UserBehaviorReader` theo batch. `OrderPurchaseReader` chỉ được consumer dùng để resolve item của order event.
4. Online path loại product/variant không hợp lệ, hết stock hoặc đã mua; áp session boost từ tối đa 20 event đã dedupe, diversity re-ranking rồi cắt top `12..20`.
5. `recommendation_logs` chỉ đo impression/click, không làm input cho snapshot, popularity hoặc scoring.

PostgreSQL là source of truth; Redis chỉ chứa candidate hoặc session projection có thể tạo lại. Backfill/synthetic isolation, Lua atomicity và `X-Session-Id`/best-effort merge đã Accepted tại §16 của đặc tả chuẩn.

---

*Phiên bản tài liệu: 1.2 - 2026-10-12*
