# Sơ đồ lớp — hiện hành23/10/2026

[Danh mục toàn bộ](../README.md) · [Báo cáo đối chiếu](../../progress/2026-10-22-system-diagram-audit.md)

| Nguồn | Ảnh SVG | Phạm vi |
|---|---|---|
| [01-commerce-return-domain](01-commerce-return-domain.puml) | [SVG](../rendered/class/01-commerce-return-domain.svg) | Lớp nghiệp vụ Order / Return và hợp đồng hoàn kho, coupon |
| [02-user-session-security](02-user-session-security.puml) | [SVG](../rendered/class/02-user-session-security.svg) | Lớp tài khoản / phiên đăng nhập — kiểm tra JWT authoritative |
| [03-recommendation-pipeline](03-recommendation-pipeline.puml) | [SVG](../rendered/class/03-recommendation-pipeline.svg) | Các lớp gợi ý — tách tính toán, serving và đo lường |
| [04-catalog-admin-contracts](04-catalog-admin-contracts.puml) | Chỉ source | Admin detail, DTO/service, Product/Variant/Image/Category/Brand/Tag; không đổi schema |

Mô hình tóm tắt theo source, không phải runtime test mới. Không suy APPROVED thành đã chuyển tiền hoàn, hoặc sweeper60s thành SLA tính toán. Xem giới hạn và nguồn code trong báo cáo.
