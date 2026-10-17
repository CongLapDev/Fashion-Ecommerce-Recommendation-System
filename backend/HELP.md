# Backend — hướng dẫn tham chiếu

File trợ giúp generator cũ từng trỏ Spring Boot 4.1.1, không khớp project. Nguồn phiên bản hiện tại là [pom.xml](pom.xml): Java 21, Spring Boot 3.5.16.

Cài đặt/chạy/test: [README dự án](../README.md). API: [ma trận hiện hành](../docs/api/01-current-api.md). Database: [migration guide](src/main/resources/db/migration/README.md). Không dùng hướng dẫn scaffold làm source of truth kiến trúc.

Business suite có Testcontainers và RabbitMQ; Docker/test topology là điều kiện riêng. Không có Swagger/OpenAPI UI chỉ vì source là REST API. Secrets đặt trong env local, không chép vào file này.

