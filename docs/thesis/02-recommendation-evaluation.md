# Đánh giá hệ thống gợi ý: cách đo và giới hạn kết luận

Đối chiếu source24/10/2026. Đây là **phương pháp đánh giá và kế hoạch thực nghiệm**, kèm chỉ dẫn tới bằng chứng đã có. Không phải kết quả Recall/NDCG hoặc A/B test mới.

**Phạm vi Cart upgrade, source5548359 (05/11/2026):** serving mới có ADD_TO_CART/CART và hàng sales riêng CART_BESTSELLER; [contract](../requirements/10-cart-recommendation-upgrade.md), [sequence](../diagrams/sequence/27-cart-recommendation-serving.puml). Popularity normalize theo hợp augment sau dedup, pool gốc giữ score cũ; session multiplier/diversity không chứng minh calibration. Khi đánh giá, tách placement/pool/origin, giữ token signed final position khi reconcile, loại history khỏi CTR; totalSold demo không là kết quả doanh số website. Test deterministic/browser có bằng chứng tại [bàn giao triển khai](../progress/2026-11-05-cart-recommendation-upgrade.md), không thay temporal holdout/A-B hay causal uplift. Lượt docs hiện tại không tạo kết quả thực nghiệm mới.

## 1. Bốn câu hỏi cần tách riêng

| Câu hỏi | Bằng chứng phù hợp | Không thể suy ra |
|---|---|---|
| Thuật toán/contract chạy đúng? | Unit/integration: trọng số, decay, filter, fallback, dedup, cursor, TTL, telemetry | Người dùng thích sản phẩm hơn |
| Phản hồi có nhanh? | Latency p50/p95/p99, throughput, lỗi, cấu hình máy/dataset/cache | Chất lượng xếp hạng cao |
| Xếp hạng có phù hợp lịch sử? | Temporal holdout, Precision/Recall/NDCG/coverage, baseline | Doanh thu tăng do gợi ý |
| Người dùng thật phản ứng thế nào? | Impression/click hợp lệ, CTR; A/B nếu muốn kết luận nhân quả | Mọi click là mua hàng; CTR cao luôn tốt |

Nguồn: [spec09](../architecture/09-two-tier-recommendation-engine.md), [telemetry](../requirements/05-recommendation-telemetry.md), [test inventory](../testing/01-comprehensive-testing-report.md). Dashboard hiện có đo exposure/click; chưa có bằng chứng thử nghiệm ngẫu nhiên hay bảng điểm ranking toàn tập dữ liệu.

## 2. Mô hình đang triển khai

- Tầng1 tính trước candidate cá nhân từ lịch sử có trọng số, suy giảm thời gian và các tín hiệu nội dung/hành vi; lưu snapshot và cache. Không phải mô hình học sâu được huấn luyện bằng Python.
- Tầng2 phục vụ theo ngữ cảnh, lọc sản phẩm không hợp lệ, fallback/trending và PDP complement. GET phục vụ không tự ghi VIEW; ingestion hành vi là đường riêng.
- `user_events` phục vụ hành vi/scoring. `recommendation_telemetry` đo impression/click có metadata ký, không cộng trực tiếp vào điểm sở thích. `recommendation_logs` là legacy, không được coi là pipeline đo lường hiện hành.
- Batch6h, cooldown60s, sweeper60s, TTL7h và latency API là **năm khái niệm khác nhau**. Scheduler/freshness mặc định tắt; số60s không đảm bảo job hoàn thành trong60s.

Tham khảo [sơ đồ pipeline](../diagrams/rendered/architecture/07-recommendation-data-flow.svg), [hai dòng dữ liệu](../diagrams/rendered/data-flow/03-behavior-vs-telemetry.svg), [freshness](../diagrams/rendered/state/09-recommendation-freshness.svg).

## 3. Protocol offline đề xuất

### 3.1 Chuẩn bị dữ liệu

1. Chốt commit, cấu hình trọng số, timezone, mốc dữ liệu, số user/product/event; dùng ID giả danh, không xuất email/địa chỉ.
2. Chọn các mốc thời gian `b < t`; lịch sử trước `b`, target trong `[b,t)`. Không dùng random split làm baseline chính vì có thể đưa tương lai vào lịch sử.
3. Chốt trước positive là PURCHASE hay các event khác, minimum-history, cách xử lý hủy/hoàn, user không có target, sản phẩm không còn bán. Không đổi định nghĩa sau khi xem điểm.
4. Giữ nguyên tập ứng viên hợp lệ tại thời điểm đánh giá. Nếu dùng trạng thái Catalog hiện tại để tái hiện quá khứ, ghi rõ hạn chế này.
5. Snapshot/scoring hiện tại cần một harness replay tách biệt trước khi tuyên bố đã thực hiện protocol. Không chạy backfill tùy tiện lên dữ liệu demo đang sử dụng.

**Điểm cần chú ý trong code:** spec09 mô tả cắt thời gian `< b`/`< t`; một số truy vấn history dùng cutoff `<= evaluationTime`. Khi xây harness cần thống nhất quy tắc biên, đặc biệt event có timestamp đúng mốc; không mặc nhiên xem chúng tương đương.

### 3.2 Baseline và ablation

| Nhóm | Phương án | Mục đích |
|---|---|---|
| Baseline | Trending/popularity không cá nhân hóa | Hệ thống cá nhân có hơn gợi ý phổ biến? |
| Baseline | Content-only | Đóng góp của lịch sử và cộng tác là gì? |
| Mô hình chính | Hybrid hiện tại, cấu hình khóa trước chạy | Kết quả có tái lập? |
| Ablation | Bỏ time decay; bỏ session context; bỏ complement ở PDP | Thành phần nào tạo khác biệt? |

Không so sánh hai phương án trên hai tập user hoặc khoảng thời gian khác nhau rồi kết luận thuật toán tốt hơn. Tách cohort cold/thin-history, returning và placement.

### 3.3 Chỉ số

Với danh sách không trùng `R_u@K` và tập positive `G_u`:

- `Precision@K = |R_u@K ∩ G_u| / K`; ghi rõ nếu mẫu có ít hơnK kết quả và quy ước mẫu số.
- `Recall@K = |R_u@K ∩ G_u| / |G_u|`; user có `|G_u|=0` phải được thống kê riêng hoặc loại theo quy tắc đã chốt.
- `HitRate@K = mean(1[|R_u@K ∩ G_u| > 0])`.
- Với relevance nhị phân: `DCG@K = Σ rel_i / log2(i+1)`, `NDCG@K = DCG/IDCG`. Không đổi sang gain nhiều mức mà không công bố định nghĩa.
- `Catalog coverage = số sản phẩm xuất hiện / số sản phẩm hợp lệ`; báo thêm user coverage và tỷ lệ fallback/empty.
- Diversity/novelty chỉ báo cáo khi định nghĩa rõ taxonomy/distance và có dữ liệu; không suy ra từ một ảnh chụp giao diện.

Macro-average theo user tránh user nhiều event lấn át; cung cấp số user hợp lệ, cohort và khoảng tin cậy bootstrap nếu đủ mẫu. K có thể5/10/20, phải chốt trước chạy.

### 3.4 Bảng kết quả để điền sau thực nghiệm

| Commit / dataset / cohort | Phương án | K | Số user | P@K | R@K | NDCG@K | Coverage | Thời gian |
|---|---|---:|---:|---|---|---|---|---|
| Chưa thực hiện protocol | — | — | — | Chưa đo | Chưa đo | Chưa đo | Chưa đo | Chưa đo |

Không dùng giá trị minh họa làm số đo. [Sơ đồ protocol](../diagrams/rendered/data-flow/04-recommendation-evaluation-protocol.svg) được đánh dấu **đề xuất**.

## 4. Đánh giá online bằng telemetry hiện có

- Impression: ảnh sẵn sàng, tab hiển thị, ít nhất50% vùng card liên tục1s; rời viewport thì reset dwell. Fast-click có implicit impression. Mỗi render/product được khử trùng theo contract.
- CTR theo cùng bộ lọc = clicked impressions / impressions. Không lấy tổng event click chia ngẫu nhiên cho lượt xem trang.
- Admin không thuộc cohort telemetry Customer hợp lệ; dùng Customer ACTIVE, verified để demo.
- Khi so sánh placement/ngày: công bố timezone, khoảng thời gian, số mẫu, cách tính tỷ lệ; tỷ lệ tổng là `Σclicked/Σimpression`, không mặc định trung bình số học CTR từng ngày.
- CTR quan sát chỉ mô tả tương quan. A/B cần phân nhóm user ổn định, chỉ số chính trước thử nghiệm, guardrail lỗi/latency, đủ mẫu và thời gian; đây là bước phát triển tiếp.

## 5. Đánh giá hiệu năng và khả năng tái lập

Tách cold cache/warm cache, guest/returning, GET/compute, bật/tắt freshness, có/không provider. Ghi CPU/RAM/JDK/DB/Redis, dataset, concurrency, warmup, sample count, p50/p95/p99, error rate. Báo cáo benchmark local16/10 dùng30 mẫu sau5 warmup là bằng chứng ở môi trường đó, không là SLO production hoặc chứng minh tải lớn.

Mỗi thực nghiệm nên lưu manifest không chứa bí mật: `commit`, `configHash`, `datasetCutoff`, `seed`, `cohortRule`, `baseline`, `metrics`, `command`, `environment`, `limitations`. Không sinh manifest kết quả giả trong đợt bổ sung docs này.

## 6. Câu trả lời bảo vệ ngắn

“Đồ án đã kiểm thử tính đúng của pipeline và có đo impression/click. Hiệu quả xếp hạng cần thêm temporal evaluation có baseline; hiện chưa có bằng chứng để khẳng định mức tăng doanh thu hay chất lượng gợi ý theo phần trăm.”
