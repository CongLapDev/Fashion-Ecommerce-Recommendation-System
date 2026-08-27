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
| **Email Service** (SMTP) | Dịch vụ chuyển thư | Gửi email xác nhận đơn, thay đổi trạng thái, reset password | System → Email Service qua RabbitMQ async: gửi email |

---

## Lưu ý khi viết báo cáo

- **Không** đưa PostgreSQL, Redis, RabbitMQ vào sơ đồ này vì đây là infrastructure, không phải actor trong use case/context diagram.
- External actor là các hệ thống mà ứng dụng **giao tiếp trực tiếp** qua HTTP API hoặc SMTP.
- ZaloPay ở chế độ **sandbox**. Webhook là cơ chế Must Have nhận kết quả; polling/query định kỳ chỉ là Should Have để đối soát webhook bị trễ hoặc thất lạc.
- Email gửi **bất đồng bộ** qua RabbitMQ — không phải gọi trực tiếp từ request handler.

---

*Phiên bản tài liệu: 1.1 — 2026-08-27*
