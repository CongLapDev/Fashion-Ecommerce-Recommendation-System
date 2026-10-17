# Recommendation improvement A–D

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Phạm vi

Thực thi prompt ngày 16/10/2026 trên `feature/rec-improvement`. Không sửa trọng số/ranking, mutation commerce, migration V1–V18; không commit/push/deploy hoặc tạo persona.

## Công việc

- [x] A: test tái hiện cold cache, trending single-flight, auth identity và error/empty; triển khai và chạy regression.
- [x] B: contextProductId, merge VIEW ngữ cảnh không persist/double-count; test backend và frontend. Relevance thực tế còn hạn chế tại D.
- [x] C0: đo baseline compute/trending, query count, p95 trên dữ liệu cô lập từ backup; không ghi DB dev.
- [x] C1: dùng chung BatchScoringContext theo evaluationTime và so sánh trước/sau.
- [x] C2: freshness best-effort có cấu hình, cooldown, dirty state và giữ trigger cũ; test concurrency/counter, smoke wishlist UI thật.
- [x] D: clean backend gate, frontend test/lint/build, runtime/browser smoke; hoàn tất D3.2 bằng policy PDP đã được duyệt và cleanup (17/10).

## Kiểm chứng

Mỗi lỗi có test đỏ trước khi sửa. Runtime không thay thế bằng source inspection. C0 là prerequisite C1/C2; nếu thiếu quyền hoặc bằng chứng thì báo rõ và không tự bật freshness. Dùng DB/Redis/RabbitMQ cô lập, backup trước mọi ghi runtime.

D để PARTIAL: PDP context giữ nguyên 12 ID trong fixture thật, 6 final tăng nhưng 0 món cùng category/brand. Không tự thay pool/công thức ngoài prompt để đạt tiêu chí giả. Báo cáo chi tiết: docs/progress/2026-10-16-rec-improvement.md.

## Task tiếp nối: PDP candidate augmentation

- [x] Người dùng cho phép bổ sung tối đa 40 ứng viên qua EventCatalogReader tại serving, không đổi cache hoặc OnlineRanking/HybridScoring.
- [x] Thêm query bounded, merge giữ record cũ, bootstrap sold cho ứng viên mới; fallback query lỗi/rỗng; Home không đổi.
- [x] Runtime trên DB clone: 33 supplements/31 mới, pool 181; 2 ứng viên liên quan đã có trong pool gốc. Top12 vẫn 0/12 liên quan, base mới quá thấp; không ép đạt 4/12.
- [x] Người dùng duyệt policy PDP 1 context : 2 nguồn gốc (17/10), không đổi thang điểm.
- [x] Triển khai interleave và tests rare-context/fallback/dedup/cross-source diversity/Home legacy equality.
- [x] Runtime fixture cũ đạt 4/12, đúng vị trí 1/4/7/10, cache/base cũ giữ nguyên, không có category triple trong fixture.
- [x] Đóng D: backend 384 run/0 failure/0 error/3 skip, MavenExit=0; frontend 63/63/lint/build; 32 bảng dev 0 diff; cleanup tài nguyên cô lập, giữ backup. Không commit/push.
