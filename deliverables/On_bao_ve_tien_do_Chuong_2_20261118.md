# ÔN BẢO VỆ TIẾN ĐỘ LẦN 1 — PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG

**Đề tài:** Xây dựng website thương mại điện tử thời trang sử dụng Spring Boot, Redis, RabbitMQ và hệ thống gợi ý sản phẩm sử dụng thuật toán Hybrid Scoring.

**Ngày đối chiếu mã nguồn:** 18/11/2026. **Buổi dự kiến trình bày:** 19/11/2026.

**Cách sử dụng:** Đọc mục 1 trước để nắm thông điệp chính; đọc kỹ mục 4 và 5 về giao dịch và trả hàng; dành nhiều thời gian nhất cho mục 6 về gợi ý. Mục 10 là câu hỏi luyện trả lời. Đây là tài liệu ôn nói, không phải nội dung chép nguyên vào báo cáo.

**Giới hạn của tài liệu:** Các luồng dưới đây được đối chiếu với mã nguồn và cấu hình trong dự án. Chưa chạy lại hệ thống, kiểm thử hay kiểm tra biến môi trường máy triển khai trong lượt tổng hợp này. Vì vậy, “đã có trong mã nguồn” không đồng nghĩa đã được kiểm chứng bằng buổi chạy thực tế hôm nay. Các số liệu ví dụ được ghi rõ là minh họa.

---

## 1. Nắm đề tài trong một phút

> Đề tài của em giải quyết hai nhóm vấn đề. Thứ nhất là xây dựng hành trình mua sắm thời trang từ tìm kiếm, chọn màu sắc và kích cỡ, quản lý giỏ hàng, đặt hàng đến xử lý sau mua. Thứ hai là khai thác dữ liệu hành vi để giới thiệu những sản phẩm phù hợp hơn với từng khách hàng và ngữ cảnh mua sắm.
>
> Điểm em tập trung là cơ chế gợi ý tính điểm đa yếu tố theo hai tầng. Tầng nền xây dựng hồ sơ sở thích và tính trước tập ứng viên; tầng phục vụ lọc điều kiện mua, điều chỉnh theo phiên hiện tại và lựa chọn danh sách cuối cùng. Cách tổ chức này giúp cân bằng giữa mức độ phù hợp và chi phí xử lý khi người dùng mở trang.
>
> Đến phạm vi Chương 2, em trình bày yêu cầu, mô hình nghiệp vụ, kiến trúc, dữ liệu, thuật toán và giao diện. Chất lượng gợi ý cần được đánh giá bằng thực nghiệm; em chưa xem việc có danh sách cá nhân hóa là bằng chứng đã tăng doanh thu.

**Năm ý phải nhớ:** mua sắm đầy đủ; tồn kho theo biến thể; giao dịch có kiểm soát; gợi ý hai tầng; phân biệt rõ thiết kế, triển khai và kết quả đánh giá.

## 2. Các chức năng nổi bật và ý nghĩa

| Nhóm | Hệ thống làm gì? | Điểm nên giải thích với hội đồng |
|---|---|---|
| Tài khoản và quyền | Đăng ký, xác minh email, đăng nhập mật khẩu/Google, khôi phục mật khẩu, quản lý hồ sơ | Máy chủ kiểm tra danh tính, vai trò và quyền sở hữu dữ liệu |
| Sản phẩm thời trang | Danh mục, thương hiệu, nhãn, hình ảnh, tìm kiếm/lọc, màu sắc và kích cỡ | Sản phẩm chung khác với biến thể có SKU, giá và tồn kho riêng |
| Giỏ hàng và yêu thích | Giỏ Guest, giỏ tài khoản, gộp giỏ sau đăng nhập, lưu yêu thích | Thêm giỏ thể hiện ý định mua; chưa giữ hàng |
| Đặt hàng và giảm giá | Đọc lại giá, kiểm tra địa chỉ, giữ kho, kiểm tra mã và tính tiền | Không tin giá và tổng tiền do trình duyệt tự tính |
| Thanh toán | COD và ZaloPay, xác minh kết quả, xử lý thông báo lặp và đối soát | Trạng thái đơn khác trạng thái thanh toán |
| Vận hành đơn | Xác nhận, xử lý, giao hàng, giao thành công, hoàn tất hoặc hủy | Chỉ cho phép các bước chuyển trạng thái hợp lệ |
| Trả hàng | Kiểm tra điều kiện, tiếp nhận, duyệt/từ chối, hoàn kho và hoàn lượt dùng mã | Trả hàng khác hủy đơn; duyệt trả hàng khác chuyển tiền hoàn |
| Đánh giá | Ghi nhận đánh giá gắn với điều kiện mua và kiểm duyệt | Đánh giá là dữ liệu chất lượng sản phẩm; số lượng đánh giá ảnh hưởng độ tin cậy |
| Gợi ý | Hồ sơ dài hạn, ngữ cảnh phiên, danh sách xu hướng, đa dạng hóa | Hybrid Scoring theo quy tắc; chưa phải mô hình học sâu hoặc lọc cộng tác huấn luyện |
| Quản trị và đo lường | Sản phẩm, kho, đơn, người dùng, báo cáo, hiệu quả gợi ý | Có thể theo dõi hiển thị, nhấp và mức độ phục vụ cá nhân hóa |
| Thông báo và thư | Phát sự kiện, xử lý qua RabbitMQ, thông báo quản trị qua SSE | Tách tác vụ phụ khỏi nghiệp vụ chính; dữ liệu thông báo có lưu trữ |

### Phân biệt ba nhóm người dùng

- **Guest:** người chưa đăng nhập; được xem, tìm kiếm sản phẩm, quản lý giỏ cục bộ và nhận gợi ý từ nguồn nền/ngữ cảnh. Chưa có hồ sơ sở thích dài hạn gắn tài khoản; phải đăng nhập trước khi đặt đơn.
- **Customer:** dùng các màn hình công khai và thêm chức năng cá nhân, đặt hàng, sau mua, gợi ý dựa trên hồ sơ tài khoản. Chỉ thao tác dữ liệu của mình.
- **Admin:** dùng khu quản trị theo quyền được cấp. Không thể tự đăng ký để trở thành Admin. Không nên nói “Admin mặc nhiên kế thừa toàn bộ nghiệp vụ Customer” nếu sơ đồ và chính sách không xác định như vậy.

Google, ZaloPay, dịch vụ thư và lưu trữ ảnh là **hệ thống bên ngoài tham gia tương tác**, không phải vai trò người mua trong cơ sở dữ liệu. PostgreSQL, Redis và RabbitMQ là thành phần kỹ thuật bên trong kiến trúc, không đặt làm tác nhân người dùng trong Use Case nghiệp vụ.

## 3. Kiến trúc: vì sao chọn cách tổ chức này?

### 3.1. Bức tranh tổng thể

```text
Người sử dụng → React/TypeScript → REST API Spring Boot
                                      │
                           Security + module nghiệp vụ
                             ├─ PostgreSQL: dữ liệu chính
                             ├─ Redis: ứng viên/ngữ cảnh/bộ đệm
                             └─ RabbitMQ: sự kiện nghiệp vụ
                                  → xử lý thư, thông báo, hành vi

Dịch vụ tích hợp: Google Identity, ZaloPay, Cloudinary, dịch vụ thư.
```

**Câu trả lời mẫu:** “Em chọn kiến trúc một ứng dụng được chia thành các module nghiệp vụ. Các module tách trách nhiệm nhưng cùng được triển khai trong ứng dụng Spring Boot, phù hợp quy mô đồ án và thuận lợi khi phối hợp giao dịch đơn hàng, tồn kho và mã giảm giá. Em chưa cần tăng chi phí vận hành bằng cách tách ngay thành microservices.”

### 3.2. Vai trò từng công nghệ

| Thành phần | Vì sao dùng trong đề tài? |
|---|---|
| React và TypeScript | Tái sử dụng thẻ sản phẩm, lựa chọn biến thể, danh sách gợi ý; giữ cấu trúc dữ liệu giao diện nhất quán và phát hiện lỗi kiểu |
| Spring Boot | Tổ chức API, nghiệp vụ, giao dịch dữ liệu và tích hợp các dịch vụ |
| Spring Security | Xác thực và kiểm tra quyền phía máy chủ, bảo vệ từng nhóm API |
| PostgreSQL | Dữ liệu liên quan chặt chẽ, cần khóa ngoại, ràng buộc, lịch sử và giao dịch |
| Redis | Đọc nhanh tập ứng viên và ngữ cảnh; giảm tính lại lịch sử trong mỗi yêu cầu |
| RabbitMQ | Phân phối sự kiện cho tác vụ thư, thông báo và ghi nhận hành vi nghiệp vụ |
| Docker Compose | Mô tả các dịch vụ phụ thuộc để dựng môi trường nhất quán |

**Cần nhớ:** Có RabbitMQ không làm ứng dụng thành microservices. Redis không quyết định số hàng còn bán; PostgreSQL và nghiệp vụ kho vẫn là nguồn kiểm tra giao dịch.

### 3.3. REST API và bảo mật

API tổ chức theo tài nguyên, ví dụ sản phẩm, giỏ hàng, đơn hàng và yêu cầu trả hàng. Các thao tác dùng phương thức HTTP phù hợp, kiểm tra dữ liệu đầu vào, phân trang khi cần và trả lỗi có mã để giao diện xử lý. API công khai khác API yêu cầu đăng nhập và API `/v1/admin/**`.

Khi đăng nhập thành công, hệ thống cấp access token JWT và refresh token. JWT được kiểm tra để xác định danh tính và quyền; refresh token có lưu bản băm trong cơ sở dữ liệu và được thu hồi/thay mới theo luồng xác thực. Mật khẩu dùng BCrypt. Google hỗ trợ xác minh danh tính; quyền ứng dụng vẫn do hệ thống quản lý.

**Ví dụ:** biết mã đơn của người khác chưa đủ để đọc đơn đó. Máy chủ phải kiểm tra cả mã đơn và chủ sở hữu. Việc ẩn nút trên giao diện chỉ hỗ trợ trải nghiệm, không thay thế phân quyền API.

### 3.4. RabbitMQ hoạt động thế nào?

```text
Giao dịch nghiệp vụ ghi thành công
 → phát sự kiện sau commit
 → topic exchange định tuyến bằng routing key
 → các queue của thư/thông báo/gợi ý
 → consumer xử lý; lỗi có retry và cơ chế dead-letter
```

Ví dụ, thanh toán ZaloPay được xác minh có thể tạo sự kiện để gửi thư, thông báo và ghi nhận hành vi mua. Với COD, sự kiện giao thành công là một nguồn để ghi nhận PURCHASE. Các hành vi PURCHASE/REVIEW nghiệp vụ không được tin chỉ vì trình duyệt tự gửi tên sự kiện đó.

**Giới hạn quan trọng:** Producer hiện phát sau commit và thử gửi tối đa ba lần khi có ngoại lệ. Đây chưa phải transactional outbox, vẫn có khoảng rủi ro dữ liệu đã ghi nhưng sự kiện không phát được. Không khẳng định “không bao giờ mất thông điệp” hoặc “mọi tác vụ xử lý đúng một lần”.

**Phân biệt:** RabbitMQ chuyển sự kiện; việc tính trước gợi ý hiện còn dùng executor nền trong ứng dụng. Không nói mọi lần tính lại gợi ý đều là một job được gửi qua RabbitMQ.

## 4. Đặt hàng, thanh toán và tồn kho

### 4.1. Luồng đặt hàng cần kể được

1. Khách đăng nhập, chọn sản phẩm/biến thể và thêm giỏ.
2. Khi xác nhận đặt hàng, máy chủ khóa giỏ cho checkout, kiểm tra địa chỉ thuộc tài khoản.
3. Máy chủ đọc lại thông tin biến thể đang bán và giá hiện tại; tạo bản chụp các dòng hàng.
4. Giữ số lượng kho, kiểm tra/ghi nhận lượt dùng mã giảm giá, tính phí vận chuyển và tổng tiền.
5. Lưu đơn, chi tiết và lịch sử, xóa các dòng giỏ theo luồng checkout trong giao dịch.
6. COD trả kết quả đơn; ZaloPay tiếp tục tạo phiên thanh toán bên ngoài giao dịch tạo đơn. Nếu khởi tạo thanh toán lỗi, có luồng bù trừ.

```text
Tổng thanh toán = Tổng tiền hàng − Giảm giá + Phí giao hàng
```

**Lý do lưu bản chụp:** khách sửa địa chỉ hoặc quản trị viên đổi tên/giá sản phẩm sau đó không được làm thay đổi nội dung đơn đã đặt.

**Lý do không giữ kho lúc thêm giỏ:** giỏ chưa phải cam kết mua; giữ hàng quá sớm dễ làm hàng bị chiếm bởi những giỏ bỏ dở.

### 4.2. Hai loại trạng thái khác nhau

Luồng trạng thái đơn chính:

```text
PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED → COMPLETED
   └─────────┴→ CANCELLED (hủy từ PENDING hoặc CONFIRMED)
```

Thanh toán có trạng thái riêng như chờ, đã thanh toán, thất bại hoặc trạng thái xử lý hoàn trong hệ thống. Một đơn COD được xác nhận chưa có nghĩa đã thu tiền. Đơn ZaloPay chưa được xác minh thanh toán không được chuyển tiếp sang xử lý giao hàng như đơn đã trả tiền.

### 4.3. Kho: nhớ ba phép toán

```text
Hàng có thể bán = quantity − reserved_quantity

Đặt đơn:       reserved_quantity += số đặt
Hủy đơn:       reserved_quantity -= số đã giữ
Giao thành công: quantity -= số giao; reserved_quantity -= số giao
Duyệt trả hàng: quantity += số được hoàn kho
```

**Ví dụ minh họa:** ban đầu kho có 10, đang giữ 0. Đặt 2 sản phẩm → kho thực tế 10, giữ 2, còn bán 8. Giao thành công → kho thực tế 8, giữ 0, còn bán 8. Duyệt trả cả 2 → kho thực tế 10, giữ 0.

**Hai người mua món cuối cùng:** nghiệp vụ khóa các bản ghi kho liên quan trong giao dịch, đọc lại lượng có thể bán rồi mới giữ. Yêu cầu còn lại phải chờ và kiểm tra lại; không chỉ kiểm số trên giao diện. Khóa theo thứ tự nhất quán giúp giảm nguy cơ deadlock; phiên bản hỗ trợ phát hiện dữ liệu quản trị đã cũ. Giới hạn chờ khóa giúp yêu cầu không chờ vô hạn.

### 4.4. COD và ZaloPay

**COD:** khách đặt đơn → Admin xác nhận/xử lý/giao → khi xác nhận DELIVERED, hệ thống tiêu thụ lượng giữ và ghi nhận đã thanh toán COD.

**ZaloPay:** tạo đơn và giữ hàng → tạo phiên thanh toán → khách thanh toán → máy chủ xác minh callback/kết quả qua cơ chế của nhà cung cấp → kiểm tra giao dịch, số tiền và trạng thái → cập nhật thanh toán và xác nhận đơn.

Không kết luận thành công chỉ vì trang trình duyệt quay về có chữ “success”. Callback có thể đến lặp hoặc đến chậm, vì vậy cập nhật phải kiểm tra trạng thái và không nhân đôi tác động. Có bộ đối soát định kỳ cho giao dịch chờ, phụ thuộc cấu hình tích hợp; chu kỳ mặc định trong mã là năm phút, không phải cam kết xử lý mọi giao dịch trong năm phút.

**Trường hợp khó:** tiền về sau khi đơn đã hủy. Mã hiện ghi nhận trạng thái nội bộ và cảnh báo cần hoàn tiền thủ công, không gọi API hoàn tiền ZaloPay. Không dùng chữ REFUNDED nội bộ để chứng minh khách thực nhận tiền.

## 5. Trả hàng: giải thích rõ từ yêu cầu đến hoàn kho

### 5.1. Phân biệt ba việc

| Nghiệp vụ | Khi nào? | Tác động chính |
|---|---|---|
| Hủy đơn | Trước giai đoạn xử lý/giao theo điều kiện | Giải phóng lượng giữ, xử lý lượt mã và trạng thái đơn |
| Trả hàng | Sau giao thành công, đủ điều kiện | Tiếp nhận hồ sơ, xét duyệt; nếu chấp thuận thì hoàn kho và hoàn lượt mã theo quy tắc |
| Hoàn tiền | Trả lại tiền cho người mua | Cần quy trình tài chính/nhà cung cấp; hiện chưa có hoàn tiền ZaloPay tự động |

### 5.2. Điều kiện gửi yêu cầu

- Đơn thuộc khách đang đăng nhập.
- Đơn ở DELIVERED hoặc COMPLETED và trạng thái thanh toán PAID.
- Có lịch sử lần đầu chuyển sang DELIVERED để xác định thời điểm giao.
- Chưa quá bảy ngày kể từ thời điểm giao đó; chưa có hồ sơ trả hàng cho đơn.
- Có lý do hợp lệ.

**Cần nói chính xác:** bảy ngày tính từ lịch sử giao thành công, không tính từ lúc đặt đơn. Luồng hiện là **trả toàn bộ đơn**, chưa thiết kế chọn từng dòng/số lượng để trả một phần. Hồ sơ bị từ chối vẫn là hồ sơ đã tồn tại; không mặc nhiên cho tạo mới lần hai.

### 5.3. Luồng xử lý

```text
Khách gửi yêu cầu
 → máy chủ kiểm tra sở hữu + điều kiện + thời hạn
 → tạo hồ sơ REQUESTED, phát sự kiện thông báo
 → Admin xem đơn, lý do, thời điểm giao và phiên bản hồ sơ
      ├─ Từ chối → REJECTED, lưu lý do; không cộng kho
      └─ Chấp thuận → APPROVED
           → cộng lại số lượng từng biến thể của đơn
           → hoàn lượt dùng mã giảm giá nếu đơn có mã
           → lưu biên nhận và quyết định trong giao dịch
```

**Tại sao cần version và biên nhận?** Hai quản trị viên có thể cùng mở một yêu cầu. Kiểm tra phiên bản và khóa dữ liệu giúp phát hiện quyết định đã thay đổi. Biên nhận hoàn kho/hoàn mã gắn với mã trả hàng giúp thao tác lặp không cộng kho hoặc giảm lượt mã thêm lần nữa. Biên nhận kho còn so khớp dấu vân tay danh sách hàng để phát hiện nội dung lặp không nhất quán.

**Ví dụ:** đơn có hai áo; nhấn duyệt lại cùng yêu cầu không được biến thành cộng bốn áo. Nếu một phần thao tác duyệt phát sinh lỗi, giao dịch phải rollback để tránh hồ sơ đã duyệt nhưng kho chưa cập nhật.

### 5.4. Điểm cần chủ động nói nếu được hỏi sâu

Hiện thao tác duyệt là mốc hoàn kho; chưa có trạng thái vận chuyển trả về, kiểm định hàng thực nhận hoặc luồng hoàn tiền tự động riêng. Vì vậy em trình bày đây là quy trình sau mua trong phạm vi đồ án, và hướng mở rộng là tách tiếp nhận yêu cầu, nhận hàng, kiểm tra chất lượng rồi mới hoàn kho/hoàn tiền. Hồ sơ trả hàng có trạng thái riêng; không tự suy ra rằng trạng thái đơn phải đổi thành RETURNED.

## 6. Thuật toán gợi ý — phần trọng tâm

### 6.1. Hybrid Scoring trong đề tài là gì?

> Em kết hợp nhiều tín hiệu về sở thích và sản phẩm thành một điểm xếp hạng, sau đó điều chỉnh theo ngữ cảnh mua sắm. “Hybrid” trong phạm vi này là kết hợp tín hiệu nội dung, tương tác, phổ biến và đánh giá bằng quy tắc tính điểm. Em chưa triển khai mô hình lọc cộng tác được huấn luyện để gọi đây là kết hợp hai mô hình học máy.

**Vì sao chọn:** dữ liệu ban đầu còn hạn chế, thuộc tính sản phẩm đã có, cần xử lý người dùng mới và cần giải thích được đóng góp của từng yếu tố. Đổi lại, các trọng số và ngưỡng do em thiết kế cần được đánh giá, không tự học tối ưu từ dữ liệu.

### 6.2. Nhìn toàn bộ bằng một luồng

```text
Hành vi + thông tin sản phẩm
 → đóng góp hành vi có suy giảm theo thời gian
 → hồ sơ danh mục, thương hiệu, khoảng giá
 → chấm năm tiêu chí + điều chỉnh giá
 → lưu tối đa 150 ứng viên trong Redis
 → khi mở trang: chọn nguồn và bổ sung ngữ cảnh khi phù hợp
 → lọc đang bán/còn hàng/đã mua/sản phẩm cần loại trừ
 → điều chỉnh theo phiên + đa dạng hóa/trộn nguồn theo vị trí
 → trả danh sách và ghi nhận đo lường hợp lệ
```

**Hai tầng không phải hai hệ thống độc lập:** tầng tính trước giảm việc tổng hợp lịch sử lặp lại; tầng online giữ khả năng phản ánh hành vi mới và điều kiện hàng hóa hiện tại.

### 6.3. Dữ liệu hành vi và đóng góp

| Hành vi dài hạn | Trọng số |
|---|---:|
| Xem sản phẩm | 1 |
| Thêm giỏ | 3 |
| Lưu yêu thích | 4 |
| Đánh giá | 5 |
| Mua | 6 × min(số lượng, 3) |

Một lượt xem chưa thể hiện cam kết mạnh bằng thêm giỏ hoặc mua. Chặn số lượng mua ở ba giúp hạn chế một lần mua nhiều chi phối toàn bộ hồ sơ. REVIEW là tín hiệu mức độ tương tác trong công thức hiện tại; không đồng nghĩa mọi đánh giá thấp đều là sở thích tích cực — đây là một giới hạn có thể cải thiện.

Đóng góp sự kiện e tại thời điểm t:

$$a_e=w_e\exp(-0.01\,\Delta d_e)$$

Trong đó Δd là tuổi sự kiện tính theo ngày. **Ví dụ:** xem hôm nay đóng góp 1; cùng loại sự kiện cách đây 30 ngày đóng góp khoảng 0,741. Công thức giúp hành vi gần đây có ảnh hưởng lớn hơn nhưng không xóa đột ngột lịch sử cũ. Không sử dụng sự kiện phát sinh sau thời điểm đánh giá.

Phổ biến có giới hạn lượt xem theo cùng danh tính–sản phẩm–ngày UTC khi tổng hợp; không tính mọi lần tải lại như tín hiệu phổ biến độc lập không giới hạn.

### 6.4. Xây dựng hồ sơ sở thích

- Cộng đóng góp theo **danh mục** để biết người dùng quan tâm nhóm nào.
- Cộng theo **thương hiệu** để phản ánh xu hướng lựa chọn nhãn hàng.
- Lấy quan sát giá dương từ **thêm giỏ, yêu thích và mua**; tính số quan sát, P25, P75 và trung bình.
- Lưu bản tổng hợp vào `user_preference_snapshots` với thời điểm tính và phiên bản cấu trúc.

**P25–P75 là gì?** Khoảng giữa hai phân vị thể hiện vùng giá ở phần giữa các quan sát. Trung bình là tâm được dùng trong bước kiểm tra độ lệch giá. Không gọi P25–P75 là khoảng tin cậy thống kê.

**Vì sao không dùng mọi lượt xem để xác định ngân sách?** Xem có thể chỉ là tò mò; thêm giỏ, yêu thích và mua thể hiện ý định rõ hơn. Đây là lựa chọn thiết kế, vẫn cần đánh giá độ phù hợp.

### 6.5. Năm tiêu chí chấm sản phẩm

| Ký hiệu | Tiêu chí | Cách hiểu ngắn | Hệ số |
|---|---|---|---:|
| C | Danh mục | Điểm sở thích danh mục ứng viên / điểm danh mục cao nhất của người dùng | 0,30 |
| B | Thương hiệu | Điểm sở thích thương hiệu / điểm thương hiệu cao nhất | 0,20 |
| I | Tương tác | Điểm hành vi với chính sản phẩm, chuẩn hóa trên sản phẩm đủ điều kiện | 0,20 |
| P | Phổ biến | Tổng tín hiệu toàn hệ thống, chuẩn hóa logarit | 0,15 |
| R | Đánh giá | Điểm đánh giá được làm trơn theo số lượt đánh giá | 0,15 |

$$W=0.30C+0.20B+0.20I+0.15P+0.15R$$

$$BaseScore=W\times M_{price}\times B_{config}$$

`B_config` là hệ số cấu hình, mặc định 1; không phải tiêu chí thứ sáu. Các tín hiệu được đưa về [0,1]; trường hợp không có mẫu số phù hợp trả 0. Sau nhân các hệ số, điểm cuối có thể vượt 1: **điểm xếp hạng không phải xác suất mua**.

Phổ biến dùng:

$$P=\frac{\ln(1+pop_p)}{\ln(1+pop_{max})}$$

Logarit giảm sự chênh lệch quá lớn khi một số sản phẩm có nhiều tương tác hơn hẳn các sản phẩm khác. Nếu chưa có tín hiệu phổ biến, nguồn trending có thể dự phòng theo số bán và danh mục; trending không đồng nghĩa danh sách cá nhân hóa.

Đánh giá dùng:

$$R=\frac{\frac{n}{n+5}r_p+\frac{5}{n+5}\bar r}{5}$$

`n` là số đánh giá, `r_p` là sao trung bình của sản phẩm, `r̄` là mức trung bình có trọng số theo số đánh giá trên tập sản phẩm đầu vào. Số 5 trong `n+5` là độ mạnh prior; số 5 ở mẫu ngoài là thang năm sao. Khi n=0 dùng mức nền. **Ý nghĩa:** một sản phẩm mới có một đánh giá năm sao chưa chắc đáng tin hơn sản phẩm có nhiều đánh giá ổn định.

### 6.6. Giá điều chỉnh như thế nào?

| Điều kiện | M_price |
|---|---:|
| Chưa đủ ba quan sát hoặc dữ liệu giá không hợp lệ | 1,0 |
| Giá ứng viên nằm trong [P25, P75] | 1,2 |
| Ngoài khoảng trên nhưng lệch trung bình không quá 50% | 1,0 |
| Các giá hợp lệ còn lại | 0,8 |

Giá là hệ số điều chỉnh, không loại bỏ tuyệt đối mọi sản phẩm đắt/rẻ hơn khoảng sở thích. Điều này giữ cơ hội khám phá, đồng thời ưu tiên vùng giá người dùng có khả năng quan tâm.

### 6.7. Phiên hiện tại thay đổi thứ hạng ra sao?

Hồ sơ dài hạn phản ánh “thường thích gì”; phiên phản ánh “đang muốn gì”. Ví dụ, khách thường xem áo nhưng phiên này đang tìm quần: hệ thống cần cân bằng hai tín hiệu thay vì chỉ lặp lại lịch sử áo.

Trọng số phiên: **xem = 1; yêu thích = 2; thêm giỏ = 3**. Đây là bảng riêng, không nhầm với trọng số dài hạn.

$$sim_{price}(p,e)=\max\left(0,1-\frac{|\ln price_p-\ln price_e|}{\ln 3}\right)$$

$$sim(p,e)=0.5\,\mathbf{1}[c_p=c_e]+0.3\,\mathbf{1}[b_p=b_e]+0.2\,sim_{price}(p,e)$$

Hàm chỉ báo **1[điều kiện]** bằng 1 nếu điều kiện đúng và 0 nếu sai. Hai sản phẩm cùng danh mục đóng góp 0,5; cùng thương hiệu thêm 0,3; tương đồng giá tối đa 0,2. Giá bằng nhau có tương đồng 1; chênh tỷ lệ từ ba lần trở lên có thành phần tương đồng giá bằng 0.

$$z_p=\sum_e v_e\,2^{-\Delta m_e/30}\,sim(p,e)$$

$$M_{session}=1+0.5\frac{z_p}{z_p+1},\qquad OnlineScore=BaseScore\times M_{session}$$

Ảnh hưởng sự kiện phiên giảm một nửa sau 30 phút. Hệ số phiên từ 1 và tiến gần 1,5, giúp phản ánh ý định mới nhưng hạn chế tăng điểm không kiểm soát.

### 6.8. Đa dạng hóa và điều kiện bắt buộc

Trước khi trả kết quả, hệ thống kiểm tra trạng thái bán, khả năng còn hàng, sản phẩm đã mua và các loại trừ theo ngữ cảnh. Tại giỏ hàng, phải loại toàn bộ sản phẩm đã có trong giỏ; phần ngữ cảnh giới hạn không được làm mất phạm vi loại trừ đầy đủ.

Danh sách được chọn lần lượt. Nếu ứng viên trùng danh mục với cả hai mục vừa chọn cuối, điểm lựa chọn nhân 0,75; trùng thương hiệu với mục vừa chọn cuối thì nhân thêm 0,75. Mỗi bước chọn lại dựa trên danh sách đã có. PDP còn có bổ sung ứng viên theo ngữ cảnh và trộn nguồn, nên không diễn giải mọi vị trí đều là sort một lần theo cùng một điểm.

**Vì sao:** điểm cao chưa đủ để danh sách hữu ích; quá nhiều sản phẩm gần giống nhau có thể làm giảm cơ hội khám phá. Hết hàng/ngừng bán là điều kiện loại, không phải chỉ trừ một ít điểm.

### 6.9. Ví dụ tính điểm để trình bày

Giả sử C=0,8; B=0,6; I=0,5; P=0,4; R=0,9:

```text
W = 0,30×0,8 + 0,20×0,6 + 0,20×0,5 + 0,15×0,4 + 0,15×0,9
  = 0,655

Nếu giá nằm trong vùng ưu tiên: BaseScore = 0,655×1,2 = 0,786.
Nếu z=1: M_session = 1+0,5×1/2 = 1,25.
OnlineScore = 0,786×1,25 = 0,9825.
```

Đây là ví dụ minh họa với hệ số cấu hình bằng 1. Chưa thể kết luận sản phẩm đứng thứ nhất nếu chưa xét ứng viên khác, ràng buộc và đa dạng hóa.

### 6.10. Người mới, Guest và thời điểm tính lại

| Tình huống | Cách xử lý |
|---|---|
| Có tài khoản và tập cá nhân hợp lệ | Dùng tập cá nhân, tiếp tục lọc và điều chỉnh ngữ cảnh |
| Có lịch sử/hồ sơ nhưng thiếu tập ứng viên | Yêu cầu tính nền; lượt hiện tại phục vụ dự phòng |
| Tài khoản mới chưa có tín hiệu | Dùng xu hướng/danh mục dự phòng; không tạo hồ sơ giả |
| Guest có phiên/PDP/giỏ | Nguồn nền kết hợp ngữ cảnh nếu có; không có hồ sơ dài hạn riêng |
| Thiếu bộ đệm/ngữ cảnh | Suy giảm theo cơ chế dự phòng; không hứa đầy đủ cá nhân hóa |

**Lịch và TTL là hai khái niệm khác nhau:**

- Tập cá nhân lưu Redis tối đa **7 giờ**, trending **15 phút**. Đây là TTL, không phải cứ hết từng khoảng đó mới được tính lại.
- Làm mới theo hành vi mặc định bật: đủ ba lượt xem đang chờ hoặc có thêm giỏ/yêu thích, kết hợp cooldown. Cooldown mặc định 60 giây, nhóm mới 10 giây; không phải cam kết cập nhật ngay sau đúng từng ấy giây.
- Scheduler batch là tùy chọn, **mặc định tắt trong application.yml**. Nếu bật và giữ cấu hình mặc định, batch chạy mỗi sáu giờ theo UTC, trending có fixed delay mười phút.
- Sự kiện nghiệp vụ và yêu cầu thiếu dữ liệu có thể kích hoạt cập nhật nền theo các nhánh tương ứng.

**Câu trả lời an toàn:** “Em dùng cập nhật nền theo hành vi và nguồn dự phòng, có lịch batch tùy cấu hình. Em không bắt người mua chờ tính lại toàn bộ mỗi lần mở trang.” Muốn khẳng định lịch đang chạy trên máy demo phải kiểm tra biến môi trường thực tế. Không dùng nút tính lại thủ công làm điểm nổi bật của thuật toán.

### 6.11. Cơ sở nghiên cứu và phần tự xây dựng

Các ý tưởng nền em vận dụng gồm phản hồi ngầm từ hành vi, suy giảm theo thời gian, tổng hợp nhiều tín hiệu, làm trơn đánh giá khi ít mẫu và cân bằng liên quan–đa dạng. Các trọng số 0,30/0,20/0,20/0,15/0,15, ngưỡng giá, mức tăng phiên và quy tắc phạt lặp là **thiết kế cụ thể của đề tài**, không khẳng định được một bài báo chứng minh tối ưu cho dữ liệu cửa hàng này.

Khi hội đồng hỏi “tự làm phần nào?”, trả lời: “Em lựa chọn tín hiệu phù hợp dữ liệu sản phẩm thời trang, thiết kế cách chuẩn hóa và phối hợp trọng số, cơ chế giá, tầng ngữ cảnh, quy tắc lọc và đa dạng hóa; sau đó triển khai thành luồng tính trước–phục vụ. Em dựa trên cơ sở nghiên cứu để lựa chọn hướng tiếp cận, còn hiệu quả của bộ tham số cần kiểm chứng trên dữ liệu thực nghiệm.”

Nếu cần dẫn tên tài liệu, sử dụng đúng các tài liệu và số trang/phần đã trích trong mục 2.5 của bản báo cáo đang nộp; không gán nguyên công thức tự thiết kế cho một tác giả khác.

## 7. Cơ sở dữ liệu: nhìn sơ đồ và nói được gì?

Theo các lệnh tạo đối tượng trong migrations hiện tại, thiết kế có **38 bảng ứng dụng và sáu view**. Bảng lịch sử Flyway là đối tượng kỹ thuật do công cụ quản lý migration tạo riêng. View là truy vấn được đặt tên, không mặc nhiên là bảng lưu vật lý độc lập; không đếm tất cả khối trên DBeaver thành bảng nghiệp vụ.

| Nhóm | Ví dụ | Ý nghĩa thiết kế |
|---|---|---|
| Danh tính/quyền | users, roles, user_roles, addresses, các token | Tách danh tính, vai trò và dữ liệu tài khoản |
| Hàng hóa | products, product_variants, categories, brands, tags, inventory | Sản phẩm chung; biến thể cụ thể; kho theo biến thể |
| Giao dịch | carts, cart_items, orders, order_items, payment_transactions | Từ ý định mua đến cam kết và kết quả thanh toán |
| Sau mua | order_returns, các return_receipts, lịch sử trạng thái | Truy vết quyết định và chống tác động lặp |
| Gợi ý | user_events, user_preference_snapshots, recommendation_telemetry | Phân biệt dữ liệu gốc, hồ sơ dẫn xuất và đo lường |
| Vận hành | thông báo, nhật ký, bộ đếm mã đơn | Hỗ trợ theo dõi và xử lý nghiệp vụ |

**Quan hệ tiêu biểu:** người dùng–đơn là một–nhiều; sản phẩm–biến thể là một–nhiều; người dùng–vai trò và sản phẩm–nhãn dùng bảng liên kết cho nhiều–nhiều. Các liên kết phải theo khóa ngoại thật, không tự vẽ liên kết chỉ vì hai bảng đều có một cột mang tên product_id.

**Thuộc tính tiêu biểu:** UUID cho định danh; số thập phân cho tiền; timestamp có múi giờ cho thời điểm; JSONB cho metadata/bản đồ điểm linh hoạt. Snapshot giữ nội dung giao dịch cũ, không đồng nhất snapshot với cache Redis.

**Đọc hai loại sơ đồ:** ER Chen giải thích thực thể, thuộc tính và quan hệ nghiệp vụ; lược đồ bảng/ERD vật lý giải thích bảng, khóa, kiểu và liên kết triển khai. Sơ đồ tổng quan dùng định hướng; các hình chi tiết mới dùng để trình bày chữ và ràng buộc ở kích thước đọc được.

## 8. Giao diện và đo hiệu quả gợi ý

Sơ đồ phân luồng tổng thể đặt ở đầu 2.6, thể hiện các màn hình dùng chung và phạm vi chức năng Guest/Customer/Admin. Các tiểu mục dùng ảnh màn hình cụ thể, không lặp lại toàn bộ sơ đồ điều hướng.

Các vị trí gợi ý cần nhận diện trên giao diện:

1. Trang chủ: “Gợi ý cho bạn” hoặc “Xu hướng” theo nguồn.
2. Chi tiết sản phẩm: “Có thể bạn cũng thích”.
3. Sau thêm giỏ: danh sách trong hộp thoại xác nhận.
4. Trang giỏ: “Sản phẩm gợi ý theo giỏ hàng”.
5. Admin: màn hình “Hiệu quả gợi ý” để theo dõi, không phải chức năng người mua.

**CTR:** tỷ lệ impression có ít nhất một nhấp hợp lệ trên tổng impression hợp lệ, nhân 100%. Trong hệ thống, không lấy số click thô tùy ý chia lượt tải API. Dữ liệu đo lường có liên kết hiển thị–nhấp, nguồn và vị trí, kiểm tra danh tính/thông tin ký; phạm vi dashboard tách dữ liệu LIVE và nhóm khách phù hợp.

**Phân biệt:** độ bao phủ hồ sơ thể hiện khả năng có dữ liệu hồ sơ; widget có mục cá nhân hóa thể hiện tình trạng phục vụ; CTR thể hiện tương tác với nội dung đã hiển thị. Không chỉ số nào tự chứng minh tăng doanh thu.

Ở Chương 2, cần giải thích **thiết kế cách đánh giá**: so sánh với baseline phổ biến, tách lịch sử trước thời điểm đánh giá khỏi tương tác tương lai, dự kiến dùng Precision@K/Recall@K hoặc chỉ số phù hợp dữ liệu. Chỉ công bố kết quả đã đo khi có dữ liệu và quy trình thực nghiệm ở Chương 3.

## 9. Các sơ đồ Chương 2: mỗi loại trả lời một câu hỏi

| Mục | Câu hỏi cần trả lời khi chỉ vào hình |
|---|---|
| 2.1 Yêu cầu | Ai cần gì? Điều kiện chức năng và chất lượng nào cần đáp ứng? |
| 2.2.1 Ngữ cảnh | Ranh giới hệ thống ở đâu, trao đổi với ai/hệ thống ngoài nào? |
| 2.2.2 Phân rã chức năng | Những nhóm công việc nào tạo thành hệ thống? |
| 2.2.3 Use Case tổng quát | Tác nhân đạt những mục tiêu gì trong hệ thống? |
| 2.2.4 Use Case chi tiết | Điều kiện trước/sau, luồng chính, thay thế và ngoại lệ của chức năng? |
| 2.2.5 Hoạt động | Quy trình đi theo các bước và nhánh quyết định nào? |
| 2.2.6 Trình tự | Thành phần nào gọi thành phần nào, theo thứ tự gì? |
| 2.3 Kiến trúc | Thành phần chịu trách nhiệm gì và giao tiếp ra sao? |
| 2.4 Dữ liệu | Lưu những gì, quan hệ/ràng buộc nào bảo toàn nghiệp vụ? |
| 2.5 Gợi ý | Từ tín hiệu đến hồ sơ, điểm số và danh sách cuối thế nào? |
| 2.6 Giao diện | Các thiết kế xuất hiện thành màn hình và hành trình ra sao? |

**Include:** hành vi dùng chung được đưa vào Use Case cơ sở; mũi tên từ Use Case cơ sở đến Use Case được bao gồm. **Extend:** bổ sung hành vi theo điều kiện tại điểm mở rộng; mũi tên từ phần mở rộng đến Use Case cơ sở. Không dùng include chỉ để diễn tả thứ tự màn hình hoặc buộc mọi nghiệp vụ nối về đăng nhập: trạng thái đã đăng nhập có thể là tiền điều kiện.

## 10. Câu hội đồng có thể hỏi — luyện trả lời ngắn

### 1. Điểm khác biệt so với website bán hàng thông thường là gì?

“Ngoài chức năng bán hàng, em tích hợp gợi ý vào từng ngữ cảnh mua sắm. Danh sách vừa khai thác hồ sơ dài hạn vừa phản ánh phiên hiện tại, đồng thời lọc khả năng mua và đa dạng hóa. Em cũng thiết kế đo lường để có cơ sở đánh giá sau triển khai.”

### 2. Thuật toán do em tự nghĩ hay lấy từ tài liệu?

“Các nguyên lý được tham khảo từ nghiên cứu về hệ gợi ý. Em tự thiết kế cách phối hợp và bộ tham số phù hợp dữ liệu của đề tài. Em phân biệt rõ nguyên lý tham khảo với công thức cụ thể và chưa gọi bộ trọng số là tối ưu.”

### 3. Vì sao không dùng AI/học sâu?

“Dữ liệu tương tác ban đầu còn ít; mô hình phức tạp cần dữ liệu và đánh giá tương ứng. Em ưu tiên cách tính giải thích được, triển khai được với dữ liệu sẵn có và có baseline để kiểm chứng trước khi mở rộng.”

### 4. Vì sao danh mục 0,30 mà thương hiệu 0,20?

“Em ưu tiên nhóm nhu cầu sản phẩm, sau đó bổ sung sở thích nhãn hàng và hành vi. Đây là giả thuyết thiết kế ban đầu. Để chứng minh giá trị cần so sánh nhiều bộ trọng số trên cùng tập đánh giá, không chỉ dựa vào trực giác.”

### 5. Khách chưa đăng nhập có được cá nhân hóa không?

“Chưa có hồ sơ dài hạn gắn tài khoản, nhưng vẫn có thể điều chỉnh theo sản phẩm đang xem, phiên hoặc giỏ. Em phân biệt gợi ý theo ngữ cảnh với cá nhân hóa dài hạn.”

### 6. Mở trang có tính lại toàn bộ thuật toán không?

“Không. Tầng nền tính trước tập ứng viên. Khi phục vụ chỉ chọn nguồn, bổ sung ngữ cảnh khi cần, lọc và xếp lại tập có giới hạn. Khi thiếu dữ liệu, yêu cầu hiện tại có nguồn dự phòng trong lúc có thể tính nền.”

### 7. Người dùng vừa xem sản phẩm mới thì tại sao chưa đổi hết danh sách?

“Hành vi phiên có thể tác động khi xếp lại; hồ sơ nền được cập nhật theo ngưỡng/cooldown và tiến độ xử lý. Đa dạng hóa và các ứng viên khác cũng ảnh hưởng nên một hành vi không bắt buộc làm toàn bộ danh sách đổi ngay.”

### 8. Bao lâu tính lại toàn bộ?

“Batch là tùy chọn, cấu hình mặc định sáu giờ nếu bật, nhưng mặc định trong file đang tắt. Hệ thống còn cập nhật theo hành vi và khi thiếu tập ứng viên. TTL bảy giờ là thời hạn cache, không phải lịch bắt buộc tính lại.”

### 9. Làm sao biết gợi ý tốt?

“Em cần so sánh với danh sách phổ biến trên cùng cách chia dữ liệu theo thời gian, đánh giá khả năng tìm đúng sản phẩm người dùng quan tâm và theo dõi tương tác thực. Danh sách khác nhau giữa hai tài khoản chưa đủ chứng minh tốt hơn.”

### 10. Tại sao cần cả PostgreSQL và Redis?

“PostgreSQL giữ dữ liệu gốc và tính nhất quán. Redis giữ dữ liệu dẫn xuất cần truy xuất nhanh. Mất cache có thể tạo lại; mất dữ liệu đơn hàng thì không thể xem như mất cache.”

### 11. Hai khách cùng đặt sản phẩm cuối thì sao?

“Máy chủ khóa bản ghi kho, kiểm tra lượng có thể bán rồi giữ trong giao dịch. Yêu cầu sau kiểm tra lại trên dữ liệu đã cập nhật. Em không dựa vào con số còn hàng trên màn hình.”

### 12. Vì sao thanh toán xong chưa trừ kho thực tế ngay?

“Thiết kế phân biệt lượng giữ cho đơn với lượng kho thực tế. Lượng giữ đã làm giảm khả năng bán; khi giao thành công mới tiêu thụ lượng giữ và trừ kho. Nhờ đó có thể giải phóng giữ khi hủy trước xử lý.”

### 13. Khách đổi địa chỉ thì đơn cũ có đổi không?

“Không, đơn giữ bản chụp người nhận và chi tiết hàng tại thời điểm đặt. Dữ liệu hồ sơ mới không viết lại lịch sử giao dịch.”

### 14. Duyệt trả hàng có hoàn tiền chưa?

“Hiện duyệt trả hàng cập nhật hồ sơ, hoàn kho và lượt dùng mã theo giao dịch. Chưa có tích hợp hoàn tiền ZaloPay tự động; phần tài chính cần đối soát/xử lý riêng. Em không đồng nhất duyệt trả hàng với tiền đã về khách.”

### 15. Hai Admin cùng duyệt một yêu cầu thì sao?

“Hệ thống khóa và kiểm tra phiên bản hồ sơ. Ngoài ra có biên nhận theo mã trả hàng để thao tác lặp không cộng kho hay hoàn lượt mã nhiều lần.”

### 16. RabbitMQ hỏng có mất đơn không?

“Đơn được lưu trong giao dịch trước khi phát sự kiện. Lỗi phát không có nghĩa đơn chưa lưu, nhưng thư/thông báo có thể chưa được xử lý. Cơ chế hiện chưa có outbox nên em không khẳng định sự kiện luôn được bảo toàn.”

### 17. Vì sao ERD quá nhiều bảng?

“Các nhóm dữ liệu có vòng đời và yêu cầu riêng: giao dịch, lịch sử, bảo mật, hồ sơ và đo lường. Em trình bày tổng quan để nhìn toàn hệ thống, rồi dùng hình chi tiết cho các quan hệ cần giải thích. Sáu view phục vụ truy xuất không được đếm thành sáu bảng nghiệp vụ mới.”

### 18. Phần nào còn cần hoàn thiện sau tiến độ lần một?

“Em cần hoàn thiện bằng chứng kiểm thử, dữ liệu đánh giá gợi ý, thử nghiệm trọng số và hiệu năng trong môi trường xác định. Các hướng kỹ thuật tiếp theo gồm outbox cho sự kiện, quy trình nhận hàng trả/kiểm định và hoàn tiền tự động.”

## 11. Gợi ý trình bày trong 5–7 phút

| Thời gian | Nội dung | Hình nên mở |
|---|---|---|
| 0:00–0:45 | Bài toán, mục tiêu, phạm vi một cửa hàng | Tiêu đề + yêu cầu |
| 0:45–1:30 | Ba nhóm người dùng và nhóm chức năng | Use Case tổng quát |
| 1:30–2:15 | Kiến trúc, vai trò DB/Redis/RabbitMQ | Kiến trúc tổng thể |
| 2:15–3:00 | Checkout, giữ kho và trả hàng | Hoạt động/trình tự phù hợp |
| 3:00–5:00 | Hai tầng gợi ý, năm tiêu chí, phiên và người mới | Quy trình gợi ý + bảng trọng số |
| 5:00–6:00 | Dữ liệu và giao diện tiêu biểu | ERD nhóm chính + UI gợi ý |
| 6:00–7:00 | Kết quả thiết kế, phần cần kiểm chứng tiếp | Nội dung đánh giá dự kiến |

Nếu ít thời gian, ưu tiên một hình kiến trúc, một luồng giao dịch và một hình gợi ý; không mở liên tiếp tất cả sơ đồ rồi chỉ đọc tên khối.

## 12. Rà soát trước buổi bảo vệ

- [ ] Báo cáo có đủ 2.1–2.7 theo mục lục; tên hình, chú thích và tham chiếu đã cập nhật.
- [ ] Use Case, hoạt động, trình tự và mô tả cùng phản ánh Guest/Customer/Admin thống nhất.
- [ ] Chuẩn bị đúng ảnh hồ sơ sở thích, pipeline và người dùng mới đã duyệt; không dùng hình cũ trộn cả tính hồ sơ lẫn xếp hạng trong một bước.
- [ ] Đọc được các khối chính trên hình khi đưa lên màn hình; có ảnh chi tiết thay vì cố đọc mọi cột trên ERD tổng thể.
- [ ] Nhớ ba công thức: đóng góp hành vi; tổng năm tiêu chí; điều chỉnh phiên. Giải thích được hàm chỉ báo.
- [ ] Kể được ví dụ kho 10 → giữ 2 → giao 2 → trả 2.
- [ ] Phân biệt hủy đơn, trả hàng, hoàn tiền; không hứa hoàn tiền tự động.
- [ ] Nếu demo lịch nền hoặc TTL, kiểm tra đúng cấu hình môi trường demo trước khi nói.
- [ ] Có tài liệu học thuật đúng bản đã trích trong báo cáo để mở khi được hỏi nguồn.
- [ ] Chưa có kết quả thực nghiệm thì trình bày phương án đánh giá, không tự đưa số độ chính xác hoặc tăng doanh thu.

**Lưu ý về “hoàn thành Chương 2”:** tài liệu này hỗ trợ ôn và rà soát, không thay cho kiểm tra trực tiếp toàn bộ file Word đang chỉnh. Cần tự kiểm tra các vị trí ảnh còn thiếu, đánh số, nội dung đã sửa và sự thống nhất giữa phần viết với sơ đồ mới nhất.

## 13. Nguồn đối chiếu trong dự án

Các đường dẫn dưới đây để mở lại khi cần xác minh, không cần đọc tên lớp trong lúc thuyết trình. Đường dẫn tính từ thư mục gốc `D:\hcl-fashion-ecommerce`.

| Nội dung | Tệp đối chiếu |
|---|---|
| Công thức hành vi, giá, phổ biến, đánh giá | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/HybridScoring.java` |
| Hồ sơ và phân vị giá | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceComputationService.java` |
| Năm tiêu chí và 150 ứng viên | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/CandidateScoringService.java` |
| Phiên và đa dạng hóa | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/OnlineRanking.java` |
| Chọn nguồn, lọc, bổ sung và trộn PDP | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java` |
| Thời hạn bộ đệm | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCache.java` |
| Lịch và cập nhật theo hành vi | `RecommendationScheduler.java`, `UserFreshnessTracker.java`, `RecommendationPrecomputeCoordinator.java` trong cùng thư mục service |
| Giá trị cấu hình mặc định | `backend/src/main/resources/application.yml` |
| Ghi nhận mua/đánh giá từ sự kiện | `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/consumer/RecommendationEventConsumer.java` |
| Tạo đơn và thanh toán ngoài giao dịch | `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutService.java`, `OrderCheckoutTransaction.java` |
| Chuyển trạng thái, giao hàng, hủy và callback | `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java`, `backend/src/main/java/com/conglapdev/fashionecommerce/order/domain/OrderStateMachine.java` |
| Điều kiện và xét duyệt trả | `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java` |
| Kho và biên nhận | `backend/src/main/java/com/conglapdev/fashionecommerce/inventory/entity/Inventory.java`, `backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryReturnService.java` |
| Hoàn lượt mã theo hồ sơ trả | `backend/src/main/java/com/conglapdev/fashionecommerce/promotion/service/CouponReturnService.java` |
| Đối soát thanh toán | `backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentReconciler.java` |
| Xác thực và quyền API | `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java`, `backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java` |
| Phát sự kiện và topology | `backend/src/main/java/com/conglapdev/fashionecommerce/shared/messaging/RabbitMQProducer.java`, `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/RabbitMQConfig.java` |
| Bảng và view | `backend/src/main/resources/db/migration/` |
| Thiết kế gợi ý và vị trí sơ đồ | `docs/diagrams/recommendation-ui-20261110/2.5-thiet-ke-he-thong-goi-y.md`, `2.5-he-thong-goi-y.drawio` |
| Sơ đồ kiến trúc và dữ liệu | `docs/diagrams/architecture-20261109/`, `docs/diagrams/database-20261109/` |

---

**Câu chốt khi kết thúc:** “Điều em muốn làm rõ là mối liên hệ giữa nghiệp vụ bán hàng và cá nhân hóa. Gợi ý phải phù hợp với người mua nhưng vẫn tuân theo trạng thái sản phẩm, tồn kho và ngữ cảnh sử dụng. Các thiết kế ở Chương 2 là cơ sở để em kiểm chứng những yêu cầu đó trong giai đoạn triển khai và đánh giá tiếp theo.”
