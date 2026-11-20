# Nhật ký cập nhật production ngày 20/11/2026

Tài liệu ghi lệnh đã thực thi và tác dụng để thực hành lại trên Windows PowerShell và Ubuntu. Bắt đầu 20/11 và triển khai backend mới lúc khoảng **00:04 ngày 21/11/2026, giờ Việt Nam**. Không chứa mật khẩu, khóa riêng, JWT hay nội dung `.env`.

## 1. Phạm vi và phiên bản

- Frontend: Vercel tại `https://hcll.me`.
- Backend: Azure VM `vm-hcl-fashion-demo`, SSH `azureuser@13.70.25.34`.
- Thư mục production: `/opt/hcl-fashion/production`.
- Master sau merge: `4f60483ae3b1ca4f17d30b2a1f8419d4898ecb15`.
- Backend trước cập nhật: `hcl-fashion-backend:8905807`.
- Release đã triển khai: `hcl-fashion-backend:4f60483-notification-jwt`, gồm master và bản sửa API thông báo bên dưới. Không được mô tả artifact này là master nguyên trạng.

## 2. Rà soát và vấn đề tìm thấy

Đã đối chiếu thay đổi từ release cũ, controller/security, các cờ nghiệp vụ, scheduler, provider, queue, cấu hình production và toàn bộ test tự động. Việc này không thay thế việc chạy mọi tình huống người dùng hay xác nhận mọi tích hợp ngoài bằng giao dịch thực.

Các cờ trên VM trước release: ZaloPay bật; đối soát ZaloPay, hết hạn đơn, scheduler gợi ý, freshness và purchase backfill đều tắt. Google, SMTP, Cloudinary và khóa ZaloPay đều đã có cấu hình. Không có payment transaction PENDING, cũng không có đơn ZaloPay PENDING đang hoạt động tại preflight.

Phát hiện lỗi thực trong `NotificationController`: dùng `@AuthenticationPrincipal UserDetails` trong hệ thống dùng JWT. Đổi bốn test sang JWT đã tái hiện **4/4 API trả 500**. Bản sửa nhận `Jwt` và lấy UUID từ `jwt.getSubject()`, giữ nguyên API và phân quyền. Sau sửa, bốn test JWT đạt. Source patch được lưu và kiểm tra hash để tái tạo chính xác artifact ngoài master.

Frontend công khai đã trả stylesheet `/assets/index-DXuMzdv8.css`, trùng stylesheet build local và chứa `width:fit-content` của ô số lượng. GitHub commit-status API không truy cập được bằng truy vấn không xác thực (404), nên chưa dùng nó để xác nhận deployment SHA của Vercel.

## 3. Các lệnh trên Windows: kiểm tra source và build

Chạy tại `D:\hcl-fashion-ecommerce` trừ khi có `Set-Location`.

```powershell
git status --short
git branch --show-current
git remote -v
git fetch --prune origin
git log -3 --oneline origin/master
git rev-parse HEAD origin/master
git diff --stat HEAD origin/master
git merge-base --is-ancestor HEAD origin/master
git diff --quiet origin/master -- backend frontend infrastructure
git diff --stat 8905807 origin/master -- backend frontend infrastructure
```

| Lệnh | Tác dụng và kết quả |
|---|---|
| `git status --short` | Phân biệt thay đổi local với mã đã commit; tránh đưa nhầm file vào release. |
| `git branch --show-current` | Checkout làm việc là `dev`; không đổi nhánh hay reset dữ liệu. |
| `git remote -v` | Xác định đúng repository nguồn. |
| `git fetch --prune origin` | Cập nhật remote refs, không merge hoặc ghi đè file đang làm. |
| `git log -3 --oneline origin/master` | Xác nhận merge mới `4f60483` chứa commit sửa số lượng `e7bc8df`. |
| `git rev-parse HEAD origin/master` | Lấy SHA đầy đủ để ghi nhận nguồn release. |
| `git diff --stat HEAD origin/master` | Ban đầu không có khác biệt tree ứng dụng. |
| `git merge-base --is-ancestor HEAD origin/master` | Exit 0 xác nhận commit local nằm trong lịch sử master. |
| `git diff --quiet origin/master -- backend frontend infrastructure` | Exit 0 trước hotfix xác nhận các thư mục ứng dụng khớp master. |
| `git diff --stat 8905807 origin/master -- ...` | Thấy 129 file ứng dụng/test thay đổi; xác định migration mới V24. |

```powershell
Set-Location D:\hcl-fashion-ecommerce\frontend
node node_modules/typescript/bin/tsc -b
node node_modules/vite/bin/vite.js build
node node_modules/eslint/bin/eslint.js .
node node_modules/vitest/vitest.mjs run
Set-Location D:\hcl-fashion-ecommerce\backend
mvn.cmd -B -ntp "-Dlogging.level.root=WARN" clean verify
mvn.cmd -B -ntp "-Dtest=NotificationControllerTest" test
mvn.cmd -B -ntp "-Dlogging.level.root=WARN" verify
Set-Location D:\hcl-fashion-ecommerce
git diff --check
```

- `Set-Location`: chuyển đúng thư mục dự án trước khi gọi toolchain.
- `tsc -b`: kiểm tra kiểu TypeScript theo project references.
- `vite ... build`: tạo bundle production. Build kiểm tra local không được chép lên Vercel bằng tay trong đợt này.
- `eslint .`: kiểm tra quy tắc code frontend.
- `vitest ... run`: chạy toàn bộ test frontend một lần, không mở watch mode. Kết quả: **39 file, 263 test đạt**.
- `mvn ... clean verify`: xóa output build cũ, biên dịch, chạy test và integration test hiện có, đóng gói JAR. Lần đầu: **529 test, 0 failure, 0 error, 8 skipped**.
- `mvn -Dtest=NotificationControllerTest test`: chạy test hồi quy JWT sau khi đổi cách xác thực trong test và trước khi sửa controller; thất bại 4 test là bằng chứng tái hiện lỗi, không phải kết quả release.
- `mvn ... verify`: kiểm tra lại toàn bộ backend sau khi sửa controller, đồng thời đóng gói JAR cuối. Kết quả cuối vẫn **529 test, 0 failure, 0 error, 8 skipped; BUILD SUCCESS**, khoảng 3 phút 54 giây.
- `git diff --check`: phát hiện lỗi whitespace trong patch.

Tám test bỏ qua thuộc nhóm có điều kiện như browser/provider sandbox, benchmark và evidence. Không bật chúng hàng loạt trên production. Kiểm tra provider thực trong đợt này được ghi riêng bên dưới.

## 4. Các lệnh SSH, staging và preflight

```powershell
$deployKey = 'C:\Users\ADMIN\Downloads\hcl-fashion-demo-key.pem'
ssh -o BatchMode=yes -o ConnectTimeout=12 -i $deployKey azureuser@13.70.25.34 'hostname; date -Is; uptime; sudo -n docker ps; sudo -n docker compose version; test -f /opt/hcl-fashion/production/.env && echo PRODUCTION_ENV_EXISTS'
scp -o ConnectTimeout=20 -i $deployKey .local/deploy-preflight-4f60483.sh azureuser@13.70.25.34:/home/azureuser/deploy-preflight-4f60483.sh
ssh -o BatchMode=yes -o ConnectTimeout=20 -i $deployKey azureuser@13.70.25.34 'bash /home/azureuser/deploy-preflight-4f60483.sh'
ssh -o BatchMode=yes -o ConnectTimeout=20 -i $deployKey azureuser@13.70.25.34 'mkdir -p /home/azureuser/release-4f60483'
scp -o ConnectTimeout=20 -i $deployKey .local/deploy-backup-4f60483.sh .local/deploy-rehearsal-4f60483.sh .local/deploy-providers-4f60483.py infrastructure/production/data-manifest.sql backend/src/main/resources/db/migration/V24__cart_recommendation_telemetry.sql azureuser@13.70.25.34:/home/azureuser/release-4f60483/
ssh -o BatchMode=yes -i $deployKey azureuser@13.70.25.34 'python3 /home/azureuser/release-4f60483/deploy-providers-4f60483.py'
```

- `$deployKey`: đường dẫn khóa trên máy cá nhân; khóa không được upload.
- `ssh -i`: xác thực bằng khóa để chạy lệnh trên VM. `BatchMode` không treo chờ nhập mật khẩu; `ConnectTimeout` giới hạn thời gian kết nối.
- `hostname/date/uptime`: xác nhận đúng VM, thời gian và trạng thái hoạt động.
- `sudo -n`: chỉ dùng quyền sudo đã có, không chờ nhập password.
- `docker ps`: xác nhận backend cũ và các service healthy, chỉ Caddy mở port public.
- `docker compose version`: xác minh CLI Compose trên VM.
- `test -f`: chỉ kiểm tra có `.env`; không in secrets.
- `scp`: chuyển script/source SQL vào staging; chưa thay code hoặc DB đang phục vụ.
- `mkdir -p`: tạo staging nếu chưa có.
- Script preflight dùng `docker compose ... config --quiet` để validate cấu hình mà không in secrets; chỉ in cờ chức năng, provider có cấu hình hay không, counts, Flyway, queue và tài nguyên.
- Script provider đọc secrets ngay trên VM: SMTP STARTTLS/login thành công **235** nhưng không gửi email; Cloudinary ping thành công nhưng không sửa asset; ZaloPay sandbox query giao dịch cũ trả **return_code=1**, không tạo thanh toán mới.

Alias dùng trong các script Ubuntu:

```bash
cd /opt/hcl-fashion/production
dc() { sudo -n docker compose --env-file .env -f compose.yml "$@"; }
dc config --quiet
dc exec -T postgres psql -X -v ON_ERROR_STOP=1 -U fashion_user -d fashion_ecommerce_db
dc exec -T rabbitmq rabbitmqctl list_queues name messages_ready messages_unacknowledged consumers
df -h /opt
free -h
curl -fsS --max-time 20 https://api.hcll.me/api/actuator/health
```

- `dc`: rút gọn Compose nhưng luôn dùng đúng `.env` và file production, không dùng root Compose local.
- `exec -T`: chạy trong container, không cấp terminal tương tác; phù hợp script/SQL stdin.
- `psql -X`: bỏ cấu hình cá nhân; `ON_ERROR_STOP=1` dừng khi SQL lỗi.
- `rabbitmqctl list_queues`: kiểm tra backlog và consumer; tất cả queue production lúc preflight không có tin đang chờ.
- `df/free`: kiểm tra chỗ trống đĩa/RAM trước khi load/build image.
- `curl -fsS`: HTTPS phải thành công; không bỏ xác minh chứng chỉ TLS.

## 5. Artifact và sự cố Docker Hub

Đã thử build chuẩn hai lần:

```powershell
docker build --platform linux/amd64 --label org.opencontainers.image.revision=4f60483ae3b1ca4f17d30b2a1f8419d4898ecb15 --label org.opencontainers.image.source=https://github.com/CongLapDev/Fashion-Ecommerce-Recommendation-System -t hcl-fashion-backend:4f60483 backend
```

Lệnh dùng multi-stage Dockerfile của repo nhưng thất bại khi Docker Desktop không phân giải được `registry-1.docker.io`. Không triển khai một image build thất bại.

Đường thay thế đã kiểm tra: dùng runtime production đã có, Java Temurin **21.0.13**, Linux amd64, non-root user `app`; thay `/app/app.jar` bằng JAR vừa kiểm thử. Không đưa `.env` hay source credential vào build context. Image local cache có ID:

```text
sha256:18c264cee3583b1ab0119bd8dc40242f71ee7806dc20f99c02cd2aa7808d66f5
```

Guard lần đầu đã dừng an toàn vì ID image trên Azure khác cache local. Đã inspect image VM và chạy `java -version` trực tiếp, xác nhận đúng revision cũ `8905807`, user `app`, Linux amd64 và Java 21.0.13. Runtime parent thực tế trên Azure được pin trong release cuối là:

```text
sha256:16753a14613e791ce7c394db6018b99fdf62ed611714084a1a4da14402f264dc
```

Đã đóng gói và chuyển thử artifact master nguyên trạng trước khi phát hiện hotfix:

```powershell
docker image ls --format '{{.Repository}}:{{.Tag}} {{.ID}}'
docker run --rm --network none --entrypoint java hcl-fashion-backend:8905807 -version
New-Item -ItemType Directory -Path .local/release-4f60483 -Force
Copy-Item -LiteralPath backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar -Destination .local/release-4f60483/app.jar
docker build --pull=false --network=none --platform linux/amd64 -t hcl-fashion-backend:4f60483 .local/release-4f60483
docker run --rm --network none --entrypoint sha256sum hcl-fashion-backend:4f60483 /app/app.jar
docker save -o .local/release-4f60483/backend-4f60483.tar hcl-fashion-backend:4f60483
Get-FileHash .local/release-4f60483/backend-4f60483.tar -Algorithm SHA256
scp -C -o ConnectTimeout=20 -i $deployKey .local/release-4f60483/backend-4f60483.tar azureuser@13.70.25.34:/home/azureuser/release-4f60483/backend-4f60483.tar
ssh -o BatchMode=yes -i $deployKey azureuser@13.70.25.34 'sha256sum /home/azureuser/release-4f60483/backend-4f60483.tar'
```

- `--network none`: quá trình kiểm tra/đóng gói này không cần truy cập provider hay DB.
- `Copy-Item`: lấy đúng JAR build thành công, không phải JAR cũ.
- `docker run ... sha256sum`: đọc lại hash JAR bên trong image để đối chiếu artifact.
- `docker save -o`: xuất binary tar trực tiếp; không pipe binary qua PowerShell text redirection.
- `scp -C`: truyền qua SSH và nén trên đường truyền.
- SHA256 tar ở hai máy đều là `0145765de48a849c08d3227ccf79cf0b276c5d7e7823406fdd783d78cc53495a`.
- Artifact master thử này **không phải artifact cuối** vì chưa có hotfix JWT. Không dùng tag này để thay backend.

## 6. Sao lưu, thử migration và deploy

Backup và thử migration đã hoàn tất. Lệnh thử đầu tiên từng bị SSH timeout trước khi chạy; chỉ lần thực thi có log và hash thành công mới được tính vào kết quả.

Script backup tạo thư mục riêng, quyền hạn chế; dừng backend khi chụp snapshot và tự khởi động lại backend cũ dù bước kiểm tra gặp lỗi. Database và cấu hình chỉ được giữ trên VM trong đợt này, không tải dump chứa dữ liệu người dùng về máy cá nhân.

Lệnh Ubuntu trong script backup và tác dụng:

```bash
umask 077
mkdir -m 700 /opt/hcl-fashion/backups/pre-4f60483-20261120
cp -p .env compose.yml Caddyfile /opt/hcl-fashion/backups/pre-4f60483-20261120/
dc stop backend
dc exec -T postgres pg_dump -U fashion_user -d fashion_ecommerce_db -Fc --no-owner --no-privileges -f /tmp/pre-4f60483.dump
dc cp postgres:/tmp/pre-4f60483.dump /opt/hcl-fashion/backups/pre-4f60483-20261120/database.dump
dc exec -T postgres pg_restore --list /tmp/pre-4f60483.dump
dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -At -v ON_ERROR_STOP=1 -f /tmp/manifest-4f60483.sql
sha256sum /opt/hcl-fashion/backups/pre-4f60483-20261120/database.dump
dc start backend
```

- `umask 077`, `mkdir -m 700`: chỉ tài khoản vận hành có quyền với backup mới.
- `cp -p`: giữ bản `.env`, Compose và Caddy trước release để khôi phục cấu hình khi cần.
- `stop backend`: ngừng writer/scheduler, không dừng DB hay xóa volume.
- `pg_dump -Fc`: snapshot định dạng custom, kèm schema và dữ liệu; file binary tạo trong container.
- `dc cp`: copy binary, không làm hỏng encoding.
- `pg_restore --list`: đọc mục lục để kiểm tra archive.
- `psql ... manifest`: ghi số dòng mọi bảng, Flyway và kiểm tra variant thiếu inventory.
- `sha256sum`: fingerprint để kiểm tra file backup.
- `start backend`: mở lại bản cũ trong lúc chuẩn bị release.

Lệnh thử V24 chạy trên **DB mới cách ly**, không chạy raw SQL này trên DB production:

```bash
dc exec -T postgres createdb -U fashion_user deploy_check_4f60483
dc exec -T postgres pg_restore -U fashion_user -d deploy_check_4f60483 --no-owner --no-privileges --exit-on-error --single-transaction /tmp/pre-4f60483.dump
dc cp /home/azureuser/release-4f60483/V24__cart_recommendation_telemetry.sql postgres:/tmp/V24-4f60483.sql
dc exec -T postgres psql -X -U fashion_user -d deploy_check_4f60483 -v ON_ERROR_STOP=1 --single-transaction -f /tmp/V24-4f60483.sql
```

- `createdb`: tạo đích kiểm tra riêng; script dừng nếu DB tên này đã tồn tại.
- `pg_restore`: phục hồi backup vào DB kiểm tra, một transaction, lỗi thì dừng.
- `psql --single-transaction`: thử nguyên vẹn migration mở rộng placement/pool/item-origin.
- Đây là thử SQL migration; Flyway chỉ ghi V24 thật khi image mới khởi động trên DB production.

Sau khi backend verify cuối đạt, thực thi các lệnh sau trên PowerShell:

```powershell
git diff --binary --output=.local/release-4f60483/source.patch origin/master -- backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java backend/src/test/java/com/conglapdev/fashionecommerce/notification/controller/NotificationControllerTest.java
Get-FileHash backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar -Algorithm SHA256
Get-FileHash .local/release-4f60483/source.patch -Algorithm SHA256
Copy-Item -LiteralPath backend/target/fashion-ecommerce-backend-0.0.1-SNAPSHOT.jar -Destination .local/release-4f60483/app.jar
scp -o ConnectTimeout=20 -i $deployKey .local/deploy-backup-4f60483.sh .local/deploy-rehearsal-4f60483.sh .local/deploy-release-4f60483.sh .local/release-4f60483/Dockerfile .local/release-4f60483/source.patch azureuser@13.70.25.34:/home/azureuser/release-4f60483/
scp -C -o ConnectTimeout=20 -i $deployKey .local/release-4f60483/app.jar azureuser@13.70.25.34:/home/azureuser/release-4f60483/app.jar
ssh -o BatchMode=yes -i $deployKey azureuser@13.70.25.34 'sha256sum /home/azureuser/release-4f60483/app.jar /home/azureuser/release-4f60483/source.patch; bash /home/azureuser/release-4f60483/deploy-backup-4f60483.sh && bash /home/azureuser/release-4f60483/deploy-rehearsal-4f60483.sh'
```

- `git diff --binary --output`: lưu chính xác hai file hotfix so với master, bằng cơ chế ghi file của Git để tránh encoding PowerShell. Patch không chứa credential.
- Hai lệnh `Get-FileHash`: hash JAR và patch, phục vụ xác minh độc lập trên VM.
- `Copy-Item`: thay JAR staging thử ban đầu bằng JAR cuối có hotfix.
- `scp` đầu: cập nhật script và source patch; lệnh tiếp theo chỉ chuyển JAR khoảng 76 MB.
- `sha256sum` trên VM: hai hash phải trùng local trước khi release được phép chạy.
- `bash ...backup && bash ...rehearsal`: thử migration chỉ khi backup thành công.

Dockerfile đóng gói cuối chỉ có hai dòng:

```dockerfile
FROM hcl-fashion-backend:8905807
COPY --chown=app:app app.jar /app/app.jar
```

- `FROM`: tái sử dụng đúng runtime VM đã xác minh; guard ngoài Dockerfile kiểm tra ID chính xác trước build.
- `COPY --chown`: thay ứng dụng bằng JAR đã kiểm thử và giữ ownership `app`; giữ nguyên entrypoint `java -jar /app/app.jar` và user non-root của image gốc.

Do SSH liên tục ngắt giữa lúc build, lệnh chạy foreground chưa hoàn thành đã được kiểm tra lại bằng `pgrep` và `docker image ls`: không có tiến trình release/build còn chạy, backend vẫn là bản cũ. Sau đó chạy độc lập trên VM:

```powershell
scp -o ConnectTimeout=10 -o ConnectionAttempts=3 -i $deployKey .local/deploy-runner-4f60483.sh azureuser@13.70.25.34:/home/azureuser/release-4f60483/deploy-runner-4f60483.sh
ssh -o BatchMode=yes -o ConnectTimeout=10 -o ConnectionAttempts=3 -o ServerAliveInterval=5 -o ServerAliveCountMax=2 -i $deployKey azureuser@13.70.25.34 'nohup flock -n /home/azureuser/release-4f60483/release.lock bash /home/azureuser/release-4f60483/deploy-runner-4f60483.sh > /home/azureuser/release-4f60483/runner.log 2>&1 < /dev/null & echo RELEASE_RUNNER_STARTED'
```

- `ConnectionAttempts=3`: thử kết nối hữu hạn khi mạng chập chờn; không phải chạy lại ba lần nghiệp vụ.
- `ServerAliveInterval/ServerAliveCountMax`: phát hiện SSH chết thay vì treo vô hạn.
- `nohup`: release tiếp tục chạy khi SSH mất kết nối.
- `flock -n`: lấy khóa độc quyền, không khởi động release thứ hai nếu đang có một release chạy.
- `> ... 2>&1 < /dev/null &`: chuyển stdout/stderr sang log VM, ngắt stdin và chạy nền.
- Runner kiểm tra `release.exit`; đã thành công thì không tự chạy lại. Runner ghi exit code thực vào `release.exit` sau khi script kết thúc. Thực tế **exit code 0**.

Các lệnh trọng tâm trong script release Ubuntu:

```bash
test -s "$backup/database.dump"
test -s "$backup/.env"
test -s "$stage/rehearsal-passed.txt"
test "$(sha256sum "$stage/app.jar" | cut -d' ' -f1)" = "$jar_hash"
test "$(sha256sum "$stage/source.patch" | cut -d' ' -f1)" = "$patch_hash"
sudo -n docker build --pull=false --network=none --platform linux/amd64 \
  --label org.opencontainers.image.revision=4f60483ae3b1ca4f17d30b2a1f8419d4898ecb15 \
  --label io.hcl-fashion.source.modified=true \
  --label io.hcl-fashion.runtime.parent=sha256:16753a14613e791ce7c394db6018b99fdf62ed611714084a1a4da14402f264dc \
  --label "io.hcl-fashion.source.patch.sha256=$patch_hash" \
  --label "io.hcl-fashion.artifact.sha256=$jar_hash" \
  -t hcl-fashion-backend:4f60483-notification-jwt "$stage"
sudo -n docker run --rm --network none --entrypoint sha256sum hcl-fashion-backend:4f60483-notification-jwt /app/app.jar
chmod 600 .env
dc config --quiet
dc up -d --no-deps --wait --wait-timeout 240 backend
dc ps
dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -Atc 'SELECT version,checksum,success FROM flyway_schema_history ORDER BY installed_rank;'
dc exec -T backend printenv ZALOPAY_ENABLED ZALOPAY_RECONCILIATION_ENABLED ORDER_EXPIRATION_ENABLED RECOMMENDATION_SCHEDULER_ENABLED RECOMMENDATION_FRESHNESS_ENABLED PURCHASE_BACKFILL_ENABLED
curl -fsS --retry 5 --retry-delay 3 --retry-all-errors --max-time 20 https://api.hcll.me/api/actuator/health
```

- `test`: dừng ngay nếu thiếu backup, chưa rehearsal hoặc hash không khớp. Script còn kiểm tra đúng parent image và không còn đơn ZaloPay PENDING đang hoạt động trước khi bật expiry.
- `docker build --pull=false`: dùng runtime đã có trên VM; không cần kéo Docker Hub. `--network=none` không cho build truy cập provider/DB.
- `--label`: ghi master nền, trạng thái có patch, hash patch/JAR và parent runtime để audit. Không gắn nhãn nhầm thành master nguyên trạng.
- Trước `chmod`, script Python chỉ cập nhật `BACKEND_IMAGE` và sáu cờ ở bảng kết quả, giữ các secret/callback/origin còn lại. Không sao chép `.env` local lên VM.
- `chmod 600`: giới hạn quyền đọc file cấu hình production.
- `config --quiet`: validate Compose sau khi chỉnh `.env`.
- `up ... backend`: recreate **riêng backend**, không khởi tạo lại DB/Redis/RabbitMQ/Caddy; đợi health tối đa 240 giây. Flyway áp dụng V24 khi backend mới khởi động.
- `ps`: xác nhận image/container mới thực sự chạy, không chỉ có image trong cache.
- `psql ... flyway_schema_history`: V24 phải `success=true` và giữ checksum các version cũ.
- `printenv` chỉ sáu tên được phép: xác nhận cờ trong container thực tế, không in cả môi trường.
- `curl --retry`: kiểm tra public HTTPS với số lần thử có giới hạn.

## 7. Kiểm tra sau triển khai và giới hạn

Script smoke `.local/deploy-smoke-4f60483.mjs` đọc tài khoản test sẵn có từ `.env.test.local`, giữ JWT trong RAM và logout khi xong. Đã kiểm tra thực: catalog/public cards, cart recommendations/bestsellers, đăng nhập, profile/cart/wishlist/order, hai GET thông báo, admin catalog/inventory/order/user/return/review/coupon/dashboard, recommendation metrics, warm-up candidate cho người dùng hiện có, SSE và CORS. Cả bốn API thông báo được bao phủ bằng JWT regression tests.

```powershell
node .local/deploy-smoke-4f60483.mjs
node .local/deploy-browser-4f60483.mjs
scp -o ConnectTimeout=10 -o ConnectionAttempts=3 -i $deployKey .local/deploy-after-4f60483.sh azureuser@13.70.25.34:/home/azureuser/release-4f60483/deploy-after-4f60483.sh
ssh -o BatchMode=yes -o ConnectTimeout=10 -o ConnectionAttempts=3 -i $deployKey azureuser@13.70.25.34 'bash /home/azureuser/release-4f60483/deploy-after-4f60483.sh'
```

- Smoke API có **40 mục kiểm tra đạt**, gồm 401 mong đợi khi chưa đăng nhập admin. Hai GET thông báo đã sửa trả 200 với access token thực. Hai PUT thông báo được kiểm chứng bằng JWT regression test; không đánh dấu đã đọc hàng loạt thông báo thật chỉ để thử.
- Browser smoke dùng Chrome thật: đăng nhập admin, bảy trang quản trị, ô số lượng 114px ở 1440px/390px, thao tác tăng giảm và menu mobile. Script đợi transition kết thúc trước khi chụp ảnh mobile.
- Script `deploy-after`: đối chiếu image/JAR, cờ, counts và trạng thái order/payment, Flyway, cache Redis, queue và log mới.

Không tự tạo đơn thanh toán mới, không nhập thẻ, không gửi email thử, không re-upload/xóa Cloudinary, không reset/reseed database và không xóa volume/queue. Kết quả SMTP login và ZaloPay query không được mô tả thành bằng chứng giao hàng email hay thanh toán hosted-page mới thành công. Google có client ID nhưng cần tương tác chủ tài khoản để kiểm tra đăng nhập thực.

## 8. Kết quả cuối

**Backend production đã cập nhật thành công; HTTPS health UP.**

| Mục | Kết quả |
|---|---|
| Image đang chạy | `hcl-fashion-backend:4f60483-notification-jwt` |
| Image ID trên Azure | `sha256:76df21c9a8bb45d1b9f5fbdaf4ac36b2377d722fcdcd82ab5fc0ccdfdd9dbe9a` |
| JAR SHA256 trong container | `a18168d6d2f19a9eb4d7e8e2648e0dae5d829d79843d0fd2e2b503defa453d46` |
| Source patch SHA256 | `db61ee9c0fabd4e619265ac73266ea48f8817fd035ec9fdfc9f41b4456c9afb5` |
| PostgreSQL backup | `/opt/hcl-fashion/backups/pre-4f60483-20261120/database.dump` |
| Backup SHA256 | `98d3f2f1077df7552425386d3496d5445467c979084dd4d1c41c3ba425e9df76` |
| Migration | V24 thành công, checksum `1511786752`, 0 migration lỗi |
| Backend verify cuối | 529 tests; 0 failures/errors; 8 skipped |
| Frontend | TypeScript/build/lint đạt; 263 tests đạt |
| Provider | SMTP auth 235; Cloudinary ping OK; ZaloPay sandbox query return_code 1 |
| API smoke | PASS; 40 mục kiểm tra, warm-up 2 users |
| Browser smoke | PASS cuối, 11 mục; desktop 1440px/mobile 390px, menu mobile mở/đóng; 0 pageerror và 0 API lỗi |
| RabbitMQ | Các consumer nghiệp vụ hoạt động; 0 ready/unacked, DLQ 0 |
| Gợi ý | 2 profile được tính mới, mỗi user 150 candidates; `rec:trending` có TTL |

Các cờ nghiệp vụ đã kiểm tra trong **container production**:

```dotenv
ZALOPAY_ENABLED=true
ZALOPAY_RECONCILIATION_ENABLED=true
ORDER_EXPIRATION_ENABLED=true
RECOMMENDATION_SCHEDULER_ENABLED=true
RECOMMENDATION_FRESHNESS_ENABLED=true
PURCHASE_BACKFILL_ENABLED=true
```

DevTools production vẫn tắt; health vẫn ẩn chi tiết nội bộ. `MANAGEMENT_HEALTH_MAIL_ENABLED=false` chỉ loại SMTP login khỏi health probe, không tắt gửi email trong ứng dụng. Tác vụ backfill đã chạy lúc khởi động, `inserted=0`, đúng với đối soát không thiếu lịch sử mua hàng.

Đối soát dữ liệu trước/sau:

| Dữ liệu | Trước | Sau |
|---|---:|---:|
| Sản phẩm | 300 | 300 |
| Người dùng | 2 | 2 |
| Đơn hàng | 27 | 27 |
| Review | 1 | 1 |
| Biến thể | 2.340 | 2.340 |
| Ảnh sản phẩm | 1.247 | 1.247 |
| Bản ghi tồn kho | 2.340 | 2.340 |
| Biến thể thiếu tồn kho | 0 | 0 |

Phân bố trạng thái order/payment giữ nguyên. Đăng nhập smoke có thể thêm refresh session và security audit; xem trang sản phẩm có thể ghi hành vi xem. Profile/cache gợi ý được cập nhật có chủ đích. Không tạo đơn, thanh toán, coupon hoặc review mới.

Mã nguồn hotfix và biên bản được đưa vào đợt đồng bộ `dev`/`master` sau triển khai theo yêu cầu của chủ dự án. Bản triển khai được truy vết bằng master nền cộng source patch/hash lưu ở staging VM. Frontend không cần thay đổi code: stylesheet sửa số lượng đã hiện diện công khai và browser production đã kiểm tra. Việc commit cùng mã nguồn đã kiểm thử không yêu cầu build lại backend chỉ để đổi nhãn image.

### Đồng bộ source local và Git sau deployment

Sáu cờ nghiệp vụ trong `.env` local đã cùng là `true`; file này tiếp tục được Git ignore. Local giữ riêng secrets, database, callback và origin của môi trường phát triển.

Đã kiểm tra trực tiếp local qua `127.0.0.1:8080`: health `UP`, đăng nhập bằng JWT trả 200, `GET /v1/notifications` và `GET /v1/notifications/unread-count` đều trả 200. Patch Java/test local có SHA256 trùng patch đã deploy; không có thay đổi source mới cần chạy lại toàn bộ test đã đạt. Hai tài liệu được kiểm tra không chứa giá trị secret lấy từ cấu hình local trước khi stage.

Quy trình đồng bộ, không force-push:

```powershell
git fetch --prune origin
git merge --ff-only origin/master
git add -- backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java backend/src/test/java/com/conglapdev/fashionecommerce/notification/controller/NotificationControllerTest.java docs/deployment/production-update-2026-11-20.md production-update-20261120.md
git diff --cached --name-status
git diff --cached --check
git commit -m "fix: align notification JWT handling and document production release"
git push origin dev
git switch master
git merge --ff-only origin/master
git merge --ff-only dev
git push origin master
git switch dev
git fetch --prune origin
git rev-parse dev origin/dev master origin/master
git rev-list --left-right --count dev...origin/dev
git rev-list --left-right --count master...origin/master
git diff --exit-code dev master
git status --short
```

- Fast-forward `dev` lên merge master hiện có trước khi commit để giữ nguyên lịch sử PR đã merge.
- `git add --` chỉ stage hai file hotfix và hai tài liệu, không stage `.env`, PEM, log hay backup.
- Kiểm tra staged diff trước commit, rồi push `dev`.
- Master được fast-forward qua remote master hiện có và commit mới trên dev, giữ toàn bộ lịch sử mà không ghi đè nhánh.
- Cuối quy trình, bốn ref phải cùng SHA; divergence từng cặp local/remote phải `0/0`, diff hai nhánh phải rỗng và working tree sạch.

Thực tế khi checkout master cũ, Windows không cho unlink file Word đang mở `deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx`, nên merge đã dừng trước khi ghi đè file. File trên ổ có blob hash **trùng hoàn toàn** với bản dev: `640d3a4124aeb826c7e5d0d3280c5cd5bc33517b`. Đã xử lý bằng cách chỉ khôi phục index rồi trở về dev, không ghi/xóa/di chuyển file Word:

```powershell
$syncDoc = 'deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx'
$syncDocExpected = git rev-parse "dev:$syncDoc"
$syncDocActual = git hash-object -- $syncDoc
if ($syncDocExpected -ne $syncDocActual) { throw 'Word file content differs; preserve it without switching' }
git restore --source=dev --staged -- $syncDoc
git switch dev
git status --short
git hash-object -- $syncDoc
git rev-parse "dev:$syncDoc"
```

Sau khi ghi nhận cách xử lý này vào báo cáo và commit tài liệu trên dev, master được fast-forward mà không checkout:

```powershell
git push origin dev
git merge-base --is-ancestor master dev
git fetch . dev:master
git push origin master
git fetch --prune origin
git rev-parse dev origin/dev master origin/master
git ls-remote origin refs/heads/dev refs/heads/master
git rev-list --left-right --count dev...origin/dev
git rev-list --left-right --count master...origin/master
git diff --exit-code dev master
git status --short
```

`git fetch . dev:master` lấy ref dev từ chính repository local và cập nhật master bằng fast-forward; không có dấu `+`, không force-push và không checkout working tree. `merge-base --is-ancestor` phải exit 0 trước bước này. Vì thế file Word đang mở không bị tác động, trong khi lịch sử và tree cuối của hai nhánh vẫn giống nhau.

## 8.1. File kết quả để học và kiểm tra lại

- `.local/production-4f60483-notification-backend-verify.log`: verify cuối sau hotfix.
- `.local/production-notification-jwt-before.log`: bốn test thất bại tái hiện lỗi trước sửa.
- `.local/production-4f60483-frontend-build.log`, `.local/production-4f60483-frontend-tests.log`: kết quả frontend.
- `.local/production-4f60483-preflight.log`: cờ/config presence và dữ liệu trước release, không có secret.
- `.local/production-4f60483-providers.json`: kết quả đăng nhập/ping/query provider.
- `.local/production-4f60483-backup-rehearsal.log`: backup và thử V24 trên clone.
- `.local/production-4f60483-api-smoke.json`: 40 mục API smoke.
- `.local/production-4f60483-browser-smoke.json`: 11 mục browser smoke cuối.
- `.local/production-4f60483-after.log`: đối soát runtime và dữ liệu cuối.
- `.local/production-quantity-390.png`, `.local/production-recommendation-metrics-mobile.png`: ảnh kiểm tra giao diện thực.
- VM `/home/azureuser/release-4f60483/release.log`, `release.exit`: log và exit code của tiến trình deploy độc lập.
- VM `/opt/hcl-fashion/backups/pre-4f60483-20261120/`: backup DB/config, manifest trước/sau và image cũ.

Các file `.local` và backup không được commit. Không upload log kiểm thử đầy đủ hoặc dump vào repository public; chúng chỉ phục vụ kiểm chứng tại máy/VM của chủ dự án.

## 8.2. Khi cần rollback

Chưa chạy rollback trong đợt này. Image cũ và cấu hình trước release được giữ lại, nhưng phải kiểm tra tương thích frontend/backend/schema trước khi đổi image: frontend mới có contract giỏ hàng mới và V24 đã mở rộng schema telemetry. Không coi việc đổi `BACKEND_IMAGE` là đủ để rollback toàn hệ thống, không restore ghi đè DB đang phục vụ một cách tự động. Bản backup có thể thiếu các giao dịch phát sinh sau thời điểm chụp.

## 9. Chẩn đoán kết nối và lưu ý khi thực hiện lại

Đã dùng `ssh ... ConnectTimeout`, `curl.exe -I --max-time`, `Resolve-DnsName`, `Get-Process`, `Get-CimInstance Win32_OperatingSystem` và `Get-DnsClientServerAddress` để kiểm tra kết nối/RAM. Có thời điểm máy còn khoảng 868 MiB RAM và SSH/DNS/HTTPS timeout; kết nối phục hồi sau khi test kết thúc. Đây là quan sát tương quan, không kết luận nguyên nhân duy nhất là RAM. Không đổi DNS, firewall hay cấu hình mạng hệ thống.

Một số lệnh chẩn đoán đầu tiên không hợp PowerShell (brace expansion của Bash, hoặc Go-template có dấu quote); đã thay bằng truy vấn thư mục/JSON tương thích. Không dùng kết quả lỗi của chúng làm bằng chứng release.

Không chạy `docker compose down -v`, `docker volume prune`, `flyway repair` hay restore ghi đè database đang phục vụ để cập nhật ứng dụng.

## 10. Script release đầy đủ đã thực thi

C?c script d??i ??y ???c ch?t ri?ng cho release n?y, c? guard hash/backup v? kh?ng ch?a secrets. Ch?ng ???c gi? nguy?n ?? ??i chi?u t?ng d?ng v?i ph?n gi?i th?ch ? tr?n.

### Backup v? kh?i ??ng l?i b?n c?

```bash
#!/usr/bin/env bash
set -euo pipefail
umask 077
cd /opt/hcl-fashion/production
dc() { sudo -n docker compose --env-file .env -f compose.yml "$@"; }
backup=/opt/hcl-fashion/backups/pre-4f60483-20261120
test ! -e "$backup"
mkdir -m 700 "$backup"
cp -p .env compose.yml Caddyfile "$backup/"
sudo -n docker inspect "$(dc ps -q backend)" --format '{{.Config.Image}} {{.Image}}' > "$backup/previous-image.txt"
# Keep writers stopped only for the consistent backup/manifest; restart the old backend even if a check fails.
trap 'dc start backend >/dev/null' EXIT
dc stop backend
dc exec -T postgres pg_dump -U fashion_user -d fashion_ecommerce_db -Fc --no-owner --no-privileges -f /tmp/pre-4f60483.dump
dc cp postgres:/tmp/pre-4f60483.dump "$backup/database.dump"
dc exec -T postgres pg_restore --list /tmp/pre-4f60483.dump > "$backup/archive-list.txt"
dc cp /home/azureuser/release-4f60483/data-manifest.sql postgres:/tmp/manifest-4f60483.sql
dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -At -v ON_ERROR_STOP=1 -f /tmp/manifest-4f60483.sql > "$backup/manifest-before.txt"
sha256sum "$backup/database.dump" | tee "$backup/database.sha256"
cat "$backup/manifest-before.txt"
printf 'Backup complete: %s\n' "$backup"
```

### Th? V24 tr?n database c?ch ly

```bash
#!/usr/bin/env bash
set -euo pipefail
umask 077
cd /opt/hcl-fashion/production
dc() { sudo -n docker compose --env-file .env -f compose.yml "$@"; }
test -s /opt/hcl-fashion/backups/pre-4f60483-20261120/database.dump
test -z "$(dc exec -T postgres psql -X -U fashion_user -d postgres -Atc "SELECT datname FROM pg_database WHERE datname='deploy_check_4f60483';")"
dc exec -T postgres createdb -U fashion_user deploy_check_4f60483
dc exec -T postgres pg_restore -U fashion_user -d deploy_check_4f60483 --no-owner --no-privileges --exit-on-error --single-transaction /tmp/pre-4f60483.dump
dc cp /home/azureuser/release-4f60483/V24__cart_recommendation_telemetry.sql postgres:/tmp/V24-4f60483.sql
dc exec -T postgres psql -X -U fashion_user -d deploy_check_4f60483 -v ON_ERROR_STOP=1 --single-transaction -f /tmp/V24-4f60483.sql
dc exec -T postgres psql -X -U fashion_user -d deploy_check_4f60483 -v ON_ERROR_STOP=1 <<'SQL'
SELECT conname,pg_get_constraintdef(oid) FROM pg_constraint WHERE conrelid='recommendation_telemetry'::regclass AND contype='c' ORDER BY conname;
SELECT column_name,data_type,character_maximum_length FROM information_schema.columns WHERE table_name='recommendation_telemetry' AND column_name='placement';
SELECT count(*) AS restored_products FROM products;
SELECT count(*) AS restored_orders FROM orders;
SQL
printf 'V24 SQL rehearsal passed on isolated database; production database untouched. Flyway recording is verified during application deployment.\n'
printf 'V24 isolated SQL rehearsal passed\n' > /home/azureuser/release-4f60483/rehearsal-passed.txt
```

### Build v? c?p nh?t backend production

```bash
#!/usr/bin/env bash
set -euo pipefail
umask 077
jar_hash=${1:?Pass tested JAR SHA256}
patch_hash=${2:?Pass source patch SHA256}
cd /opt/hcl-fashion/production
dc() { sudo -n docker compose --env-file .env -f compose.yml "$@"; }
stage=/home/azureuser/release-4f60483
backup=/opt/hcl-fashion/backups/pre-4f60483-20261120
image=hcl-fashion-backend:4f60483-notification-jwt
test -s "$backup/database.dump"
test -s "$backup/.env"
test -s "$stage/rehearsal-passed.txt"
test "$(sha256sum "$stage/app.jar" | cut -d' ' -f1)" = "$jar_hash"
test "$(sha256sum "$stage/source.patch" | cut -d' ' -f1)" = "$patch_hash"
test "$(sudo -n docker image inspect hcl-fashion-backend:8905807 --format '{{.Id}}')" = sha256:16753a14613e791ce7c394db6018b99fdf62ed611714084a1a4da14402f264dc
test "$(dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -Atc "SELECT count(*) FROM orders WHERE payment_method='ZALOPAY' AND payment_status='PENDING' AND status='PENDING'")" = 0
sudo -n docker build --pull=false --network=none --platform linux/amd64 \
  --label org.opencontainers.image.revision=4f60483ae3b1ca4f17d30b2a1f8419d4898ecb15 \
  --label io.hcl-fashion.source.modified=true \
  --label io.hcl-fashion.runtime.parent=sha256:16753a14613e791ce7c394db6018b99fdf62ed611714084a1a4da14402f264dc \
  --label "io.hcl-fashion.source.patch.sha256=$patch_hash" \
  --label "io.hcl-fashion.artifact.sha256=$jar_hash" \
  -t "$image" "$stage"
test "$(sudo -n docker run --rm --network none --entrypoint sha256sum "$image" /app/app.jar | cut -d' ' -f1)" = "$jar_hash"
python3 - <<'PY'
from pathlib import Path
p = Path('.env')
updates = {
    'BACKEND_IMAGE': 'hcl-fashion-backend:4f60483-notification-jwt',
    'ZALOPAY_ENABLED': 'true',
    'ZALOPAY_RECONCILIATION_ENABLED': 'true',
    'ORDER_EXPIRATION_ENABLED': 'true',
    'RECOMMENDATION_SCHEDULER_ENABLED': 'true',
    'RECOMMENDATION_FRESHNESS_ENABLED': 'true',
    'PURCHASE_BACKFILL_ENABLED': 'true',
}
lines = p.read_text().splitlines()
for key, value in updates.items():
    matches = [i for i, line in enumerate(lines) if line.startswith(key + '=')]
    if len(matches) > 1:
        raise SystemExit('Duplicate release configuration key')
    if matches:
        lines[matches[0]] = key + '=' + value
    else:
        lines.append(key + '=' + value)
p.write_text('\n'.join(lines) + '\n')
PY
chmod 600 .env
dc config --quiet
dc up -d --no-deps --wait --wait-timeout 240 backend
dc ps
dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -At -v ON_ERROR_STOP=1 -f /tmp/manifest-4f60483.sql > "$backup/manifest-after.txt"
dc exec -T postgres psql -X -U fashion_user -d fashion_ecommerce_db -Atc 'SELECT version,checksum,success FROM flyway_schema_history ORDER BY installed_rank;'
dc exec -T backend printenv ZALOPAY_ENABLED ZALOPAY_RECONCILIATION_ENABLED ORDER_EXPIRATION_ENABLED RECOMMENDATION_SCHEDULER_ENABLED RECOMMENDATION_FRESHNESS_ENABLED PURCHASE_BACKFILL_ENABLED
dc logs --no-color --tail 100 backend | grep -E 'Started Fashion|Historical PURCHASE|Recommendation|ERROR|WARN' || true
curl -fsS --retry 5 --retry-delay 3 --retry-all-errors --max-time 20 https://api.hcll.me/api/actuator/health
printf '\nRelease healthy; old image, configuration and database backup retained.\n'
```

### Runner ch?u ???c SSH ng?t

```bash
#!/usr/bin/env bash
set -uo pipefail
umask 077
stage=/home/azureuser/release-4f60483
if test -s "$stage/release.exit" && test "$(cat "$stage/release.exit")" = 0; then
    printf 'Release was already completed; inspect runtime before repeating.\n'
    exit 0
fi
bash "$stage/deploy-release-4f60483.sh" \
  a18168d6d2f19a9eb4d7e8e2648e0dae5d829d79843d0fd2e2b503defa453d46 \
  db61ee9c0fabd4e619265ac73266ea48f8817fd035ec9fdfc9f41b4456c9afb5 \
  > "$stage/release.log" 2>&1
release_status=$?
printf '%s\n' "$release_status" > "$stage/release.exit"
exit "$release_status"
```

### ??i so?t sau tri?n khai

```bash
#!/usr/bin/env bash
set -euo pipefail
cd /opt/hcl-fashion/production
dc() { sudo -n docker compose --env-file .env -f compose.yml "$@"; }
dc ps
printf '\nRelease image and artifact:\n'
sudo -n docker image inspect hcl-fashion-backend:4f60483-notification-jwt --format '{{.Id}}'
sudo -n docker run --rm --network none --entrypoint sha256sum hcl-fashion-backend:4f60483-notification-jwt /app/app.jar
printf '\nEffective business flags:\n'
dc exec -T backend env | grep -E '^(ZALOPAY_ENABLED|ZALOPAY_RECONCILIATION_ENABLED|ORDER_EXPIRATION_ENABLED|RECOMMENDATION_SCHEDULER_ENABLED|RECOMMENDATION_FRESHNESS_ENABLED|PURCHASE_BACKFILL_ENABLED)='
printf '\nData integrity and migration:\n'
dc exec -T postgres psql -X -v ON_ERROR_STOP=1 -U fashion_user -d fashion_ecommerce_db <<'SQL'
SELECT 'products' AS entity,count(*) FROM products UNION ALL SELECT 'users',count(*) FROM users UNION ALL SELECT 'orders',count(*) FROM orders UNION ALL SELECT 'reviews',count(*) FROM reviews UNION ALL SELECT 'product_variants',count(*) FROM product_variants UNION ALL SELECT 'product_images',count(*) FROM product_images UNION ALL SELECT 'inventory',count(*) FROM inventory;
SELECT count(*) AS failed_migrations FROM flyway_schema_history WHERE NOT success;
SELECT version,checksum,success FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1;
SELECT count(*) AS variants_without_inventory FROM product_variants v LEFT JOIN inventory i ON i.variant_id=v.id WHERE i.id IS NULL;
SELECT payment_method,payment_status,status,count(*) FROM orders GROUP BY payment_method,payment_status,status ORDER BY payment_method,payment_status,status;
SELECT count(*) AS profiles,min(last_computed_at) AS oldest,max(last_computed_at) AS newest FROM user_preference_snapshots;
SQL
printf '\nRedis recommendation projection and TTL:\n'
dc exec -T redis sh -c 'export REDISCLI_AUTH="$REDIS_PASSWORD"; redis-cli --scan --pattern "rec:*"; redis-cli TTL rec:trending'
printf '\nRabbitMQ queues:\n'
dc exec -T rabbitmq rabbitmqctl list_queues name messages_ready messages_unacknowledged consumers
printf '\nRelevant logs since release:\n'
dc logs --no-color --since 15m backend | grep -E 'Started Fashion|Historical PURCHASE|Recommendation recomputed|ERROR|Exception' || true
printf '\nHTTPS health:\n'
curl -fsS --max-time 20 https://api.hcll.me/api/actuator/health
printf '\n'
printf '\nBackup hash:\n'
sha256sum /opt/hcl-fashion/backups/pre-4f60483-20261120/database.dump
```
