# Admin layout — Đợt 1

## Phạm vi

Khung admin có sidebar xanh rêu toàn chiều cao, topbar trắng, hồ sơ quản trị và drawer dưới 1024px. Tìm kiếm và chuông là vị trí chờ vô hiệu hóa; chưa có API tìm kiếm, notification storage, RabbitMQ hoặc SSE trong đợt này.

Các route hiện có được đặt dưới một `AdminLayout` cha với `Outlet`. Giữ `/admin/catalog` và thêm alias `/admin/catalog/products`. Hồ sơ và hook đếm hoàn hàng không bị remount khi chuyển trang con. Biến `--admin-topbar-height: 64px` tiếp tục phục vụ thanh lưu sticky của trang sửa sản phẩm.

## File triển khai

- `DESIGN.md`: quy tắc thị giác của khung admin.
- `frontend/src/App.tsx`: layout route dùng chung và alias danh sách sản phẩm.
- `frontend/src/App.css`: desktop/mobile, sidebar, topbar, dropdown và reduced motion.
- `frontend/src/components/AdminLayout.tsx`: khung, điều hướng, badge hoàn hàng, footer và slots.
- `frontend/src/components/admin/AdminIcon.tsx`: icon SVG theo convention hiện có.
- `frontend/src/components/admin/AdminProfile.tsx`: avatar, fallback, tên, quyền và dropdown hồ sơ.
- `frontend/src/api/profile.ts`: hợp đồng GET `/v1/users/me`.
- `frontend/src/hooks/useAdminProfile.ts`: tải hồ sơ theo danh tính, chống kết quả cũ, retry và tái dùng request trong StrictMode.
- `frontend/src/hooks/useAdminDrawer.ts`: breakpoint, khóa nền, Tab/Shift+Tab, Escape và trả focus.
- `frontend/src/test/admin-layout.test.tsx`: 7 test tích hợp component.
- `frontend/src/test/return-polling.test.tsx`: giữ 5 test hồi quy polling, đổi kỳ vọng badge còn một vị trí ở sidebar.
- `scripts/admin-layout-browser-smoke.cjs`: kiểm tra Chrome bằng API fixture cục bộ.

Các bản sửa đăng nhập và bỏ thiết lập màu dự phòng đã có trong worktree được giữ nguyên; không nằm trong phạm vi thay đổi của đợt này.

## Kiểm chứng ngày 2026-10-26

Chạy từ `frontend`:

```powershell
npm test
npm run lint
npm run build
```

- 28 test files / 192 tests qua, gồm test đăng nhập và tạo sản phẩm từ công việc trước.
- ESLint qua, không còn warning trong bản cuối.
- `tsc -b` và Vite build qua. Vite vẫn cảnh báo chunk chính trên 500 kB; chưa thay đổi chiến lược chia bundle trong đợt này.

Chạy từ repo root:

```powershell
node scripts/admin-layout-browser-smoke.cjs
```

Chrome thật với Vite và API fixture bị intercept, không dùng tài khoản thật hoặc sửa dữ liệu backend:

| Kiểm tra | Kết quả |
|---|---|
| Desktop 1440×1000 | Sidebar rgb(63,90,60), rộng 240px, cao đúng viewport; topbar trắng và logo cùng cao 64px |
| Route admin | `/admin`, `/admin/orders`, `/admin/returns`, `/admin/catalog`, alias `/admin/catalog/products` mở được; active state đúng |
| Hồ sơ | Đúng trường tên/email; avatar hỏng chuyển sang chữ A; dropdown có `/account/profile`; Escape trả focus |
| Request hồ sơ | Một request dù có StrictMode và chuyển qua các trang admin |
| Desktop thấp 1440×460 | Menu cuộn riêng, footer vẫn trong viewport |
| Mobile/tablet 390 / 768 / 1023px | Không tràn ngang trang; drawer có overlay và nền inert; Tab/Shift+Tab bị giữ trong drawer |
| Đóng drawer | Escape, overlay và chuyển route đóng đúng; Escape/overlay trả focus về hamburger |
| Resize / giảm chuyển động | Trở lại desktop bỏ khóa cuộn; reduced motion có transition duration 0s |
| Đăng xuất | Phiên bị xóa và về `/login`; không có page error |

Ảnh và báo cáo sinh trong thư mục gitignored `backups/admin-layout-phase-1/`:

- `01-desktop-catalog.png`
- `02-desktop-profile.png`
- `03-mobile-drawer.png`
- `04-mobile-catalog.png`
- `05-mobile-orders.png`
- `report.json`

Các kiểm tra này chứng minh tương tác frontend với hợp đồng dữ liệu fixture. Chưa xác nhận hồ sơ/đăng xuất bằng tài khoản thật trên backend, thiết bị cảm ứng vật lý hoặc screen reader thực tế.
