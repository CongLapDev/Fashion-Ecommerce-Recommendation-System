# Luồng Dữ liệu Recommendation

Góc nhìn này tách sự di chuyển dữ liệu khỏi sequence diagram theo hướng request. Behavior signal là dữ liệu gốc bền vững trong PostgreSQL; preference snapshot và danh sách recommendation trong cache là dữ liệu dẫn xuất có thể tính lại.

## Sơ đồ

Nguồn PlantUML: [`../diagrams/architecture/07-recommendation-data-flow.puml`](../diagrams/architecture/07-recommendation-data-flow.puml)

## Pipeline xử lý

1. Behavior event của Guest hoặc Customer được validate rồi ghi trực tiếp vào `user_events`; RabbitMQ không được dùng cho behavior ingestion.
2. Sau password login đã verify hoặc Google login thành công, các event hợp lệ của Guest được liên kết với User đã xác thực; registration chưa merge. Recommendation đọc `user_events` qua `UserBehaviorReader`; job `@Scheduled` mỗi 6 giờ và endpoint Admin theo từng User cùng gọi `PreferenceComputationService` để tạo cùng cấu trúc row tùy chọn trong `user_preference_snapshots`. `recommendation_logs` không phải input của snapshot.
3. Guest và Customer không có behavior/snapshot đi thẳng tới `rec:trending`. Customer có snapshot kiểm tra `rec:{userId}`; khi cache miss, Candidate Generation kết hợp preference signal, hành vi gần đây và độ phổ biến để tạo khoảng 100-200 candidate. Snapshot do scheduler hay Admin recompute tạo đều đi qua cùng pipeline và `WeightedScoringEngine`.
4. Hard filter loại product không `ACTIVE`, hết hàng hoặc không hợp lệ **trước khi scoring**. Inventory không nằm trong công thức và không được dùng để trừ điểm.
5. Weighted scoring dùng đúng một công thức; năm thành phần cộng đều được chuẩn hóa về `0..1`:

   ```text
   score = 0.30 × categoryMatch
         + 0.20 × brandMatch
         + 0.20 × interaction
         + 0.15 × popularity
         + 0.15 × rating

   final_score = score × priceMatchMultiplier × recentContextBoost
   ```

   `recentContextBoost = 1.3` khi category thuộc 5 lượt xem gần nhất trong 1 giờ, ngược lại bằng `1.0`; đây là multiplier áp lên `final_score`, không phải thành phần cộng trong `score`. Diversity re-ranking được áp dụng sau khi sắp xếp theo `final_score`.
6. Danh sách product ID cuối cùng được cache bằng TTL: `rec:{userId}` trong 30 phút. Guest và Customer cold-start chỉ dùng `rec:trending` với TTL 15 phút; danh sách trending cũng chỉ chứa product `ACTIVE` còn tồn kho khả dụng. Không có onboarding preference, partial personalization, best-seller hoặc new arrivals trong fallback.
7. Impression/click của Customer được ghi vào `recommendation_logs` ở nhánh Should Have độc lập, không block core response và chỉ phục vụ đo lường/CTR. Guest không ghi log này và `recommendation_logs` không tham gia candidate, scoring hoặc snapshot.

Cache chỉ là lớp tăng tốc, không phải source of truth. Trong luồng bình thường cache hết hạn theo TTL và không invalidate theo behavior event. Ngoại lệ có chủ đích là endpoint Admin recompute: sau khi transaction cập nhật snapshot thành công, hệ thống xóa `rec:{userId}` để request kế tiếp dùng dữ liệu mới ngay. Khi Redis gián đoạn, snapshot vẫn được cập nhật và response báo `cacheInvalidated=false`; recommendation tiếp tục đọc PostgreSQL và scoring trong process. Guest/Customer cold-start query trending từ PostgreSQL khi `rec:trending` miss.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*
