# Decision log — Recommendation

## DEC-10F-01 — Accepted, 2026-10-15

Nguồn sự thật: [Spec 09 §6, §8, §16/TV-14](09-two-tier-recommendation-engine.md).

- Batch/trending: baseScore DESC → Bayesian ratingScore DESC → productId ASC.
- Online: adjusted DESC → final DESC → base DESC → rating DESC → productId ASC. Người dùng xác nhận thứ tự ngày 15/10.
- Không đổi công thức năm yếu tố, không cộng rating hai lần, không tuning.
- Cache v2 mang ratingScore để tie-break được xác định; v1 miss/rebuild, không gán rating giả cho cache cũ.
- Trade-off: thay UUID-only ở các score tie; zero-score có thứ tự chất lượng hơn nhưng vẫn bằng 0 nên session multiplier không cứu được điểm 0.
- Không thay contract public Event API hoặc commerce.

## DEC-10F-02 — Accepted, 2026-10-15

- User đã có lịch sử nhưng chưa có snapshot/cache: lần gọi recommendation đầu enqueue precompute bất đồng bộ.
- Đọc tối đa một event qua read boundary hiện có; dùng cùng coordinator/single-flight, không tính toàn catalog trong request.
- Request hiện tại trả trending; sau khi worker xong, request tiếp theo dùng personalized. Guest/user không event giữ cold-start.
- Không recompute mỗi hành vi, không đổi scheduler mặc định, công thức, tham số hoặc contract commerce.
- Nguồn sự thật: [Spec 09 §3, §6, §16](09-two-tier-recommendation-engine.md).
