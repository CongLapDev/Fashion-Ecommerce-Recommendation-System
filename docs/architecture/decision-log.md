# Decision log — Recommendation

## DEC-10F-01 — Accepted, 2026-10-15

Nguồn sự thật: [Spec 09 §6, §8, §16/TV-14](09-two-tier-recommendation-engine.md).

- Batch/trending: baseScore DESC → Bayesian ratingScore DESC → productId ASC.
- Online: adjusted DESC → final DESC → base DESC → rating DESC → productId ASC. Người dùng xác nhận thứ tự ngày 15/10.
- Không đổi công thức năm yếu tố, không cộng rating hai lần, không tuning.
- Cache v2 mang ratingScore để tie-break được xác định; v1 miss/rebuild, không gán rating giả cho cache cũ.
- Trade-off: thay UUID-only ở các score tie; zero-score có thứ tự chất lượng hơn nhưng vẫn bằng 0 nên session multiplier không cứu được điểm 0.
- Không thay contract public Event API hoặc commerce; fixture synthetic chỉ đi luồng seed có guard.
