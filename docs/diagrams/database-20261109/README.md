# 2.4. Thiết kế cơ sở dữ liệu

**Cập nhật 13/11/2026:** đã làm lại các trang Chen theo bố cục thoáng, thuộc tính tỏa quanh thực thể và đường nối thẳng/xiên; tổng quan chỉ giữ thực thể và quan hệ chính. Bổ sung **Đơn hàng, thanh toán và trả hàng · Báo cáo**, nâng bộ lên **17 trang**. Trang 38 bảng, sáu trang bảng vật lý và luồng lưu trữ hành vi được giữ nguyên. [Cách chọn hình bản mới](BO-CUC-CHEN-20261113.md) · [Kiểm tra bản mới](validation-chen-20261113.json). Các mô tả bố cục trước ngày cập nhật dưới đây là thông tin của phiên bản cũ.

[Mở file tổng hợp](00-thiet-ke-co-so-du-lieu.drawio) bằng File → Open from → Device trên Draw.io. Bộ có **16 trang**. Hai trang đầu là ER Chen các thực thể nghiệp vụ chính với thuộc tính nghiệp vụ và **ERD tổng thể đầy đủ 38 bảng, 309 cột**. Sau đó là chuỗi đặt hàng Chen, sáu nhóm Chen chi tiết, sáu nhóm bảng vật lý đầy đủ và luồng lưu trữ hành vi. Bảng tổng thể không rút xuống chỉ PK/FK; bảng tham chiếu tại trang chi tiết cũng có đầy đủ thuộc tính. Không xuất ảnh/PDF.

| Mục | Trang | Nguồn |
|---|---|---|
| 2.4.1 | Tổng quát · ER Chen | [Draw.io](240a-overall-chen.drawio) |
| 2.4.2 | Tổng thể · ERD đầy đủ 38 bảng | [Draw.io](240b-overall-38-tables.drawio) |
| 2.4.1 | 2.4.1 Mô hình thực thể nghiệp vụ | [Draw.io](241-entities.drawio) |
| 2.4.2 | Tài khoản và quyền truy cập | [Draw.io](242a-account.drawio) |
| 2.4.2 | Sản phẩm và tồn kho | [Draw.io](242b-catalog.drawio) |
| 2.4.2 | Giỏ hàng, đơn hàng và thanh toán | [Draw.io](242c-commerce.drawio) |
| 2.4.2 | Giảm giá, trả hàng và đánh giá | [Draw.io](242d-after-sales.drawio) |
| 2.4.2 | Hành vi và hồ sơ gợi ý | [Draw.io](242e-behavior.drawio) |
| 2.4.2 | Thông báo nghiệp vụ | [Draw.io](242f-notifications.drawio) |
| 2.4.3 | Tài khoản và quyền truy cập · Bảng vật lý | [Draw.io](243a-account.drawio) |
| 2.4.3 | Sản phẩm và tồn kho · Bảng vật lý | [Draw.io](243b-catalog.drawio) |
| 2.4.3 | Giỏ hàng, đơn hàng và thanh toán · Bảng vật lý | [Draw.io](243c-commerce.drawio) |
| 2.4.3 | Giảm giá, trả hàng và đánh giá · Bảng vật lý | [Draw.io](243d-after-sales.drawio) |
| 2.4.3 | Hành vi và hồ sơ gợi ý · Bảng vật lý | [Draw.io](243e-behavior.drawio) |
| 2.4.3 | Thông báo nghiệp vụ · Bảng vật lý | [Draw.io](243f-notifications.drawio) |
| 2.4.4 | 2.4.4 Lưu trữ dữ liệu hành vi | [Draw.io](244-behavior-storage.drawio) |

## Cách đọc hai mức mô hình

**2.4.1–2.4.2: Chen.** Hình chữ nhật là tập thực thể, hình thoi là mối quan hệ, elip là thuộc tính. Thuộc tính định danh được gạch chân. Đường nối không có mũi tên luồng xử lý. 1/N/0..1 mô tả lực lượng quan hệ; N thể hiện phía nhiều, không tự khẳng định mọi thực thể cha đều có con. Các thuộc tính được chọn ở mức khái niệm; không đưa kiểu SQL hoặc nhân đôi mọi FK thành elip. Ba bảng nối user_roles/product_tags/coupon_categories được biểu diễn tương ứng bằng quan hệ n:n Phân vai/Gắn nhãn/Áp dụng. Thực thể đã có mã riêng vẫn dùng mã đó, không mặc định biến thành thực thể yếu. Trang tổng quát chỉ tập trung chuỗi đặt hàng; các trang nhóm mở rộng phần dữ liệu còn lại.

**Bảng vật lý tại trang tổng thể và 2.4.3.** Mỗi bảng hiện đầy đủ thuộc tính từ migration. Hàng gồm Khóa, Thuộc tính, Kiểu, NULL; NULL = Không nghĩa là bắt buộc. PK/FK/UQ là khóa chính/ngoại/duy nhất; U1/U2 chỉ các bộ UNIQUE ghép được liệt kê dưới bảng. Bộ PK ghép cũng ghi dưới bảng. Theo yêu cầu ưu tiên dễ nhìn, đường chân quạ nối ở mức bảng và trải đầu nối trên toàn cạnh, không dồn vào hàng PK/FK. Nhãn đường ghi cột FK → cột được tham chiếu; FK ghép ghi đầy đủ bộ cột. XML giữ fkTable/fkColumns/referencedTable/referencedColumns để đối chiếu toàn bộ khóa. Cột tham gia FK ghép không phải một FK độc lập. Bảng tham chiếu vẫn hiện đủ cột. Chen dùng tiếng Việt; bảng/cột vật lý giữ tên source.

UQ chỉ xuất hiện tại hàng khi là khóa duy nhất đơn cột không điều kiện. Khóa ghép, partial/expression index, DEFAULT/CHECK và ON DELETE ghi trong từ điển. Không nối product_id telemetry sang products; liên kết nhấp/hiển thị là FK ghép tự tham chiếu. Các trường snapshot, coupon_code hoặc ref_id không có FK không bị tự thêm quan hệ vật lý. Đường không xuyên hộp chưa bảo đảm nhãn/đường không giao nhau trong mọi bố cục; cần kiểm tra trực tiếp sau import.

## Tài liệu bảng và vòng đời dữ liệu

- [Thực thể và quan hệ](2.4.1-thuc-the-va-quan-he.md).
- [Từ điển đầy đủ 38 bảng](2.4.3-tu-dien-du-lieu.md) · [CSV](2.4.3-thiet-ke-38-bang.csv).
- [Index, sáu view và trigger](2.4.3-index-va-view.md).
- [Thiết kế lưu trữ hành vi](2.4.4-luu-tru-hanh-vi.md).

- [Rà soát độc lập và nguồn tham khảo](RA-SOAT-ERD.md).

Trang 2.4.4 là luồng dữ liệu bổ trợ; các kho PostgreSQL/Redis dùng hình kho dữ liệu. Cấu trúc bảng hành vi nằm riêng ở 2.4.2 và 2.4.3. recommendation_logs còn trong schema nhưng không thấy writer Java hiện hành. Guest không có bảng tài khoản riêng.

## Nguồn tham khảo ký pháp và thiết kế

1. [Trần Việt Hà — Mô hình quan hệ thực thể, Viblo](https://viblo.asia/p/mo-hinh-quan-he-thuc-the-entity-relationship-model-oOVlYEenl8W): nguồn người dùng chỉ định; áp dụng cách biểu diễn thực thể/quan hệ/thuộc tính và phân biệt mức khái niệm với chuyển sang quan hệ. Không sao chép mô hình nghiệp vụ trong ví dụ.
2. [Draw.io — Entity relationship tables](https://www.drawio.com/docs/diagram-types/entity-relationship-tables/): bảng, hàng thuộc tính và kết nối khóa ở mức lược đồ quan hệ.
3. [Draw.io — Crow’s foot notation](https://www.drawio.com/docs/tutorials/crows-foot-notation/): ký hiệu lực lượng quan hệ trên lược đồ bảng vật lý.
4. [PostgreSQL 16 — Constraints](https://www.postgresql.org/docs/16/ddl-constraints.html): đối chiếu PK/FK/UNIQUE/NOT NULL/CHECK. Source Flyway V1–V24 mới là căn cứ cấu trúc cụ thể của HCL Fashion.

5. [Draw.io — Insert from SQL](https://www.drawio.com/docs/manual/insert/insert-sql/): mỗi bảng cần các hàng thuộc tính được định nghĩa trong SQL; phần kết nối vẫn cần kiểm tra riêng. Không lấy mẫu trên mạng để suy diễn schema của dự án.

## Kiểm tra và giới hạn

**Cập nhật định tuyến 10/11/2026:** trải đầu nối vật lý trên 80% chiều dài cạnh bảng; tăng khoảng cách giữa bảng và làn nối lên khoảng 24 px. Đường cùng cột dùng cùng hành lang ngoài bảng thay vì vòng từ trái sang phải. Giữ đoạn thẳng ngắn cho thuộc tính Chen và bật jumpStyle=arc tại giao cắt. Kiểm tra phân bố cổng trên cạnh bảng bên cạnh việc kiểm tra trùng đoạn. [Đo hình học trước sửa](routing-before.json) · [Đo lại XML và khoảng cách đầu nối](routing-validation.json).

Đã chạy bộ tạo để kiểm tra XML, ID, parent và nhóm hàng, đầu nối, đủ cột, font tối thiểu 16, kích thước, hình không chồng và đường nối không xuyên các hình không liên quan. Không render ảnh, không thử import bằng giao diện Draw.io, không truy vấn hoặc đổi database. XML đọc được không thay cho đánh giá hình thức trên web.

[Kết quả kiểm tra](validation.json) · [Đối chiếu schema và hash nguồn](schema-evidence.json).
