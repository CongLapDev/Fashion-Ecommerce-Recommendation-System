# Recommendation demo — Phase 10F

Chỉ dùng fixture synthetic trên **fashion_ecommerce_demo_db**, Redis **DB14**, RabbitMQ **/fashion-demo**.
Không dùng account dev. Không sửa catalog/rating/sold. Không có ML hoặc dependency mới.

## Tạo môi trường lần đầu

Từ root, Docker dev infrastructure phải đang chạy:

```powershell
powershell -File scripts/recommendation/create-demo.ps1
docker exec fashion_ecommerce_rabbitmq rabbitmqctl add_vhost /fashion-demo
docker exec fashion_ecommerce_rabbitmq rabbitmqctl set_permissions -p /fashion-demo guest '.*' '.*' '.*'
```

Script backup dev trước khi tạo clone, từ chối overwrite DB đã có. Chỉ trên clone mới, xóa users và
các bảng phụ thuộc để không mang account/event/order dev vào demo. Catalog và aggregates giữ nguyên.
Backup clone sạch ở `backups/phase10f/demo-before-seed.dump`; backup/source/logs đều gitignored.
Trước lần đầu dùng DB14, kiểm tra DBSIZE=0 với Redis credential local; không FLUSHDB nếu DB14 đang có dữ liệu khác.

Copy `.env.demo.example` sang `.env.demo.local` (gitignored). Đặt password fixture 12–72 ký tự và
DEMO_JWT_SECRET riêng (Base64 ít nhất 32 random bytes); không dùng JWT key/tài khoản dev, không commit secrets.
`run-demo.ps1` chỉ đọc hai biến secret này; local infrastructure credentials vẫn từ root `.env`.

```powershell
cd backend
.\mvnw.cmd clean verify
cd ..
powershell -File scripts/recommendation/run-demo.ps1 -Mode Seed
```

Chỉ profile `demo-seed` + property `app.demo-seed.enabled=true` mới tạo fixture. Seeder kiểm tra
`current_database()` chính xác và Redis index=14 trước mọi mutation; profile thường mặc định tắt.
Seed chạy lại không thêm event/account. `--seed-run-id` mặc định `phase10f-v1`, cho phép `[a-z0-9-]{1,24}`.

Backend sau seed tiếp tục phục vụ tại `http://localhost:48082/api`. Terminal frontend riêng:

```powershell
cd frontend
$env:VITE_API_URL='http://localhost:48082/api'
npm run dev -- --host localhost --port 45175
```

## Fixture ownership

- Accounts `demo-a-phase10f-v1@example.test`, `demo-b-phase10f-v1@example.test`,
  `demo-c0-phase10f-v1@example.test`, `demo-admin-phase10f-v1@example.test`, verified.
- Username cố định và full_name `[synthetic:phase10f-v1] Persona ...` là marker ownership.
- A: Áo thun nam/Áo sơ mi nam, MRM Manlywear/Novelty/ĐŨI VIỆT; chọn giá thấp.
- B: Giày thể thao nam/nữ, Bee Gee/DINCOX; chọn giá cao, 3 món mỗi brand/category.
- Mỗi persona A/B có 12 product ACTIVE/còn hàng và 24 event: VIEW + CART/WISHLIST, rải 6 ngày.
- Events có `metadata.synthetic=true`, `seedRunId`, key `SEED:{seedRunId}:{n}` (n=0..47), category/brand/price snapshot thật.
- Public Event API không nhận marker synthetic; UI smoke tạo event thật trên account fixture có marker.
  Reset xóa cả event UI thuộc account được xác minh ownership; không nới API.
- C0 không có event/snapshot/cache cá nhân, giữ cold-start. Không gọi Admin recompute C0 để ép source fallback:
  contract hiện tại recompute user rỗng vẫn tạo personalized pool.

## Đo HTTP ba lần

```powershell
node scripts/recommendation/measure-quality.cjs
```

In top-12 đủ metadata/score/source, overlap mọi cặp, preference hit percentage, diversity, positive items,
pool size và zero-score count. Assert ba kết quả HTTP giống nhau; không dùng session event trong baseline.
Output JSON ở `backups/phase10f/quality-baseline.json`. Preference hit percentage **không phải Precision@12**.

## Probe Chrome thật (sơ bộ, chưa nghiệm thu demo)

Chạy Chrome riêng bằng PowerShell với `-WindowStyle Hidden` hoặc tự mở profile kiểm thử,
remote debugging port **9224**, không dùng profile cá nhân:

```powershell
Start-Process -FilePath 'C:\Program Files\Google\Chrome\Application\chrome.exe' -ArgumentList '--headless=new','--remote-debugging-port=9224','--user-data-dir=D:\hcl-fashion-ecommerce\backups\phase10f\chrome-profile','--no-first-run','about:blank' -WindowStyle Hidden
node scripts/recommendation/browser-intent-smoke.cjs
```

Harness chọn product ngoài preferred category A từ pool hiện có, login form thật, VIEW/CART qua UI;
không recompute, so sánh cache/base/final/rank rồi reload Home chụp ảnh. WISHLIST và quick-add được
smoke riêng sau phép đo intent. Script dùng Chrome CDP + `ws` đã có trong frontend/node_modules, không cài thêm.
Chạy từ seed sạch để số event tăng có thể kiểm chứng; VIEW lặp trong 5 phút có thể được deduplicate.
Giữ ảnh/JSON ở backups, không công bố token/password. Các log/artifact không được commit.

## Chronological replay nhỏ

Sau baseline, dừng backend demo và chạy:

```powershell
powershell -File scripts/recommendation/run-demo.ps1 -Mode Replay
# terminal khác
node scripts/recommendation/measure-quality.cjs --replay
```

Runner chọn last CART/WISHLIST synthetic của A/B làm held-out tại t; b là mốc UTC 6 giờ gần nhất <=t.
Gọi CandidateScoringService hiện có với b, nên history và global popularity chỉ đọc event <=b;
serving HTTP không có session. Harness xác nhận computedAt=b trước đo P@12=hit/12, R@12=hit/1.
Catalog/static metadata và inventory không đổi trong fixture; đây không phải replay inventory lịch sử tổng quát.
Chỉ 2 user, mỗi người 1 held-out action từ generator; không suy diễn chất lượng thực hoặc tối ưu tham số theo số này.
Replay ghi đè snapshot/cache **chỉ demo**; muốn quay lại hiện tại, dừng rồi chạy Mode Seed (idempotent).

## Reset fixture (không drop DB)

Dừng backend/Chrome demo trước; backup demo nếu muốn giữ thao tác thử. Sau đó:

```powershell
powershell -File scripts/recommendation/run-demo.ps1 -Mode Reset
```

Wrapper truyền `--reset` cho runner. Chỉ xóa account khớp deterministic ID + email + full_name marker,
event thuộc account đó, dữ liệu phụ thuộc và cache/session owned. Không xóa catalog hoặc account khác.
Reset xong dừng process; Mode Seed tạo lại cùng IDs/dataset. Không dùng `docker compose down -v`.

## Replay cohort 24 user (10F 4b, không tuning)

Backup dev/demo bằng `pg_dump` trước khi chạy; lưu `data-fingerprint.cjs` trước/sau để so đủ 32 bảng dev.
Dừng backend demo cũ (đúng process của profile demo), build JAR mới. Không chạy hai bộ seed đồng thời.

```powershell
node scripts/recommendation/data-fingerprint.cjs step4b-before-fingerprints.json
powershell -File scripts/recommendation/run-demo.ps1 -Mode Seed -Cohort -SeedRunId phase10f-replay-v2
# terminal khác, Docker read và HTTP vào DB demo:
$env:DEMO_SEED_RUN_ID='phase10f-replay-v2'
node scripts/recommendation/replay-cohort.cjs
node --test scripts/recommendation/replay-metrics.test.cjs
```

- 24 fixture `demo-g{0..3}u{0..5}-phase10f-replay-v2@example.test`, marker và key seed riêng.
- 4 nhóm: áo nam; giày nam/nữ; đầm/quần nữ; jeans/thắt lưng nam. Mỗi nhóm 2 category, 2–3 brand.
- 14 sản phẩm/user được shuffle bằng Java Random seed cố định, không dùng điểm. 11 sản phẩm đầu có
  VIEW + CART/WISHLIST; 3 sản phẩm cuối chỉ CART/WISHLIST, hoàn toàn chưa có trong history user.
  25 event/user trên 7 ngày, tổng 600; 3 hành động cuối/user là 72 target.
- Profile **demo-replay** tự bật khi `-Cohort`: adapter chỉ đọc synthetic đúng seedRunId và `created_at < b`;
  không xóa event A/B, không sửa formula hoặc service chấm điểm. Current và trending dùng cùng b.
  Không dùng profile này cho demo A/B hay production. Không dùng kết quả lượt chưa cô lập seedRunId.
- HTTP current/trending dùng serving thật; random lấy 12 không lặp trong catalog ACTIVE/còn hàng,
  RNG seed `1042026 + userIndex`. Bootstrap percentile 95%, 1000 lần, resample user;
  lift current−trending dùng paired bootstrap. Không phải 24 user thật/24 quan sát độc lập hoàn toàn.
- Harness tôn trọng rate-limit login bằng bounded retry 429; có thể mất vài phút. Ba request/user
  phải giống nhau, không phải ba lần tái tạo toàn hệ thống. Không gửi session context vào replay.
- Chỉ model hóa temporal behavior; catalog/rating/tồn kho static. Generator cùng giả định category/brand,
  không chứng minh hiệu quả thật. Không chỉnh tham số sau khi xem kết quả.

Reset đúng cohort (không xóa A/B), sau khi dừng backend demo:

```powershell
powershell -File scripts/recommendation/run-demo.ps1 -Mode Reset -Cohort -SeedRunId phase10f-replay-v2
```

Sau replay, dừng process, bỏ biến `DEMO_SEED_RUN_ID`, chạy Mode Seed thường để phục hồi cache A/B và trending
tại thời điểm hiện tại; generator A/B không đổi. Khi muốn so lại dataset ban đầu không có cohort, reset cohort
rồi chạy Seed thường. Reset xóa dữ liệu fixture sở hữu, không thay catalog.

## Chọn fixture intent từ OnlineRanking thật

Trên cache A hiện tại, chạy probe ở port 48083 (backend demo phục vụ 48082 vẫn chạy):

```powershell
powershell -File scripts/recommendation/run-demo.ps1 -Mode Probe -Port 48083 *> backups/phase10f/step4b-ranking.log
# probe in JSON rồi app tiếp tục chạy; đợi DEMO_RANKING_PROBE, dừng đúng process probe
node scripts/recommendation/prepare-intent.cjs
```

Probe gọi OnlineRanking.score/diversify thật trên cùng pool/eligibility; so với sort không penalty.
`prepare-intent` liệt kê toàn bộ qualifier ngoài top-12, base≥final(hạng12)/maxSessionBoost,
ưu tiên jeans nam nếu có ≥2 qualifier cùng category, sau đó category ngoài sở thích, rồi base cao.
Ngưỡng này chỉ là điều kiện cần. Không có qualifier không được sửa điểm để ép demo.

Mở Chrome debug 9224 như hướng dẫn trên, Vite 45175 trỏ API demo 48082:

```powershell
node scripts/recommendation/browser-intent-demo.cjs
```

Login, VIEW/CART/WISHLIST qua nút UI thật cho 2–3 target cùng category, reload Home, so cache deep-equal,
lưu ảnh, request status và ID/rank/base/final. Tối đa ba lượt với session mới. Nếu không target vào top-12,
script ghi STOP và không chạy tiếp màn stock/PURCHASE; không được đổi tham số để vượt gate.
Ảnh/log/JSON/dump và credentials trong ignored paths, không commit token hoặc password.

Sau STOP chỉ phân tích chỉ đọc, không thử thêm fixture hoặc màn mới:

```powershell
node scripts/recommendation/explain-intent.cjs
node --test scripts/recommendation/replay-metrics.test.cjs scripts/recommendation/browser-intent-demo.test.cjs
```

Diagnostic đọc 9 pair của session vừa capture, gọi `RankingDiagnostic.java` bằng Java source launcher trên
`backend/target/classes` sau build. Score/rank diagnostic dùng evaluationTime riêng được ghi rõ trong JSON;
không nhận chúng là finalScore HTTP của item không được trả về. Lệnh không ghi DB/cache.
Kết quả thực tế và các màn chưa chạy xem [báo cáo 4b–6](../../docs/progress/2026-10-15-phase-10f-step4b-6.md).
