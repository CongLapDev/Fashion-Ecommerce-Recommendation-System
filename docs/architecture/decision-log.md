# Decision log — Recommendation

## REC-FRESHNESS — Accepted, 2026-11-08

Freshness chuyển mặc định sang enabled=true, env=false vẫn tắt được; quyết định này thay mặc định opt-in của REC-IMPROVEMENT-C bên dưới. Scheduler6h/trending10m giữ opt-in=false. Không thay Hybrid Scoring. Pending sweeper dùng cooldown enqueue/compute, bỏ idle window từ lastDirtyAt. Coordinator chia sẻ global context RAM TTL5 phút cho job đơn lẻ/Admin, coalesce build bằng future/continuation; batch xây riêng. Chấp nhận global catalog/popularity có thể cũ trong cửa sổ này để giảm full-history/catalog reads, lịch sử user vẫn đọc theo job. Giữ giới hạn state RAM và lease hiện tại. [Bằng chứng và phạm vi](../progress/2026-11-08-recommendation-freshness.md).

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
- Không recompute đồng bộ mỗi hành vi, không đổi scheduler mặc định, công thức hoặc contract commerce. Sau quyết định này, freshness opt-in tại bản cải tiến C bổ sung coalesced trigger như spec §16; mặc định vẫn tắt.
- Nguồn sự thật: [Spec 09 §3, §6, §16](09-two-tier-recommendation-engine.md).

## REC-IMPROVEMENT-C — Accepted, 2026-10-16

Freshness theo nhu cầu là opt-in: view threshold 3, cooldown 60s, hồ sơ mỏng 10s; không tính lại toàn catalog trong request. Dùng in-process tracker + Redis single-flight, không timer bảo đảm hạn 60s và không bảo đảm dirty state sau restart. Batch dùng một BatchScoringContext tại cùng evaluationTime. Nguồn đầy đủ: [spec §16](09-two-tier-recommendation-engine.md).

## REC-IMPROVEMENT-D — Accepted, 2026-10-17

PDP resolve được context mới bổ sung tối đa 40 candidate (pool request tối đa 190), giữ record cũ khi trùng; không sửa cache 150/TTL/scoring. Chọn theo nhịp 1 context : 2 nguồn gốc với fallback tại chỗ, chooseNext trên toàn prefix, xóa ID khỏi cả hai nguồn. Home giữ diversify cũ. Diversity là penalty mềm, không phải luật cấm category lặp. Trade-off: dành slot ngữ cảnh thay vì sort finalScore toàn cục. Không nâng điểm ảo, không hard-code persona, không đổi commerce contract. Nguồn: [spec §7, §8, §16](09-two-tier-recommendation-engine.md).
