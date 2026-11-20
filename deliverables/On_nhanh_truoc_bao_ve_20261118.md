# ÔN NHANH TRƯỚC BẢO VỆ TIẾN ĐỘ — 19/11/2026

Đối chiếu mã nguồn ngày 18/11/2026. Đọc bản này trước; xem `On_bao_ve_tien_do_Chuong_2_20261118.md` khi cần công thức, ví dụ và câu hỏi chi tiết. Chưa chạy kiểm thử lại trong lượt tổng hợp này.

## 1. Mở đầu bằng đoạn này

“Đề tài của em xây dựng website thương mại điện tử thời trang, tập trung vào hành trình mua sắm và cơ chế gợi ý sản phẩm. Người dùng có thể tìm kiếm, chọn màu/kích cỡ, quản lý giỏ, đặt hàng, thanh toán và yêu cầu trả hàng. Điểm em tập trung là gợi ý tính điểm đa yếu tố theo hai tầng: tính trước từ hồ sơ sở thích và điều chỉnh khi phục vụ theo ngữ cảnh hiện tại. Đến Chương 2, em đã xây dựng thiết kế yêu cầu, nghiệp vụ, kiến trúc, dữ liệu, thuật toán và giao diện; phần đánh giá hiệu quả sẽ cần bằng chứng thực nghiệm.”

## 2. Nhớ vai trò và kiến trúc

- **Guest:** xem/tìm kiếm, giỏ cục bộ, gợi ý nguồn nền và ngữ cảnh; chưa có hồ sơ dài hạn, đăng nhập trước khi đặt đơn.
- **Customer:** chức năng công khai cộng tài khoản, yêu thích, đặt/theo dõi đơn, sau mua và hồ sơ cá nhân.
- **Admin:** quản lý hàng hóa, kho, đơn, trả hàng, người dùng, thống kê và hiệu quả gợi ý.
- **React/TypeScript:** giao diện thống nhất và tái sử dụng thành phần.
- **Spring Boot:** một ứng dụng chia module nghiệp vụ, thuận tiện phối hợp giao dịch.
- **PostgreSQL:** dữ liệu chính, ràng buộc và giao dịch. **Redis:** ứng viên/ngữ cảnh dẫn xuất đọc nhanh. **RabbitMQ:** sự kiện cho thư, thông báo và hành vi nghiệp vụ.
- **Security:** kiểm tra danh tính, vai trò và quyền sở hữu ở máy chủ; ẩn nút chưa đủ bảo mật.

## 3. Kể luồng đặt hàng trong 30 giây

```text
Đăng nhập → kiểm tra giỏ và địa chỉ → đọc lại giá/biến thể
→ giữ kho → kiểm tra mã → tính tổng tiền → lưu đơn và snapshot
→ COD hoặc tạo phiên ZaloPay → xác minh thanh toán → xử lý giao hàng.
```

Không tin tổng tiền trình duyệt. Snapshot giữ nguyên thông tin đơn khi giá, sản phẩm hoặc địa chỉ sau đó thay đổi. ZaloPay phải xác minh phía máy chủ; trang quay về không tự chứng minh đã thanh toán.

**Đơn:** PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED → COMPLETED. Hủy từ PENDING/CONFIRMED. Trạng thái thanh toán tách riêng.

**Kho:** số có thể bán = thực tế − đang giữ. Thêm giỏ chưa giữ hàng; đặt đơn tăng lượng giữ; hủy giải phóng giữ; giao thành công mới trừ thực tế và giảm giữ; duyệt trả tăng thực tế. Khóa bản ghi và giao dịch bảo vệ tình huống hai khách tranh món cuối.

**Ví dụ:** có 10, đặt 2 → thực tế 10/giữ 2; giao 2 → thực tế 8/giữ 0; duyệt trả 2 → thực tế 10/giữ 0.

## 4. Trả hàng — câu hay bị hỏi

Đơn phải thuộc khách, DELIVERED/COMPLETED, đã thanh toán và trong bảy ngày từ lần đầu giao thành công; chưa có hồ sơ trả; có lý do.

```text
Gửi yêu cầu REQUESTED → Admin xét
 ├─ REJECTED: lưu lý do, không hoàn kho
 └─ APPROVED: hoàn kho + hoàn lượt dùng mã nếu có + lưu biên nhận.
```

Phiên bản và khóa xử lý tranh chấp; biên nhận ngăn cộng kho/hoàn lượt mã lặp. Hiện trả toàn bộ đơn, chưa trả từng phần. Duyệt là mốc hoàn kho; chưa có quy trình nhận hàng/kiểm định riêng. **Chưa có hoàn tiền ZaloPay tự động.**

## 5. Gợi ý — học kỹ đoạn này

**Một câu:** “Em kết hợp năm tín hiệu đã chuẩn hóa, điều chỉnh theo giá và phiên, sau đó lọc điều kiện mua và đa dạng hóa.”

**Tầng nền:** hành vi → đóng góp có suy giảm → sở thích danh mục/thương hiệu/giá → chấm ứng viên → lưu tối đa 150 mục Redis.

**Tầng online:** chọn tập cá nhân hoặc dự phòng → bổ sung ngữ cảnh khi phù hợp → lọc đang bán/còn hàng/đã mua/loại trừ → tăng điểm theo phiên → đa dạng hóa/trộn nguồn → danh sách cuối.

### Những con số quan trọng

| Nội dung | Ghi nhớ |
|---|---|
| Hành vi dài hạn | Xem 1; giỏ 3; yêu thích 4; đánh giá 5; mua 6×min(số lượng,3) |
| Suy giảm dài hạn | a = trọng số × exp(−0,01×tuổi ngày) |
| Năm tiêu chí | Danh mục 30%; thương hiệu 20%; tương tác 20%; phổ biến 15%; đánh giá 15% |
| Giá | Đủ ba quan sát: trong P25–P75 nhân 1,2; ngoài nhưng lệch tâm ≤50% nhân 1; còn lại 0,8. Thiếu dữ liệu nhân 1 |
| Phiên | Xem 1, yêu thích 2, giỏ 3; ảnh hưởng giảm nửa sau 30 phút |
| Tương đồng phiên | Cùng danh mục 0,5; cùng thương hiệu 0,3; giá tối đa 0,2 |
| Hệ số phiên | 1+0,5z/(z+1): từ 1, tiến gần 1,5 |
| Chống lặp | Nhân 0,75 khi trùng danh mục cả hai mục cuối; nhân thêm 0,75 khi trùng thương hiệu mục cuối |

**Ví dụ:** năm tín hiệu 0,8/0,6/0,5/0,4/0,9 → tổng 0,655; giá ưu tiên → 0,786; z=1 → hệ số phiên 1,25 → điểm 0,9825 trước đa dạng hóa.

**Tại sao chọn cách này?** Ít dữ liệu ban đầu, có thuộc tính sản phẩm sẵn, cần giải thích rõ điểm số và xử lý người mới. Các nguyên lý dựa trên nghiên cứu; cách phối hợp/trọng số/ngưỡng là thiết kế của em và cần thực nghiệm. Chưa phải lọc cộng tác hoặc học sâu huấn luyện. Điểm không phải xác suất mua, không phải độ chính xác.

**Phổ biến:** chuẩn hóa logarit để giảm chênh lệch. **Đánh giá:** làm trơn theo số lượt đánh giá để một lượt năm sao không chi phối quá mức. **Giá:** dùng hành vi thêm giỏ/yêu thích/mua thay vì mọi lượt xem để ước lượng mức quan tâm.

**Người mới:** dùng xu hướng/dự phòng; có dữ liệu rồi tính nền. Guest có thể được điều chỉnh theo phiên/PDP/giỏ, nhưng không có hồ sơ dài hạn gắn tài khoản.

### Bao lâu tính lại?

- TTL tập cá nhân **7 giờ**, trending **15 phút**; TTL không phải lịch tính lại.
- Cập nhật theo hành vi có ngưỡng và cooldown; không hứa tức thì.
- Batch **mặc định tắt** trong cấu hình file. Nếu bật mặc định: sáu giờ; trending fixed delay mười phút. Môi trường demo có thể ghi đè, phải kiểm tra trước khi khẳng định.
- RabbitMQ ghi nhận sự kiện nghiệp vụ; tính trước còn dùng executor nền, không phải mọi job đều đi qua RabbitMQ.

## 6. Dữ liệu, giao diện và đánh giá

**38 bảng ứng dụng + 6 view**, tách bảng lịch sử Flyway kỹ thuật. ER Chen giải thích nghiệp vụ; sơ đồ bảng giải thích triển khai. Phân biệt lịch sử hành vi (`user_events`), hồ sơ dẫn xuất (`user_preference_snapshots`) và đo lường (`recommendation_telemetry`).

Gợi ý có tại trang chủ, chi tiết, sau thêm giỏ và trang giỏ. Admin có màn hình hiệu quả gợi ý. **CTR = số impression có nhấp hợp lệ / tổng impression hợp lệ ×100%.** CTR và độ bao phủ hồ sơ không tự chứng minh tăng doanh thu. Muốn đánh giá cần baseline phổ biến và chia dữ liệu theo thời gian, không dùng dữ liệu tương lai để tạo gợi ý quá khứ.

## 7. Những câu tuyệt đối tránh nói quá

| Tránh khẳng định | Nên nói |
|---|---|
| “Đã chứng minh tăng doanh thu” | “Mục tiêu cải thiện trải nghiệm; cần thực nghiệm để kết luận hiệu quả” |
| “Trọng số là tối ưu” | “Bộ tham số ban đầu do em thiết kế, cần so sánh” |
| “Guest chỉ được trending, không có ngữ cảnh” | “Không có hồ sơ dài hạn; vẫn có gợi ý theo ngữ cảnh” |
| “Duyệt trả hàng là đã chuyển tiền” | “Hiện hoàn kho/lượt mã; hoàn tiền chưa tự động” |
| “RabbitMQ không thể mất sự kiện” | “Có retry, nhưng phát sau commit chưa có outbox vẫn có rủi ro” |
| “Cứ bảy giờ mới đổi gợi ý” | “TTL khác lịch; còn điều chỉnh phiên và cập nhật hành vi” |

## 8. Khi mở sơ đồ để trình bày

**Ngữ cảnh:** ranh giới và hệ thống ngoài. **Use Case:** ai làm gì. **Hoạt động:** bước và nhánh quyết định. **Trình tự:** ai gọi ai. **Kiến trúc:** thành phần và trách nhiệm. **ERD:** dữ liệu và quan hệ. **Pipeline gợi ý:** từ hành vi đến kết quả. **Giao diện:** thiết kế xuất hiện ở đâu trong hành trình.

Kết thúc: “Em đã xây dựng cơ sở phân tích và thiết kế đến hết Chương 2. Phần tiếp theo em tập trung kiểm thử, dữ liệu đánh giá gợi ý và kiểm chứng các lựa chọn thiết kế, đặc biệt là bộ trọng số và các tình huống giao dịch đồng thời.” Chỉ dùng câu này sau khi đã rà soát file báo cáo đủ nội dung/hình thực tế.
