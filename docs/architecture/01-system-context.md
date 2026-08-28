# 01 — Sơ đồ bối cảnh hệ thống

> **Sơ đồ:** [`01-system-context.puml`](../diagrams/architecture/01-system-context.puml)
> **Tham chiếu:** [01-project-overview.md §2](../requirements/01-project-overview.md)

---

## Mô tả

Sơ đồ hộp đen (black-box) thể hiện ranh giới giữa **Fashion E-Commerce System** và các thực thể bên ngoài. Hệ thống là thành phần trung tâm, nhận request từ người dùng và trao đổi dữ liệu với external system.

---

## Actor chính (người dùng trực tiếp)

| Actor | Vai trò | Giao diện với hệ thống |
|-------|---------|------------------------|
| **Guest** | Khách chưa đăng nhập | Xem sản phẩm, tìm kiếm, lọc, đăng ký, đăng nhập |
| **Customer** | Khách hàng đã đăng nhập | Mua hàng, quản lý giỏ hàng/đơn, đánh giá, nhận gợi ý cá nhân hóa |
| **Admin** | Quản trị viên | Quản lý sản phẩm, đơn hàng, người dùng và dashboard |

---

## Actor là hệ thống bên ngoài

| Hệ thống | Loại | Vai trò | Hướng tương tác |
|----------|------|---------|-----------------|
| **ZaloPay** (Sandbox) | Cổng thanh toán | Tạo thanh toán và gửi kết quả giao dịch | System → ZaloPay: tạo payment · ZaloPay → System: redirect + webhook; System chỉ query ZaloPay để reconciliation dự phòng |
| **Cloudinary** | CDN hình ảnh | Lưu trữ hình ảnh sản phẩm và avatar | System → Cloudinary: upload/delete asset · Cloudinary → System: trả image URL |
| **Google Identity** | OAuth 2.0 | Xác minh ID token khi đăng nhập Google | System → Google: `GET /tokeninfo?id_token=...` · Google → System: trả user info |
| **Brevo SMTP** | Dịch vụ chuyển thư thật | Xác minh email, reset/thay đổi mật khẩu, xác nhận đơn và thay đổi trạng thái | System → Brevo qua RabbitMQ async; verification mail được phép gửi tới địa chỉ chưa xác minh, các mail nghiệp vụ khác chỉ gửi tới email đã xác minh |

---

## Lưu ý khi viết báo cáo

- **Không** đưa PostgreSQL, Redis, RabbitMQ vào sơ đồ này vì đây là infrastructure, không phải actor trong use case/context diagram.
- External actor là các hệ thống mà ứng dụng **giao tiếp trực tiếp** qua HTTP API hoặc SMTP.
- ZaloPay ở chế độ **sandbox**. Webhook là cơ chế Must Have nhận kết quả; polling/query định kỳ chỉ là Should Have để đối soát webhook bị trễ hoặc thất lạc.
- Email gửi **bất đồng bộ** qua RabbitMQ và Brevo SMTP — không phải gọi trực tiếp từ request handler. Link xác minh mở trang frontend, sau đó người dùng chủ động `POST` token để tránh email scanner tự kích hoạt tài khoản.

---

*Phiên bản tài liệu: 1.1 — 2026-08-27*
