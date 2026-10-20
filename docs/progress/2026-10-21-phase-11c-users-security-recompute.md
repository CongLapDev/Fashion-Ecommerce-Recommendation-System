# Phase 11C — Quản lý người dùng, token và recompute

Ngày: **21/10/2026**. Nhánh: **feature/phase-11c-user-management**. Trạng thái: **ĐÃ TRIỂN KHAI VÀ KIỂM CHỨNG LOCAL**.

Admin có danh sách/detail tài khoản, thống kê/đơn gần đây, ban/restore có lý do và lịch sử. Ban tăng securityVersion, xóa refresh token atomic; JWT cũ không dùng lại được sau restore. Recompute có UI từng user; sweeper giải phóng pending events trong RAM mà không cần một tương tác mới. Giữ stack và thuật toán hiện tại, không bật automation mặc định.

## 1. Kết quả kiểm chứng

| Cổng | Kết quả |
|---|---|
| Backend `clean verify` | **437 tests: 434 passed, 3 skipped, 0 failures/errors; BUILD SUCCESS**, 03:33, kết thúc 01:24:25 +07 |
| AdminUserPostgresIntegrationTest | **9/9**; PostgreSQL 16 + Flyway V1–V20, real services/JWT/Auth/MockMvc |
| UserSecurityTokenValidatorTest | **2/2**; legacy/malformed/future claim, banned account, fail-closed khi DB lỗi |
| UserFreshnessTrackerTest | **13/13**; bao gồm 3 tests sweeper mới |
| Frontend | **88/88**, 12 files; ESLint và TypeScript/Vite build thành công |
| Live API + Chrome + scheduled sweeper | **6/6 nhóm kịch bản PASS**, không intercept/mock API |

Ba tests skipped là hai ZaloPaySandboxSmokeTest cần `zalopay.sandbox.tests` và một RecommendationComputeBenchmarkTest cần `rec.benchmark.enabled`. Không có test 11C bị skip. Suite có log exception cố ý của các rollback tests và cảnh báo reconnect khi Testcontainers dừng; kết luận dựa test reports và BUILD SUCCESS. Lượt chạy đầu phát hiện hai MVC slices thiếu dependency mới UserReadPort; đã bổ sung mock đúng slice và full suite cuối đã PASS.

### Acceptance matrix

| Kịch bản | Bằng chứng |
|---|---|
| Ban → JWT/refresh cũ bị chặn → restore → JWT/refresh cũ vẫn bị chặn → login mới thành công | PostgreSQL `realJwtAndRefreshRemainInvalidAfterBanAndUnbanButFreshLoginWorks`; Chrome/API live, HTTP 401 ở các phiên cũ, phiên mới GET profile 200 |
| INACTIVE không bị kích hoạt, legacy BANNED không rõ prior state phục hồi INACTIVE | PostgreSQL `inactiveAndLegacyBannedAccountsNeverAccidentallyActivate`; API live ban/restore INACTIVE |
| Không self-ban/khóa Admin cuối | PostgreSQL `selfBanAndLastAdminAreExplicitlyGuarded`; API live self-ban 400 ADMIN_SELF_BAN |
| Hai Admin khóa chéo | PostgreSQL `simultaneousCrossBanCannotRemoveBothAdmins`: một BANNED, một LAST_ACTIVE_ADMIN, còn đúng một Admin ACTIVE và một history row |
| Double ban / refresh chạy đua với ban | `simultaneousDuplicateBanIncrementsSecurityVersionOnlyOnce` và `refreshRacingWithBanNeverLeavesUsableSession`: version tăng một lần, không refresh token còn lại sau ban |
| Lỗi xóa refresh token | `refreshDeletionFailureRollsBackBanVersionAndAudit`: trigger lỗi trên DB test, status ACTIVE/version 0, không history mới |
| Filters/phân trang/phân quyền | PostgreSQL HTTP + frontend filters test + API live role/status/search/date; Customer Admin API bị 403; reason trắng bị 400; không lộ password hash |
| Stats/đơn gần đây | PostgreSQL `orderStatisticsExcludeReturnedAndUnpaidAmountsAndDateFiltersAreBounded`: 3 đơn, delivered=2/returned=1, chỉ amount PAID chưa trả được cộng. Live Chrome render đơn fixture và nhấn link sang Admin Orders; request list có đúng search mã đơn |
| Recompute | Chrome/API thật ghi snapshot time và Redis projection; cold fixture chưa có catalog trả 0 candidates với feedback rõ ràng; giữ compute lock riêng gây conflict, UI hiện RECOMPUTE_IN_PROGRESS |
| Sweeper không cần event mới | Unit clock kiểm tra cooldown/threshold/busy/failure/disabled/no snapshot reads. Live bật freshness riêng và chờ `@Scheduled` chạy: snapshot thay đổi, DB vẫn chỉ một event, không gửi thêm tương tác |
| UX | Frontend dialog yêu cầu reason/chặn double submit, restore-INACTIVE, stale status auto reload, last-admin error, recompute busy/conflict, self-ban hidden. Chrome mobile 390×844 không tràn ngang; không page errors |

## 2. Các thay đổi bảo mật và diff chính

### JWT invalidation và phát hành phiên

JWT mới bổ sung claim trong JwtService:

```diff
- .claim("roles", roles).build()
+ .claim("roles", roles).claim("securityVersion", user.getSecurityVersion()).build()
```

JwtConfig giữ validator signature/issuer/expiry của Nimbus và thêm UserSecurityTokenValidator. Phần kiểm tra mới:

```java
var state = users.findSecurityById(UUID.fromString(token.getSubject()));
if (version >= 0 && state.isPresent() && "ACTIVE".equals(state.get().status())
        && version == state.get().securityVersion()) return OAuth2TokenValidatorResult.success();
```

Thiếu claim được coi là 0, chỉ hợp lệ ở DB version 0. Claim sai kiểu/âm/tương lai, tài khoản khác ACTIVE hoặc DB lỗi đều từ chối. Không cache trạng thái bảo mật nên không có TTL trì hoãn ban. Dùng shared UserReadPort; không thêm repository User trực tiếp vào JWT config.

Login/Google login đọc User bằng query FOR UPDATE. Refresh đổi từ đọc token ngay sang **scalar token owner ID → khóa User → đọc lại token → cấp phiên**. Ban giữ cùng User lock trước khi gọi AuthSessionRevoker xóa refresh tokens. Vì thế refresh hoàn tất trước ban thì token mới cũng bị xóa; refresh sau ban không tìm thấy token hoặc gặp trạng thái BANNED. User DynamicUpdate tránh các profile/email/password update từ entity cũ ghi đè status/securityVersion.

### Last-admin guard và atomic ban

```java
jdbc.queryForObject("SELECT id FROM roles WHERE name='ROLE_ADMIN' FOR UPDATE", UUID.class);
var target = users.findByIdForUpdate(id).orElseThrow(...);
// Sau khóa: đếm ACTIVE ROLE_ADMIN, bảo vệ LAST_ACTIVE_ADMIN;
// khóa/kiểm tra lại actor, kiểm tra expectedSecurityVersion và action hợp lệ.
if (ban) { target.ban(); sessions.revokeSessions(id); }
else target.restoreAfterBan();
users.flush();
// INSERT user_status_history trong cùng transaction.
```

Hàng ROLE_ADMIN là khóa chung ổn định cho mọi quyết định status; không đếm trước khóa. Self-ban bị 400, last-active-admin bị 400, stale state bị 409 USER_STATUS_CONFLICT. `User.ban()` lưu status_before_ban và dùng Math.incrementExact tăng version. RESTORE giữ version; không gọi verifyEmail. User chỉ gọi shared UserSessionRevoker, Auth sở hữu thao tác refresh-token repository. Stats/snapshot cũng dùng shared read ports do Order/Recommendation triển khai.

### Sweeper

```java
@Scheduled(fixedDelay = 60000)
public void sweepPending() {
    if (!enabled) return;
    for (DirtyState state : states.values()) {
        synchronized (state) {
            if (state.computing || (state.pendingViewCount < viewThreshold
                    && state.pendingHighValueCount == 0)) continue;
            // Kiểm tra cooldown từ lastDirtyAt và mốc request/compute trước.
            // enqueue(state) dùng chung với markDirty, giữ counters nếu lock busy/lỗi.
        }
    }
}
```

Không có DB-wide/user scan trong sweeper. Coordinator thực hiện compute từng user đã dirty theo contract hiện tại. **Chu kỳ sweeper 60s, freshness cooldown mặc định 60s, batch 6h và thời gian thực thi compute là các đại lượng khác nhau.** Sau khi qua cooldown có thể phải chờ thêm một nhịp sweep. Base scheduler/freshness flags vẫn false; smoke chỉ override freshness=true, cooldown 5s/new-user 2s trong cấu hình cô lập, không đổi chu kỳ sweep 60s.

## 3. Migration và API/UI

Migration mới duy nhất: [V20__user_security_and_status_history.sql](../../backend/src/main/resources/db/migration/V20__user_security_and_status_history.sql).

- users.security_version BIGINT NOT NULL DEFAULT 0, CHECK không âm.
- users.status_before_ban lưu ACTIVE/INACTIVE; legacy ban thiếu giá trị không tự trở thành ACTIVE.
- user_status_history lưu target/admin/previous status/new status/reason/security version/time; index theo user và thời gian.
- Không chỉnh V1–V19. Flyway thực thi V20 trên PostgreSQL test và runtime smoke riêng; không xác nhận đã migrate dev/production.

Thêm GET list, GET detail và PATCH status tại `/api/v1/admin/users`; role/status/search/verified/date filters, UTC inclusive dates, page size 1..100. PATCH dùng `{status: BANNED|RESTORE, reason, expectedSecurityVersion}`. Recompute tái sử dụng POST `/api/v1/admin/recommendations/users/{id}/recompute`. [Contract đầy đủ](../requirements/03-admin-users-and-recompute.md).

UI `/admin/users`, `/admin/users/:id`, sidebar “Người dùng”; tables/forms/dialog/badges theo tokens DESIGN.md. Detail có account/avatar/security state, stats/10 recent orders, 20 status decisions và snapshot/recompute. API list batch roles; cache lỗi trả candidateCount=null/cacheAvailable=false để UI không hiển thị 0 giả. AdminOrdersPage đọc search query khi mount để link từ user detail mở đúng bộ lọc.

## 4. Danh sách file 11C

Các đường dẫn Java bên dưới tương đối với `backend/src/main/java/com/conglapdev/fashionecommerce/`.

| Nhóm | Tạo mới |
|---|---|
| User | user/controller/AdminUserController.java; user/service/AdminUserService.java, AdminUserQuery.java; user/dto/AdminUserSummary.java, AdminUserDetail.java, ChangeUserStatusRequest.java |
| Shared contracts/security | shared/read/AdminUserOrderReader.java, AdminRecommendationReader.java; shared/security/UserSecurityTokenValidator.java, UserSessionRevoker.java |
| Module adapters | auth/service/AuthSessionRevoker.java; order/service/AdminUserOrderAdapter.java; recommendation/service/AdminRecommendationAdapter.java |
| Schema | backend/src/main/resources/db/migration/V20__user_security_and_status_history.sql |
| Backend tests | backend/src/test/java/.../user/service/AdminUserPostgresIntegrationTest.java; .../shared/security/UserSecurityTokenValidatorTest.java |
| Frontend types/API | frontend/src/types/adminUser.ts; frontend/src/api/adminUser.ts |
| Frontend UI/logic | frontend/src/pages/AdminUsersPage.tsx, AdminUserDetailPage.tsx; frontend/src/components/UserStatusBadge.tsx, UserStatusDialog.tsx; frontend/src/hooks/useAdminUserActions.ts; frontend/src/utils/userLabels.ts |
| Frontend tests | frontend/src/test/admin-users.test.tsx |
| Live harness | scripts/acceptance/admin-users.cjs |
| Docs/evidence | phase-11c-implementation.md; docs/requirements/03-admin-users-and-recompute.md; báo cáo này; docs/progress/evidence/2026-10-21-phase-11c-live.json |

| Nhóm | Chỉnh sửa |
|---|---|
| User | user/entity/User.java; user/repository/UserRepository.java |
| Auth | auth/service/JwtService.java, AuthService.java; auth/repository/RefreshTokenRepository.java |
| Security/read contract | shared/config/JwtConfig.java; shared/read/UserReadPort.java; notification/adapter/UserReadAdapter.java (adapter hiện hữu của port) |
| Recommendation | recommendation/service/UserFreshnessTracker.java |
| Backend tests | .../recommendation/service/UserFreshnessTrackerTest.java; .../notification/controller/NotificationControllerTest.java; .../order/controller/OrderReturnControllerTest.java |
| Frontend | frontend/src/App.tsx; frontend/src/components/AdminLayout.tsx; frontend/src/pages/AdminOrdersPage.tsx; frontend/src/utils/errors.js |
| Docs | phase-11-admin-dashboard.md; docs/README.md; docs/current-system.md; docs/api/01-current-api.md; docs/design/sitemap.md; docs/implementation-roadmap.md; docs/requirements/01-project-overview.md; backend/src/main/resources/db/migration/README.md |

Giữ nguyên các thay đổi 11B và deployment có sẵn trong worktree; không stage/commit/push hoặc sửa cấu hình production trong lượt 11C. Không thêm dependency.

## 5. Commands, logs và bằng chứng

Backend chạy từ `backend` với vhost riêng:

```powershell
docker exec fashion_ecommerce_rabbitmq rabbitmqctl add_vhost /phase11c-test-20261021
docker exec fashion_ecommerce_rabbitmq rabbitmqctl set_permissions -p /phase11c-test-20261021 guest '.*' '.*' '.*'
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11c-test-20261021' '-Dspring.rabbitmq.dynamic=true' clean verify
docker exec fashion_ecommerce_rabbitmq rabbitmqctl list_queues -p /phase11c-test-20261021 name messages consumers
docker exec fashion_ecommerce_rabbitmq rabbitmqctl delete_vhost /phase11c-test-20261021
```

Frontend từ `frontend`: `npm.cmd run test -- --run`, `npm.cmd run lint`, `npm.cmd run build`. Live từ root sau khi build JAR: `node scripts/acceptance/admin-users.cjs` (process exit 0). Cần Docker, RabbitMQ container local guest, root dependencies pg/puppeteer-core đã có, Chrome Windows và cổng 45180/45181 trống. Có thể override CHROME_PATH/ACCEPTANCE_RABBIT_CONTAINER.

Logs local ignored trong `backups/phase11c`: backend-verify.log, backend-targeted.log, frontend-test.log, frontend-lint.log, frontend-build.log, live-run.log, live-backend.log, live-vite.log, live-acceptance.json. Ảnh: live-users-list.png, live-user-recompute.png, live-user-restored-mobile.png. Đã xem ảnh để kiểm tra bảng, feedback, lịch sử và mobile.

[JSON bằng chứng lưu cùng docs](evidence/2026-10-21-phase-11c-live.json) ghi các kịch bản/status HTTP, Flyway V20, snapshot sau recompute, trạng thái/version/audit sau ban/restore, stats và timestamp sweeper; không chứa password hoặc JWT. Tài khoản/đơn đều là fixture.

Lượt live cuối chạy 01:28:32–01:29:51 +07. Snapshot sweeper đổi từ `2026-10-20T18:29:03.631Z` sang `2026-10-20T18:29:51.458Z`, eventCount=1; không gửi event tiếp theo. Sau ban/restore: User ACTIVE/security_version=1, hai audit rows ACTIVE→BANNED và BANNED→ACTIVE cùng version 1. Đơn fixture recent-order có totalOrders=1/deliveredPaidAmount=100000, và link mở Admin Orders trả HTTP 200 với search=QA-11C-ORDER.

Harness tạo PostgreSQL/Redis mới và RabbitMQ vhost riêng, không reset/reseed dữ liệu dev. Sau chạy dọn đúng container/vhost test, Java/Vite/Chrome và file cấu hình chứa credentials. Vhost full-suite có sáu queues 0 messages/0 consumers trước khi xóa.

## 6. Phạm vi còn lại

11C đủ điều kiện bàn giao để triển khai 11D theo kế hoạch. Chưa deploy/migrate dev/production; chưa làm dashboard/CSV/CTR hoặc chuyển tiền refund. Không đổi flags mặc định, không sửa five-factor hay tự cấp role. Sweeper quản lý state RAM theo instance, không phải durable queue; restart mất pending RAM và batch/những tương tác mới là cơ chế phục hồi hiện hành. Distributed lock/lease/outbox tiếp tục là backlog riêng, không tuyên bố được giải quyết bởi sweeper.
