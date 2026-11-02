# Phase 11D — Dashboard kinh doanh

- [x] V21: paid_at, category/net line snapshots; Order-owned SQL reporting views và indexes, không sửa V1–V20.
- [x] Capture snapshots khi checkout, ghi paid_at từ COD delivery/ZaloPay confirmed timestamp; phân bổ tiền đến cent, dư theo itemId.
- [x] Read ports Order/Inventory/Catalog/Review/User: SQL aggregates, dữ liệu thiếu bằng chứng có warning/Unknown.
- [x] Dashboard APIs/range VN/asOf/previous growth/CSV BOM và injection guard; thêm paymentMethod filter và deep links.
- [x] UI /admin theo DESIGN.md: KPI/biểu đồ/bảng/top/customer/operations polling độc lập, stale data có nhãn.
- [x] Tests PostgreSQL finance/returns/rounding/timezone/filter/CSV, frontend range/poll/visibility và live browser/API.
- [x] Full backend clean verify, frontend tests/lint/build; docs, evidence và danh sách file/diff bàn giao.

Hoàn thành 21/10/2026. Backend 445 passed/3 opt-in skipped; frontend 97/97 + lint/build; Chrome/API 6/6 groups PASS. [Báo cáo bàn giao](docs/progress/2026-10-21-phase-11d-business-dashboard.md).

Financial contract: ghi nhận max(first DELIVERED, first paid evidence); COD legacy dùng mốc DELIVERED theo nghiệp vụ thu tiền tại giao, ZaloPay legacy cần history "ZaloPay payment confirmed". Không dùng updatedAt. Return APPROVED dùng decided_at; giữ sale lịch sử cả khi RETURNED/REFUNDED. Legacy category là Unknown, không suy từ catalog hiện tại. Reporting rows chỉ chứa aggregate; các request báo cáo dùng cùng asOf, export chạy cùng snapshot DB REPEATABLE_READ. Operations và recent orders không nhận range.
