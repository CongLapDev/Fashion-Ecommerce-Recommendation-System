# Hoàn thiện recommendation freshness — 08/11/2026

Nhánh `feature/recommendation-freshness`, tạo từ `feature/cart-recommendation-upgrade` tại `cfd1935`. Phạm vi được duyệt: bật cập nhật theo hành vi, chia sẻ dữ liệu global khi tính điểm, kiểm chứng HTTP trên tài khoản local có sẵn; giữ Hybrid Scoring và giao diện hiện có. Không merge/deploy, seed/reset DB hoặc sửa migration. Các thay đổi branding/sơ đồ/tài liệu có sẵn của người dùng được giữ ngoài commit này.

## Thay đổi và ý nghĩa

- Base/prod mặc định `RECOMMENDATION_FRESHNESS_ENABLED=true`; env=false vẫn tắt được. Ba VIEW mới đủ ngưỡng, hoặc một CART/WISHLIST mới, tạo nhu cầu tính lại sau cooldown60s; hồ sơ mỏng dùng10s. Giữ ngoại lệ hiện có: chưa có snapshot thì lượt khởi tạo đầu không phải chờ đủ3 VIEW. VIEW bị dedup không tăng counter.
- Sweeper RAM fixedDelay60s xử lý pending sau cooldown tính từ enqueue/compute gần nhất. Bỏ khoảng đợi im lặng thêm từ `lastDirtyAt`, tránh khách tương tác liên tục làm trì hoãn việc xử lý. Cooldown không phải SLA; sự kiện đến ngay sau compute có thể chờ gần60s cooldown cộng gần60s tới sweep, rồi queue/compute.
- Coordinator cache `BatchScoringContext` trong RAM tối đa5 phút, tính tuổi từ evaluationTime xây context. Job đơn lẻ và Admin dùng chung; chỉ một builder đang chạy, các worker theo sau đăng ký continuation và trả luồng. Lỗi builder không giữ future lỗi; hết TTL không dùng context cũ khi rebuild lỗi. Batch vẫn xây context riêng mỗi lượt.
- Catalog/popularity/max/rating mean có thể cũ trong cửa sổ5 phút; lịch sử user đọc mới theo evaluationTime của job. Không đổi5 trọng số, decay, multiplier, diversity, signature public của scorer hoặc scheduler6h/trending10m. Scheduler vẫn opt-in=false; nút Admin giữ nguyên.
- Profile test thường tắt freshness để tránh tác vụ nền làm nhiễu fixture; test freshness riêng bật rõ ràng. Evidence dùng Spring/HTTP/PostgreSQL/Redis thật; chỉ Rabbit/SMTP/Google là test doubles, listener Rabbit bị tắt.

## Kết quả HTTP mới

Tài khoản local có sẵn và có lịch sử; credential chỉ truyền qua process environment. Redis DB14 cô lập cache; datasource dev giữ nguyên, Flyway=false và ddl-auto=validate. Không tạo persona, không gọi checkout/payment. Các event đo và snapshot preference được giữ trong DB local; dòng giỏ được thêm để đo đã được xóa và response giỏ sau cùng được so với ban đầu.

Lượt cuối (01:45 ngày08/11, Asia/Saigon):

| Kịch bản | Kết quả thực đo |
|---|---|
| A — ADD_TO_CART sau khi cooldown đã qua | Quan sát pool mới sau **2.239 ms**, source personalized trước/sau; Redis computedAt tăng sau event; tập top12 thay đổi1 lần |
| B — 6 POST giỏ cùng burst3 VIEW khác sản phẩm | Tất cả thành công; median **47,45 ms**, max **83,42 ms**; pool mới được xuất bản trong khoảng đo burst |
| C — chỉ PUT quantity, quan sát10s | Tập trả về và computedAt không đổi; delta compute thành công=0 |

A poll mỗi2s nên số đo là thời gian phát hiện, có sai số lấy mẫu; không phải chỉ thời gian CPU tính điểm. Top-N đổi có thể do online rerank, nên bằng chứng publication dùng computedAt Redis riêng. Một compute thành công cũng có thể giữ nguyên tập top-N. Hai lượt evidence đã pass; lượt đầu270ms/median34,43ms/max73,02ms có retry Rabbit ngoài phạm vi, lượt cuối tắt listener và là bộ JSON được bàn giao. Không suy từ số đo này ra tải Azure, CTR hay conversion.

- [Latency và productId trước/sau](evidence/recommendation-freshness/freshness-latency-report.json).
- [Từng thời gian request giỏ](evidence/recommendation-freshness/cart-timing-report.json).
- [Quan sát quantity và giới hạn môi trường](evidence/recommendation-freshness/observation-notes.md).

## Kiểm thử và cách chạy

Chạy Maven từ `backend` vì wrapper nằm tại đây; repo root không có Maven aggregator để dùng `-pl backend` như ví dụ brief.

```powershell
.\mvnw.cmd test '-Dtest=SharedContextCacheTest,FreshnessConfigurationTest,UserFreshnessTrackerTest,RecommendationPrecomputeCoordinatorTest,CandidateScoringServiceTest'
.\mvnw.cmd test
# Set DEMO_ACCOUNT_EMAIL / DEMO_ACCOUNT_PASSWORD in process environment first.
.\mvnw.cmd test '-Dtest=RecommendationFreshnessEvidenceTest' '-Dfreshness.evidence=true'
```

Baseline trước sửa:28 tests,0 lỗi/skip, exit0. Targeted đầu:36 tests,0 lỗi/skip, exit0; targeted sau cập nhật integration fixture:57 tests,0 lỗi/skip, exit0 (27,954s), gồm6 SharedContextCache và15 UserFreshnessTracker. Evidence lượt cuối:1 test,0 lỗi/skip, exit0 (91,91s test, Maven1m35s). **Full regression build cô lập:529 tests,521 passed,0 failure/error,8 skipped, exit0**, Maven3m50s, kết thúc02:02 ngày08/11/2026 Asia/Saigon. CartMutationPostgresIntegrationTest3/3 và các test reservation/checkout PostgreSQL đã chạy, không thay bằng H2.

8 skip gồm4 browser Chrome opt-in (Catalog, Admin search, Admin notifications, Cart),2 ZaloPay sandbox,1 benchmark clone và1 freshness evidence opt-in. Freshness evidence đã chạy riêng thành công như trên; không tuyên bố7 skip còn lại đã được chạy trong lượt này. Log full còn có WARN từ các fixture/consumer ngoài nhóm freshness; không dùng filter riêng cho Rabbit listener ở lượt full cuối. [Manifest kiểm chứng](evidence/recommendation-freshness/validation.json) ghi số test, các test skip, hash file và kiểm tra tài liệu.

Adapter reference trong benchmark opt-in cũ được chỉnh để override overload3 tham số mà coordinator hiện gọi; nhánh reference vẫn delegate standalone để mô phỏng global reads cũ. Không chạy lại benchmark đó vì cần DB clone riêng, không lấy số lịch sử làm kết quả mới.

Các gate trước lần cuối đã phát hiện spy integration còn chặn overload2 tham số và WARN Rabbit từ context khác lọt vào test capture-output. Đã cập nhật spy sang overload3, xóa cache global giữa các fixture thay toàn catalog, và tắt auto-start của listener trong TestMessagingConfig; giữ assertion nghiệp vụ. Lượt full kế tiếp hết các failure đó nhưng gặp1 lỗi artifact: bytecode `SensitiveRequestToStringTest` trong target dùng lambda nhận MethodSource dù source dùng Record. Javap trên bản build riêng xác nhận lambda nhận java.lang.Record đúng source; không sửa Auth/pom.xml. Lần full bàn giao dùng cùng POM/source, chỉ đổi build directory sang `target/freshness-verified` qua bản POM tạm, để tránh artifact ghi chung trong target.

Tái tạo build cô lập từ thư mục `backend` khi cần (POM tạm được xóa sau chạy):

```powershell
[xml]$verificationPom = Get-Content pom.xml -Raw
$buildDirectory = $verificationPom.CreateElement('directory', $verificationPom.DocumentElement.NamespaceURI)
$buildDirectory.InnerText = '${project.basedir}/target/freshness-verified'
[void]$verificationPom.project.build.AppendChild($buildDirectory)
$verificationPom.Save((Join-Path (Get-Location) '.local-freshness-verification-pom.xml'))
try {
    .\mvnw.cmd -f .local-freshness-verification-pom.xml test '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN'
} finally {
    Remove-Item -LiteralPath .local-freshness-verification-pom.xml
}
```

Sơ đồ sequence13, state09, architecture07 và class03 cập nhật cùng source/SVG;4 nguồn đã check syntax và render exit0 bằng PlantUML1.2025.2 local. Các sơ đồ khác giữ snapshot lịch sử.

## Giới hạn còn lại

Dirty states/context mất khi restart; không có persistent queue hoặc catch-up scan. Event đã commit vẫn còn trong PostgreSQL. Map chưa eviction; Redis user lease60s chưa renewal/fencing đầy đủ khi job vượt TTL; executor hiện1 core/2 max, queue100. Chưa thay các cơ chế này trong scope. Scheduler tắt đồng nghĩa không có batch định kỳ; freshness vẫn tự chạy khi server đang hoạt động và có event hợp lệ.

Không thêm polling/đẩy danh sách đang xem trên frontend. Pool mới áp dụng khi frontend thực hiện request tiếp theo theo luồng hiện có, chẳng hạn chuyển trang/đổi giỏ. Không sửa code giao diện hoặc nút Admin. Chưa đo tải đồng thời trên VM Azure và chưa deploy; env đã triển khai có thể còn đặt false, cần kiểm tra khi phát hành.
