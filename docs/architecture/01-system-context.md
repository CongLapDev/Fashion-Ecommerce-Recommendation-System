# 01 — System Context Diagram

> **Diagram:** [`01-system-context.puml`](../diagrams/architecture/01-system-context.puml)
> **Tham chiếu:** [01-project-overview.md §2](../requirements/01-project-overview.md)

---

## Mô tả

Diagram hộp đen (black-box) thể hiện ranh giới giữa **Fashion E-Commerce System** và các thực thể bên ngoài tương tác với nó. Hệ thống đóng vai trò trung tâm — nhận request từ người dùng và gọi/nhận phản hồi từ các external system.

---

## Primary Actors (người dùng trực tiếp)

| Actor | Vai trò | Giao diện với hệ thống |
|-------|---------|------------------------|
| **Guest** | Khách chưa đăng nhập | Xem sản phẩm, tìm kiếm, lọc, đăng ký, đăng nhập |
| **Customer** | Khách hàng đã đăng nhập | Mua hàng, quản lý giỏ hàng/đơn, đánh giá, nhận gợi ý cá nhân hóa |
| **Admin** | Quản trị viên | Quản lý toàn bộ hệ thống: sản phẩm, đơn hàng, người dùng, dashboard |

---

## External System Actors (hệ thống bên ngoài)

| Hệ thống | Loại | Vai trò | Hướng tương tác |
|----------|------|---------|-----------------|
| **ZaloPay** (Sandbox) | Payment Gateway | Tạo thanh toán, truy vấn trạng thái giao dịch | System → ZaloPay: `POST /v1/create` · ZaloPay → System: redirect + callback |
| **Cloudinary** | Image CDN | Lưu trữ hình ảnh sản phẩm và avatar | System → Cloudinary: upload/delete asset · Cloudinary → System: image URL |
| **Google Identity** | OAuth 2.0 | Xác minh ID token khi đăng nhập Google | System → Google: `GET /tokeninfo?id_token=...` · Google → System: user info |
| **Email Service** (SMTP) | Mail Transport | Gửi email xác nhận đơn, thay đổi trạng thái, reset password | System → Email Service (qua RabbitMQ async): send mail |

---

## Lưu ý khi viết báo cáo

- **Không** đưa PostgreSQL, Redis, RabbitMQ vào diagram này — đây là infrastructure, không phải actor trong Use Case / Context Diagram.
- External actors là các hệ thống mà hệ thống **giao tiếp trực tiếp** qua HTTP API hoặc SMTP.
- ZaloPay ở chế độ **sandbox** — không có production payment flow thực sự.
- Email gửi **bất đồng bộ** qua RabbitMQ — không phải gọi trực tiếp từ request handler.

---

*Document version: 1.0 — 2026-08-26*
