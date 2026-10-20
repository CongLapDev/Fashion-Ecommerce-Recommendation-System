# Phase 11C implementation

- [x] V20: security_version, trạng thái trước ban và lịch sử quyết định; không sửa V1–V19.
- [x] User-owned Admin APIs/list/detail/status; global admin guard lock, version conflict, audit reason và Auth-owned refresh revocation.
- [x] JWT security read port/validator; login/refresh serialize với ban; legacy claim thiếu chỉ hợp lệ ở version 0.
- [x] Order/Recommendation-owned read ports cho thống kê/đơn gần đây/snapshot/candidate count.
- [x] Sweeper 60s chỉ duyệt dirty states RAM; giữ cờ scheduler/freshness mặc định false.
- [x] Admin users list/detail/dialog/recompute theo DESIGN.md; lỗi và stale data có feedback.
- [x] PostgreSQL/JWT/concurrency/sweeper/frontend tests; live browser/API smoke, full gates và docs/report. Kết quả: backend 437 (434 passed + 3 opt-in skipped), frontend 88/88 + lint/build, 6/6 live scenario groups PASS. Báo cáo: docs/progress/2026-10-21-phase-11c-users-security-recompute.md.

Contract: PATCH status `{status: BANNED|RESTORE, reason, expectedSecurityVersion}`; RESTORE chỉ áp dụng cho BANNED và phục hồi ACTIVE/INACTIVE đã lưu, không xác minh email. Ban chéo được serialize bằng khóa hàng ROLE_ADMIN; sau khóa kiểm tra lại actor và target. Không thêm grant-role, refund, dashboard hoặc bật automation production.
