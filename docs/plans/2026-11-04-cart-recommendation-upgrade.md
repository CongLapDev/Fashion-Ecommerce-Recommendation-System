# Kế hoạch nâng cấp thêm giỏ hàng, gợi ý theo giỏ và đã xem gần đây

> Bản sao tài liệu gốc ngoài repo, giữ nguyên nội dung lịch sử bên dưới. Sau khi soạn, chủ dự án đã duyệt toàn bộ phạm vi qua brief thực thi kèm R1–R6. Trạng thái “chờ duyệt” bên dưới là trạng thái khi soạn, không phải trạng thái thực thi hiện tại. Xem [as built/R1–R6](../requirements/10-cart-recommendation-upgrade.md), [kiểm thử](../testing/cart-recommendation-upgrade.md) và [bàn giao](../progress/2026-11-05-cart-recommendation-upgrade.md). File gốc `D:\Docs thực tập\2026-11-04-cart-recommendation-upgrade.md` không bị chỉnh sửa.

Ngày soạn: 04/11/2026, Asia/Saigon.

Trạng thái: **BẢN KẾ HOẠCH CHỜ CHỦ DỰ ÁN CHỐT — chưa phải lệnh triển khai.**

Cập nhật theo chốt nội dung mới nhất: giữ recommendation cho Guest dựa trên trending/fallback và ngữ cảnh giỏ; đưa “Đã xem gần đây” lên trước hai hàng gợi ý; banner cảnh báo lừa đảo giao hàng theo ảnh tham chiếu, không có nút/link “Xem thêm”; không hiển thị thông báo giỏ chưa giữ hàng; chốt bỏ “Hoàn thiện phong cách”. Các chốt cụ thể này thay thế đề xuất cũ tương ứng, không đồng nghĩa đã cho phép sửa code ứng dụng.

Mục đích: bàn giao cho agent khác triển khai sau khi người dùng duyệt bản này. Lượt soạn chỉ đọc source và tạo tài liệu; chưa sửa ứng dụng, chạy migration hoặc xác nhận runtime. Đọc lại source, AGENTS.md và trạng thái Git khi bắt đầu; số dòng, số migration và tài liệu lịch sử có thể đã thay đổi.

## 1. Mục tiêu và phạm vi

Nâng cấp trải nghiệm mua hàng theo bố cục tham khảo UNIQLO, giữ nhận diện HCL Fashion và nền nghiệp vụ hiện có:

1. Chọn đúng màu/size/biến thể trước khi thêm giỏ.
2. Thêm thành công mở popup xác nhận có thông tin món vừa thêm và sản phẩm gợi ý.
3. Popup có “Xem giỏ hàng” và “Tiếp tục mua sắm”.
4. Trang giỏ theo thứ tự: banner cảnh báo lừa đảo giao hàng → giỏ/dòng hàng/tạm tính/thanh toán → đã xem gần đây → gợi ý theo giỏ → bán chạy → tiếp tục mua sắm.
5. Kế thừa recommendation hai tầng, bổ sung ngữ cảnh nhiều sản phẩm và loại món trong giỏ.
6. Kế thừa hành vi VIEW_PRODUCT để bổ sung lịch sử xem, không xây hệ thống recommendation mới.

### 1.1 Những điểm đã thống nhất trong trao đổi

- Không làm lại toàn bộ Cart hoặc Recommendation.
- Giỏ tiếp tục dùng variantId; khác màu/size là dòng khác nhau, cùng biến thể cộng số lượng.
- Giữ giỏ khách localStorage, giỏ tài khoản database và hợp nhất sau đăng nhập.
- Không giữ kho khi thêm giỏ; giữ kho tại giao dịch đặt hàng hiện có.
- Đây là quy tắc backend; không hiển thị banner, dòng nhắc hoặc chú thích “giỏ chưa giữ hàng” trong popup/trang giỏ của luồng mới.
- Bỏ “Phong cách của sản phẩm này”, “Hoàn thiện phong cách” và khối gợi ý chung thừa giữa trang giỏ.
- Không tuyên bố “Thường được mua kèm” bằng thuật toán hiện tại; dùng “Sản phẩm gợi ý cho bạn” trong popup.
- Trang giỏ có “Sản phẩm gợi ý theo giỏ hàng”, “Sản phẩm bán chạy” và “Đã xem gần đây”.
- Guest vẫn có gợi ý trong popup và theo giỏ: kế thừa trending/fallback + hành vi phiên, bổ sung ngữ cảnh giỏ. Không ẩn recommendation chỉ vì chưa đăng nhập. Tài khoản dùng nguồn cá nhân nếu có, nếu thiếu vẫn fallback như hiện tại.
- Trending được giữ làm nguồn ứng viên/fallback, không đổi nhãn thành bán chạy và không thêm một hàng trending riêng làm lệch thứ tự đã chốt.
- Banner đầu trang là cảnh báo lừa đảo giao hàng theo đúng nội dung ảnh người dùng cung cấp; bỏ hoàn toàn “Xem thêm”, không có CTA/link thay thế. Chi tiết tại mục 3.5.
- Bổ sung lịch sử xem dựa trên cơ chế đang có; không cần bảng lịch sử riêng ở bản đầu.

### 1.2 Mặc định đề xuất để người dùng duyệt cùng kế hoạch

Các lựa chọn dưới đây là đề xuất triển khai cụ thể, chưa phải tính năng đã có:

| Hạng mục | Mặc định đề xuất |
|---|---|
| Popup | 4 sản phẩm gợi ý đầu, nút thao tác luôn dễ thấy; mobile cuộn ngang |
| Trang giỏ | Tối đa 8 gợi ý theo giỏ, 8 bán chạy và 8 đã xem; không ép đủ khi thiếu dữ liệu |
| Lịch sử cục bộ | Tối đa 20 sản phẩm, hết hạn sau 30 ngày, mới nhất trước |
| Bán chạy bản đầu | Dùng totalSold hiện có, có mô tả nguồn dữ liệu trong tài liệu demo; không tự xây bộ đếm doanh số mới |
| Banner — đã chốt | Cảnh báo lừa đảo giao hàng theo nguyên văn và bố cục tại mục 3.5; HTML/CSS + SVG, không có “Xem thêm”, không có thông báo giỏ chưa giữ hàng |
| Header | Nhấn biểu tượng giỏ đi thẳng /cart, bỏ bước drawer trung gian |
| Thẻ gợi ý trong popup | Chỉ dẫn tới chi tiết sản phẩm, không thêm nhanh bên trong popup |
| Chọn số lượng tại PDP | Có bộ chọn, mặc định 1, giới hạn 10; backend vẫn là nơi quyết định tồn hợp lệ |
| Tiếp tục mua sắm | Trong popup: đóng và giữ nguyên trang; ở /cart: đi /products |

Nếu chủ dự án chỉnh các mặc định, cập nhật bản kế hoạch và tiêu chí tương ứng trước khi triển khai. Sau khi bản kế hoạch được duyệt, agent tự xử lý lựa chọn kỹ thuật thường lệ trong phạm vi; không cần xin duyệt từng file.

## 2. Hiện trạng đã đối chiếu source

### 2.1 Kiến trúc

- Frontend React/TypeScript: pages là màn hình, components là giao diện dùng chung, api là HTTP, hooks là logic dùng lại, utils chứa giỏ khách và feedback.
- Backend Spring Boot modular monolith: Cart sở hữu giỏ, Catalog sở hữu sản phẩm/biến thể, Inventory sở hữu tồn, Recommendation sở hữu scoring/serving/telemetry, User sở hữu user_events.
- Migrations hiện đã có V23__create_admin_notifications.sql. Không sửa migration đã áp dụng; chọn số tiếp theo còn trống tại thời điểm triển khai.

### 2.2 Cart

- ProductDetailPage chọn màu/size, xác định variantId và hiện thêm 1 đơn vị mỗi lần.
- ProductCard.quickAdd tự lấy biến thể active đầu tiên, chưa hỏi khách chọn size/màu.
- CartService.add kiểm tra active/tồn, cộng số lượng, giới hạn 10 và trả CartResponse.
- Giỏ tài khoản trả productId, slug, màu, size, ảnh, đơn giá, số lượng, lineTotal và tồn khả dụng.
- GuestCart v2 chỉ có variantId, quantity, addedAt, productName, thumbnailUrl, price; thiếu productId/slug/màu/size.
- addGuestCartItem hiện cắt số lượng ở mức 10 mà chưa trả kết quả tăng thực tế; có thể hiện thành công dù lượng không tăng.
- Hai nơi thêm hàng đang lặp điều phối mutation, event, badge và feedback.
- StoreLayout có badge, toast, ảnh bay và drawer chỉ chứa tóm tắt. CartDrawer có CTA thanh toán disabled.
- LoginPage gọi merge nhưng chưa trình bày skippedItems. Quy tắc merge hiện tại lấy max(serverQuantity, guestQuantity), sau đó giới hạn tồn và mức 10.
- CartPage đã có tăng/giảm/xóa, tạm tính, trạng thái tồn và checkout; chưa có các hàng sản phẩm bên dưới.

### 2.3 Recommendation

- CandidateScoringService: 30% danh mục + 20% thương hiệu + 20% tương tác + 15% độ phổ biến + 15% đánh giá, có điều chỉnh khoảng giá.
- RecommendationServingService lấy cache cá nhân hoặc trending/fallback, rerank theo phiên, lọc active/tồn/đã mua, đa dạng kết quả.
- Hiện chỉ có một contextProductId và một excludeProductId. PDP bổ sung tối đa 40 ứng viên và trộn ngữ cảnh : nguồn gốc theo tỷ lệ 1:2.
- API cũ k hợp lệ từ 12 đến 20. Không đổi ngầm contract cũ để phục vụ popup 4 món.
- useRecommendations chưa có khóa request theo giỏ hoặc refresh sau một lần thêm cùng sản phẩm.
- RecommendationSection lấy từng chi tiết sản phẩm bằng Promise.allSettled; nhiều hàng dễ phát sinh nhiều request.
- ProductCard bên trong khối gợi ý hiện cũng có quick-add và gắn source catalog; phải xác định đúng nguồn khi dùng ở vị trí mới.
- Telemetry có token server ký và chỉ dành cho Customer đủ điều kiện, không Admin/Guest. Schema và bộ lọc báo cáo chỉ có HOME/PDP; placement hiện VARCHAR(8).
- Trending tính theo hành vi khi có dữ liệu; không đồng nghĩa bán chạy theo số bán.
- Catalog có sort=popular/best-selling theo totalSold. Script seed nhập totalSold từ dữ liệu nguồn; chưa thấy luồng production cập nhật số này theo đơn của website trong các source đã kiểm tra.

### 2.4 Đã xem và cạnh tranh tồn kho

- PDP gửi VIEW_PRODUCT sau tải chi tiết thành công. BehaviorEventService ghi DB, cập nhật Redis best effort và chống lặp VIEW trong 5 phút.
- UserBehaviorReader có đọc hành vi gần nhất theo user/session, nhưng chưa có API/UI lịch sử xem riêng. Không lấy N sự kiện bất kỳ rồi mới lọc VIEW, vì có thể bỏ sót lịch sử thực sự.
- Redis chỉ tối đa 20 sự kiện hỗn hợp, TTL 2 giờ; không dùng làm nguồn lịch sử duy nhất.
- Checkout khóa giỏ tài khoản, reserveAll khóa tồn theo variant bằng PESSIMISTIC_WRITE trong transaction; nhiều variant được chuẩn hóa/sắp thứ tự trước khi khóa.
- Tồn khả dụng = quantity - reservedQuantity. Thiếu một món thì rollback cả giao dịch đặt hàng.
- Quá thời gian chờ khóa có INVENTORY_LOCK_TIMEOUT; ZaloPay pending quá hạn được job nhả giữ kho theo cấu hình. Không sửa cơ chế này trong task.

## 3. Thiết kế trải nghiệm đích

### 3.0 Đồng bộ giao diện HCL Fashion — yêu cầu bắt buộc

- Tham khảo UNIQLO về thứ tự nội dung và luồng thao tác. Popup, bộ chọn biến thể, giỏ, tạm tính, các hàng sản phẩm và CTA phải đồng bộ giao diện storefront HCL Fashion hiện có.
- Đọc DESIGN.md, docs/design/design-system.md nếu còn phù hợp, frontend/src/index.css và CSS/component đang dùng trước khi triển khai. Token/CSS source hiện tại là nguồn xác định màu/font thực tế; không sao toàn bộ màu, font, nút đen hoặc hình dạng nút UNIQLO sang HCL.
- Dùng CSS variables/Tailwind tokens hiện có, không hard-code lại các mã màu thương hiệu trong từng component. Các giá trị dưới đây là baseline đã đối chiếu, cần đọc lại source khi triển khai:

| Thành phần | Token / yêu cầu |
|---|---|
| Nền toàn trang | canvas, hiện #faf8f4; không đổi body hoặc toàn bộ /cart thành trắng chỉ để giống ảnh |
| Panel/tóm tắt | panel, hiện #f3efe7; mặt nội dung trắng chỉ tại các component storefront vốn dùng trắng |
| Nút chính | primary #3f5a3c, hover primary-dark #324a30, chữ trắng |
| Nút phụ | Nền/viền/chữ theo secondary control hiện có; không tự tạo hệ nút mới |
| Chữ chính và giá | ink #29261f; giá sản phẩm không dùng primary làm màu mặc định |
| Chữ phụ | muted #6f675b |
| Đường viền | line #dfd7c9 |
| Điểm nhấn | accent #b54835 hoặc token trạng thái hiện có đúng mục đích; không dùng sage làm nền section lớn |
| Font | Be Vietnam Pro, kế thừa font-sans/font-display hiện có; cùng thang cỡ chữ, weight và line-height với storefront |

- Tái sử dụng ProductCard, ảnh tỷ lệ 3:4, cách định dạng giá VND, bộ chọn số lượng, button và trạng thái loading/error/disabled. Nếu cần card gọn trong popup, tạo variant của component dùng chung; không tạo bản sao khác font/màu/giá.
- Giữ phong cách phẳng hiện có: ảnh sản phẩm không bo góc và không shadow; controls/modal theo radius hiện có. Dùng cùng thang spacing, container width, gutter và breakpoint; popup có thể thu hẹp khoảng cách để phù hợp diện tích nhưng phải nhất quán giữa các card/nút.
- Các section “Đã xem gần đây”, “Sản phẩm gợi ý theo giỏ hàng”, “Sản phẩm bán chạy” thống nhất cấp heading, khoảng cách, tỷ lệ ảnh và cách trình bày giá. Không dùng một nền/màu riêng cho mỗi thuật toán hoặc identity Guest/Account.
- Backdrop, focus ring, hover, disabled và animation theo patterns hiện có; tôn trọng prefers-reduced-motion. Không override global theme hoặc làm thay đổi giao diện ngoài phạm vi để đạt layout mới.
- **Ngoại lệ đã chốt:** banner cảnh báo tại mục 3.5 giữ nền trắng, viền/icon/tiêu đề đỏ và chữ đen giống ảnh. Style ngoại lệ được giới hạn trong banner; không đổi primary/accent hoặc nền toàn trang theo màu banner.
- Nghiệm thu giao diện bằng đối chiếu thực tế với storefront hiện tại trên desktop/mobile: màu nền, font, nút, viền, khoảng cách và card phải cùng hệ. Không chỉ kiểm tra class CSS trong unit test hoặc chỉ chụp riêng banner.

### 3.1 Trang chi tiết sản phẩm

1. Tải sản phẩm thành công, giữ ghi VIEW_PRODUCT và cập nhật lịch sử cục bộ.
2. Khách chọn màu/size và số lượng. Không suy đoán size cho sản phẩm có nhiều lựa chọn.
3. Chỉ cho thêm khi xác định được biến thể active; nếu thiếu lựa chọn, chỉ dẫn rõ “Vui lòng chọn kích cỡ/màu sắc”.
4. Khóa thao tác lặp trong lúc mutation; không tự retry POST thêm giỏ.
5. Thành công: cập nhật giỏ từ kết quả mutation, ghi đúng một ADD_TO_CART, mở popup ngay.
6. Recommendation tải độc lập, không chặn xác nhận thêm hàng hoặc hai CTA.
7. Thất bại: lỗi tại chỗ, không mở popup thành công, không ghi ADD_TO_CART.

### 3.2 Thêm từ thẻ sản phẩm

- Chỉ một biến thể active hợp lệ: cho phép thêm trực tiếp.
- Nhiều biến thể active: mở dialog chọn biến thể và số lượng. Có thể tái sử dụng/tách VariantSelector từ PDP.
- Chọn màu phải reset size không còn hợp lệ. Ảnh và giá đổi theo biến thể đã chọn.
- Không suy ra tồn kho từ active; nếu API chi tiết không có số tồn thì không bịa giới hạn theo tồn. Mutation backend vẫn kiểm tra cuối cùng.
- Hoàn tất mutation thì đóng dialog chọn, sau đó mở dialog xác nhận. Không chồng hai lớp modal.
- Hủy hộp chọn không thêm giỏ, không ghi sự kiện và không mở xác nhận.

### 3.3 Popup xác nhận

Nội dung:

- Tiêu đề “Đã thêm sản phẩm vào giỏ hàng”.
- Ảnh đúng màu, tên, màu, size, số lượng thực sự vừa thêm và đơn giá của dòng vừa thêm.
- Tổng số đơn vị trong giỏ và tạm tính; phân biệt với số mẫu/biến thể.
- Không chèn thông báo/banner “giỏ chưa giữ hàng” hoặc cảnh báo kho/giá thay thế trong popup; backend vẫn kiểm tra tồn theo nghiệp vụ hiện có.
- “Sản phẩm gợi ý cho bạn”, ưu tiên ngữ cảnh món vừa thêm nhưng loại mọi sản phẩm hiện trong giỏ.
- “Xem giỏ hàng” tới /cart; “Tiếp tục mua sắm” đóng popup.

Hành vi:

- Không tự đóng theo timer. Dấu X, Escape và backdrop đóng popup; giữ trang nền và lựa chọn.
- Focus vào dialog khi mở, trap focus, phục hồi focus cho nút gốc khi đóng; body không cuộn khi mở; nền inert khi cần.
- Desktop tối đa 4 thẻ mỗi lượt; mobile cuộn ngang và footer CTA dễ tiếp cận. Nội dung dài được cuộn bên trong dialog.
- Tránh phát toast và ảnh bay cùng lúc với popup; giữ badge cập nhật. Dùng một phản hồi thành công chính.
- Không mount khối gợi ý khi popup đóng. Response cũ về sau khi đóng/đổi giỏ không được mở lại hoặc ghi đè state mới.
- Nếu gợi ý rỗng/lỗi: ẩn vùng gợi ý hoặc thông báo ngắn; phần xác nhận và CTA vẫn dùng được.
- Thẻ trong popup chỉ xem chi tiết; đóng popup trước khi điều hướng. Không quick-add trong popup.

### 3.4 Trang /cart

Thứ tự:

1. Banner cảnh báo lừa đảo giao hàng theo mục 3.5.
2. Tiêu đề Giỏ hàng và tổng số đơn vị.
3. Danh sách dòng hàng + tóm tắt đơn. Desktop hai cột, mobile một cột.
4. Đã xem gần đây.
5. Sản phẩm gợi ý theo giỏ hàng.
6. Sản phẩm bán chạy.
7. Nút Tiếp tục mua sắm tới /products.

Không thêm “Hoàn thiện phong cách”, “Phụ kiện gợi ý” hoặc một hàng tương đương thay thế. Các section thiếu dữ liệu được ẩn theo quy tắc riêng, không làm đổi thứ tự tương đối của các section còn lại.

Quy tắc:

- Giữ tăng/giảm/xóa, giới hạn 10, giá/tạm tính và xác thực backend. Guest hiển thị màu/size, tạm tính tham khảo và CTA đăng nhập; không cho guest bỏ qua xác thực checkout.
- Giỏ rỗng: không có CTA thanh toán hoạt động, ẩn gợi ý theo giỏ; vẫn có thể hiện bán chạy và đã xem nếu có dữ liệu.
- Dòng unavailable: thông tin đúng nguyên nhân nếu biết, cho xóa/chỉnh khi có thể; không quy mọi inactive thành “vượt tồn”.
- Khi đang sửa/xóa hoặc giỏ có dòng không hợp lệ, không cho bắt đầu checkout từ dữ liệu đang chuyển tiếp.
- Thêm từ hàng sản phẩm ở /cart cập nhật ngay danh sách, tổng và badge. Không dựa vào remount trang: CartPage phải nhận thay đổi giỏ từ state chung.
- Mỗi lần mutation tạo phiên bản state mới; phản hồi GET cũ không được ghi đè kết quả mutation mới.
- Không mở lại drawer. Kiểm tra các nơi tham chiếu trước khi bỏ component/CSS không còn dùng.

### 3.5 Banner cảnh báo lừa đảo giao hàng — nội dung và cách dựng đã chốt

Nguồn tham chiếu là ảnh banner người dùng gửi trong cuộc trao đổi cập nhật kế hoạch ngày 04/11/2026. Agent cần dùng đặc tả chữ dưới đây ngay cả khi không còn thấy ảnh trong context; không thay bằng nội dung cảnh báo tự soạn.

Nguyên văn hiển thị:

```text
CẢNH BÁO
LỪA ĐẢO GIAO HÀNG
TUYỆT ĐỐI KHÔNG chuyển khoản vào tài khoản lạ hoặc tài khoản
cá nhân. Chỉ thanh toán tiền mặt khi trực tiếp nhận hàng.
```

- “CẢNH BÁO”: chữ đỏ, đậm, nổi bật nhất.
- “LỪA ĐẢO GIAO HÀNG”: chữ đen, đậm, nhỏ hơn tiêu đề đỏ.
- Đoạn bên dưới giữ đúng câu chữ, “TUYỆT ĐỐI KHÔNG” đậm; xuống dòng linh hoạt theo chiều rộng, không bắt buộc cắt ở từ “khoản” trên mọi thiết bị.
- Nền trắng, viền đỏ hình chữ nhật, icon tam giác cảnh báo bo góc có dấu chấm than màu đỏ bên trái; có thể dựng thêm các nét nhấn nhỏ như ảnh bằng SVG.
- Desktop: icon bên trái, toàn bộ chữ bên phải, căn giữa theo chiều dọc. Sau khi bỏ nút ở bên phải, cân lại khoảng trống; không để một cột CTA rỗng hoặc giữ vùng bấm vô hình.
- Mobile: co icon/khoảng cách/cỡ chữ hợp lý hoặc xếp dọc khi cần; giữ đầy đủ nội dung, không cắt chữ/ellipsis và không tràn trang.
- Không hiển thị chữ “Xem thêm”, dấu “>”, nút đỏ, đường dẫn chi tiết, tooltip hoặc CTA thay thế. Banner không phải vùng bấm.
- Triển khai bằng HTML text + CSS cho khung, typography, khoảng cách và responsive; icon dùng inline SVG hoặc SVG asset có sẵn phù hợp. Không cần PNG/JPG, image generation hoặc chụp/crop ảnh tham chiếu.
- Dùng font hiện có phù hợp nhất; mục tiêu bám bố cục, màu và thứ bậc chữ của ảnh, giữ khả năng đọc/select text. Không tải font/dependency ngoài chỉ để sao giống ảnh.
- Dùng section/aside có accessible label phù hợp; icon trang trí aria-hidden. Đây là nội dung tĩnh, không dùng role=alert gây đọc lại mỗi lần giỏ cập nhật.
- Không tự bổ sung số điện thoại, đơn vị vận chuyển, mã OTP, logo UNIQLO hoặc các câu khác không có trong ảnh.
- Nội dung banner chỉ là thay đổi UI theo yêu cầu; không dùng câu về tiền mặt để tắt hoặc sửa luồng COD/ZaloPay hiện tại. Kiểm tra giá/tồn và lỗi nghiệp vụ vẫn hoạt động, chỉ bỏ thông báo tĩnh “giỏ chưa giữ hàng”.

## 4. Điều phối giỏ hàng dùng chung

### 4.1 Hướng tổ chức

Tạo hook/service điều phối và state giỏ dùng chung cho storefront, có provider ổn định theo vòng đời storefront nếu phù hợp cây route hiện tại. Tránh đặt mỗi provider độc lập trong từng ProductCard hoặc mỗi StoreLayout rồi kỳ vọng state tồn tại qua điều hướng.

Trách nhiệm:

- add/update/remove/load cho cả tài khoản và guest; xử lý thay đổi identity khi login/logout.
- Cung cấp snapshot giỏ, tổng đơn vị, subtotal, trạng thái pending/error và revision.
- Cung cấp kết quả thêm có productId/variantId, mô tả biến thể, quantityAdded thực tế và cart sau mutation.
- Điều phối dialog chọn biến thể và popup xác nhận tại một nơi, hoặc qua controller chung; không nhân modal cho từng card.
- Tái sử dụng onCartChanged/storage để tương thích các luồng cũ và tab khác, nhưng không phát event lặp gây nhiều GET.
- Không tự retry mutation khi timeout không rõ kết quả; reload giỏ và cho khách xác nhận thao tác tiếp.

Giữ backend cart DTO/API hiện có nếu đã đáp ứng. Không xây framework state tổng quát hoặc thêm thư viện chỉ để xử lý task này.

### 4.2 GuestCart v3 và chuyển đổi v2

Đề xuất v3 thêm productId, productSlug, color, size, sku khi có; giữ variantId làm khóa và metadata giá/ảnh tham khảo.

- Reader phải nhận cả v2 và v3; không làm giỏ cũ thành rỗng chỉ vì đổi version.
- V2 được chuyển sang đối tượng chuẩn với metadata thiếu là null. Merge vẫn gửi variantId/quantity/addedAt như contract hiện tại.
- Khi cần ngữ cảnh gợi ý hoặc thông tin biến thể của v2, backend có thể resolve tập variantId qua Catalog read port; không gọi một request mỗi variant.
- addGuestCartItem trả tăng thực tế hoặc kết quả đạt giới hạn. Đang có 10 thì không báo “vừa thêm 1”. Đang có 9 và yêu cầu 2: có thể giới hạn còn 1 nhưng phải nói rõ lượng đã thêm.
- Xử lý localStorage hỏng/không ghi được: thông báo chưa lưu được giỏ, không phát thành công giả.
- Đăng nhập kế thừa merge max hiện tại; hiển thị skippedItems và làm mới snapshot. Không tự đổi sang phép cộng.

## 5. Recommendation theo popup và giỏ

### 5.1 Nguyên tắc giữ nguyên

- Guest: trending/fallback là nguồn nền, kết hợp phiên + giỏ cho cả ADD_TO_CART và CART. Không yêu cầu đăng nhập để xem các gợi ý này. Bestseller là hàng riêng theo số bán; lịch sử xem vẫn dùng local cho Guest.
- Giữ công thức năm tín hiệu, tầng cache/batch và luật lọc đã mua hiện tại.
- HOME và PDP cũ phải giữ contract và hành vi xếp hạng hiện hữu khi không dùng ngữ cảnh giỏ.
- Không sửa toàn cục OnlineRanking để ép ra kết quả đẹp tại vị trí mới.
- Không xây association rules, collaborative filtering hoặc outfit engine trong task.
- Không ghi ADD_TO_CART/VIEW giả để làm tín hiệu ngữ cảnh.
- Giữ ownership/read ports: Recommendation không inject repository Cart/Catalog/Inventory/Order trực tiếp. Nếu cần đọc giỏ, định nghĩa read port, owner Cart implement.

### 5.2 Contract đề xuất cho vị trí mới

Bổ sung endpoint riêng, ví dụ POST /v1/recommendations/cart; tên cuối cùng có thể điều chỉnh theo conventions nhưng phải ghi API docs và kiểm thử contract.

Request ý nghĩa:

- placement: ADD_TO_CART hoặc CART, whitelist server.
- anchorVariantId: chỉ dùng cho popup, là biến thể vừa thêm và phải thuộc giỏ/ngữ cảnh hợp lệ.
- guestVariantIds: tập ID có giới hạn, chỉ áp dụng cho guest; resolve metadata bằng dữ liệu server.
- limit: mặc định 8, min 1/max 20; UI popup yêu cầu 4. Không đổi ràng buộc k của endpoint cũ.

Danh tính:

- Đã đăng nhập: user lấy từ JWT; backend đọc giỏ của user đó. Không nhận userId từ client, không dùng guestVariantIds để thay giỏ tài khoản.
- Guest: dùng tập variantId do trình duyệt gửi để làm ngữ cảnh public catalog; không cung cấp API đọc lịch sử/giỏ của người khác theo sessionId tùy ý.
- Giới hạn tổng 100 variantId duy nhất/request và tổng tối đa 40 ứng viên ngữ cảnh/request cho bản đầu; validate UUID/payload. Giỏ lớn hơn cần chọn context có quy tắc ổn định, không truy vấn không giới hạn.
- Request async phải mang khóa frontend gồm identity, cart fingerprint, anchor và placement. Thêm lại cùng món vẫn có thể refresh popup theo lần mutation, kể cả fingerprint không đổi.

Response tái sử dụng cấu trúc provenance/telemetry hiện có, trả thêm dữ liệu thẻ theo lô hoặc qua read endpoint catalog theo lô. Không để mỗi hàng gọi 8–20 detail request.

### 5.3 Chính sách lựa chọn đề xuất

1. Resolve tập sản phẩm từ variantId; gộp cùng productId. Số lượng mua không nhân trọng số ngữ cảnh trong bản đầu.
2. Lấy pool cá nhân/trending như engine hiện tại.
3. Bổ sung tối đa tổng 40 ứng viên liên quan các context category/brand; phân bổ lượt lấy công bằng giữa context, gộp trùng, không phải 40 cho mỗi dòng giỏ.
4. Tạo ngữ cảnh chỉ trong bộ nhớ để rerank. Dùng lại cơ chế similarity/sessionMultiplier; một sản phẩm trong giỏ chỉ đóng góp một ngữ cảnh ADD_TO_CART hiệu lực, không cộng lặp với event ADD_TO_CART của chính nó đang có trong session. Các event khác giữ cách xử lý hiện tại.
5. Với popup, đặt anchor ở đầu tập context và ưu tiên ứng viên liên quan anchor tại các slot ngữ cảnh; với CART, dùng hợp của các context sản phẩm.
6. Đối với vị trí mới, đề xuất tiếp tục slot 1 ngữ cảnh : 2 nguồn gốc như PDP, nhưng predicate ngữ cảnh xét tập sản phẩm trong giỏ. Hết một nguồn thì dùng nguồn còn lại, không tạo bản sao.
7. Áp dụng active/tồn/đã mua và loại toàn bộ productId trong giỏ trước khi chọn top N. Kiểm tra active danh mục/thương hiệu theo khả năng read port thực tế.
8. Áp dụng diversity trên prefix chung, không reset giữa hai nguồn.
9. Thiếu pool liên quan: trả số lượng thực có hoặc fallback đủ điều kiện. Không gắn nhãn “mua kèm” hay “phối đồ”.

Đây là chính sách serving mới cho hai placement mới; không thay điểm nền hoặc pool cache của HOME/PDP. Viết kiểm thử deterministic để người review đọc được cách chọn, không chỉ kiểm tra response có dữ liệu.

### 5.4 Khi giỏ thay đổi

- Thêm/xóa đổi tập productId: làm mới gợi ý theo giỏ và bán chạy, loại response cũ.
- Chỉ đổi quantity: giữ danh sách ổn định khi tập sản phẩm không đổi; vẫn cập nhật tổng và trạng thái tồn.
- Xóa một món: món đó không còn là context cưỡng bức, nhưng hành vi xem/thêm trước đó vẫn có thể ảnh hưởng session ranking. Không tuyên bố xóa giỏ là xóa lịch sử sở thích.
- Lỗi recommendation không rollback cart mutation và không chặn checkout.

## 6. Bán chạy

Phạm vi bản đầu: kế thừa totalSold và semantics sort=popular; không coi trending là sales ranking.

- Ưu tiên totalSold > 0, giảm dần; thêm tie-break ổn định theo productId.
- Lọc public/active và có tồn khả dụng, loại productId trong giỏ.
- Loại sản phẩm đã hiển thị trong hàng gợi ý theo giỏ để hai hàng không lặp; danh sách loại trừ phải được áp dụng trước lấy top N và có giới hạn payload.
- Có thể tạo read endpoint phục vụ hàng bán chạy riêng để lọc tồn, loại trừ và trả thẻ theo lô; không chỉ lấy 8 món popular rồi lọc frontend còn 1 món.
- Nếu gợi ý theo giỏ lỗi, bán chạy vẫn tải độc lập với danh sách loại trừ là giỏ. Nếu hàng gợi ý về sau, reconcile để không lặp và tránh nhấp nháy không cần thiết.
- Nếu không có dữ liệu số bán dương, ẩn “Sản phẩm bán chạy”; có thể dùng hàng dự phòng mang tên đúng nghĩa “Khám phá sản phẩm”, không gọi dữ liệu 0 sales là bán chạy.
- Ghi rõ totalSold hiện có thể là số liệu catalog/seed phục vụ demo. Tính doanh số thuần từ đơn website, hủy/hoàn và cập nhật idempotent là task riêng, cần duyệt riêng trước khi mở phạm vi.

## 7. Đã xem gần đây

### 7.1 Dữ liệu và thứ tự

- Mỗi lần PDP tải thành công, upsert productId/viewedAt vào lịch sử cục bộ, mới nhất trước, không trùng; không chờ request analytics thành công.
- Local tối đa 20 món/30 ngày. Chỉ lưu ID và thời điểm là đủ; tên/ảnh/giá lấy lại từ Catalog hiện tại.
- Việc render card, prefetch, popup hoặc backend đọc lịch sử không tạo VIEW_PRODUCT.
- Giữ dedup 5 phút trong BehaviorEventService, không sửa để phục vụ UI; local upsert xử lý thứ tự A → B → A chính xác trên trình duyệt hiện tại.

### 7.2 Tài khoản và guest

- Guest dùng localStorage riêng cho guest. Không lấy lịch sử account trước đó để hiện sau logout.
- Account dùng cache local có namespace theo userId + lịch sử server của chính JWT hiện tại. Dữ liệu không được lẫn giữa hai tài khoản trên cùng máy.
- Khi login, có thể chuyển danh sách guest hiện tại sang cache local của account rồi xóa danh sách guest đã chuyển. Không phát lại các lượt xem để ép persist. Kế thừa guest-event merge hiện hữu nếu auth flow đã thực hiện; kiểm tra source trước, không giả định cart merge đồng nghĩa behavior merge.
- Logout/đổi account: hủy request cũ, xóa dữ liệu account khỏi state hiển thị ngay. Không copy lịch sử account ra guest.
- API đề xuất GET /v1/users/me/recently-viewed?limit=20, yêu cầu xác thực; backend lấy userId từ JWT.
- Query server lọc VIEW_PRODUCT trước, group theo productId lấy MAX(createdAt), sắp DESC và tie-break ổn định. Bổ sung reader chuyên dụng; không dùng findRecentByUser(limit) trên tất cả event rồi lọc ở Java.
- Nếu sản phẩm không còn public, bỏ qua và bổ sung các món hợp lệ tiếp theo trong giới hạn truy vấn; không trả sản phẩm inactive qua endpoint lịch sử.
- Hợp nhất local/server theo productId và thời điểm mới hơn; local xử lý các lượt lặp bị dedup trong 5 phút. Timestamp server là chuẩn cho dữ liệu server; validate timestamp local, không nhận local timestamp để ghi đè DB.
- Trên thiết bị khác, thứ tự server phản ánh các event thực sự được lưu, có thể lệch do dedup; ghi rõ giới hạn, không cam kết đồng bộ thời điểm xem tuyệt đối.
- Không cần bảng mới. Cân nhắc partial index phù hợp query nếu EXPLAIN/dữ liệu cho thấy cần; index đi trong migration mới.

### 7.3 Giao diện

- Hiển thị tối đa 8 món theo thứ tự xem, không rank bằng recommendation.
- PDP loại sản phẩm đang mở nếu tái sử dụng section ở đó; phạm vi bắt buộc bản này là /cart.
- Trang giỏ không bắt buộc loại món trong giỏ hoặc trùng hàng recommendation: đây là lịch sử, không phải tập gợi ý mới. Giữ thứ tự thời gian.
- Sản phẩm hết hàng có thể hiển thị nếu biết tồn bằng dữ liệu server và có nhãn; không cho quick-add sai trạng thái. Sản phẩm ngừng bán bị ẩn.
- Thẻ lịch sử chỉ xem chi tiết ở bản đầu, không quick-add. Rỗng/lỗi thì ẩn section, không ảnh hưởng giỏ.

## 8. Telemetry và phân biệt nguồn

- Giữ pipeline signed impression/click, eligibility Customer-only và điều kiện ảnh đã tải/hiển thị >=50% trong 1 giây.
- Mở rộng placement thành HOME, PDP, ADD_TO_CART, CART, CART_BESTSELLER; tăng chiều dài cột lên ít nhất VARCHAR(32) và cập nhật CHECK constraint bằng migration mới.
- Cho hàng bán chạy, thêm provenance/poolSource BESTSELLER và itemOrigin phù hợp như SALES_RANKING nếu tracking vào cùng pipeline; cập nhật whitelist DB/DTO/token validation/metrics/UI đồng bộ. Không gán sales ranking là PERSONALIZED hoặc TRENDING để vừa schema.
- Nếu cấu trúc recommendation result cũ không phù hợp sales ranking, tạo adapter presentation cho sales; không nới union source cũ rồi bỏ sót mọi consumer.
- Recent views là lịch sử, chưa đưa vào chỉ số CTR recommendation ở bản đầu.
- Server ký token sau khi chốt danh sách cuối cùng và vị trí. Frontend không tự sửa placement/position/token.
- Popup đóng thì unmount tracking; các card phía sau overlay không được tính impression khi bị che. Hook hiện dùng IntersectionObserver nên cần thêm cơ chế suspend tracking các section nền trong thời gian modal mở.
- Card ngoài vùng nhìn của hàng cuộn ngang không được tính impression. Kiểm tra thực tế với overflow container, không suy từ mount component.
- Bổ sung lọc/nhãn placement/pool mới trên AdminRecommendationsPage và API metrics.
- ADD_TO_CART chỉ ghi đúng một lần sau mutation thành công, source phù hợp vị trí. Nếu thêm source mới như cart-recommendation/cart-bestseller, cập nhật cả frontend EventSource và whitelist BehaviorEventService; vẫn giới hạn metadata keys như hiện tại.
- Không mở tracking cho Guest/Admin hoặc ghi synthetic behavior để tăng chỉ số demo.

## 9. Bản đồ thay đổi dự kiến

Tên file mới dưới đây là gợi ý; agent được chọn tên phù hợp conventions.

| Vùng | File hiện có cần đọc/chỉnh | Thành phần mới dự kiến |
|---|---|---|
| Điều phối storefront | App.tsx, StoreLayout.tsx, cartFeedback.ts, commerce.ts | CartProvider/useCartActions hoặc controller tương đương |
| Chọn biến thể | ProductDetailPage.tsx, ProductCard.tsx, catalog types/API | VariantSelector dùng chung, ProductVariantDialog |
| Popup | StoreLayout.tsx, CartDrawer.tsx, CSS liên quan | AddToCartDialog |
| Guest | utils/guestCart.ts, types/commerce.ts, LoginPage.tsx | migrateGuestCart, kết quả thêm thực tế |
| Trang giỏ | pages/CartPage.tsx | DeliveryScamWarningBanner bằng HTML/CSS + SVG theo mục 3.5, hàng sản phẩm dùng chung |
| Gợi ý frontend | api/recommendation.ts, useRecommendations.ts, RecommendationSection.tsx | request theo cart/placement, compact card mode |
| Gợi ý backend | RecommendationController/ServingService, EventCatalogReader | CartRecommendationService/DTO, Cart read port |
| Dữ liệu card | CatalogController/QueryService, ProductResponse | Batch product-card read bounded, tránh N detail HTTP |
| Bán chạy | Catalog sort hiện có, InventoryAvailabilityReader | Sales-ranked read/adapter có lọc và loại trừ |
| Lịch sử | PDP, UserBehaviorReader/PersistenceService/Repository | recentlyViewed util/hook/section, authenticated endpoint |
| Telemetry | Presentation/Token/Ingestion/MetricsService, metrics UI/types, useRecommendationTelemetry | placement/pool mới và migration tương thích |
| Tài liệu | docs/api, requirements, current-system, testing, progress | mô tả contract và bằng chứng nghiệm thu mới |

Không inject repository của module khác vào Recommendation; dùng read ports và owner adapter. Không refactor Auth↔User hoặc toàn bộ Catalog ngoài phần cần thiết.

## 10. Trình tự triển khai và điểm kiểm tra

### Bước 0 — Xác lập baseline

- Đọc AGENTS.md và tài liệu liên quan, git status/branch/diff. Giữ thay đổi người dùng; làm feature branch theo quy trình repo.
- Kiểm tra runtime/tooling hiện có; không tự seed/reset database hay ghi đè .env.
- Chạy baseline phù hợp; ghi riêng lỗi có sẵn, dependency thiếu và test skip. Không lấy số pass trong README làm bằng chứng mới.
- Kiểm tra route/provider lifecycle, mọi nơi gọi cartApi/addGuestCartItem, schema migration và consumer telemetry.

### Bước 1 — Giỏ dùng chung và dữ liệu biến thể

- Xây state/mutation dùng chung, migration GuestCart v2→v3, quantityAdded và xử lý giới hạn.
- Dùng response mutation cập nhật badge/tổng/danh sách; xử lý request cũ và account switch.
- Giữ API cart, merge max và kiểm tra tồn hiện tại.
- Gate: account/guest thêm/sửa/xóa đúng, v2 không mất dữ liệu, thêm thất bại không phát feedback/event.

### Bước 2 — Chọn biến thể và popup

- Áp dụng quy tắc đồng bộ giao diện tại mục 3.0 cho bộ chọn, popup và CTA; dùng token/components hiện có.
- Tách bộ chọn dùng chung, sửa quick-add, thêm quantity PDP.
- Làm dialog xác nhận có thông tin biến thể và hai CTA; nối vào điều phối chung.
- Đổi header đi /cart, loại xung đột toast/flight/drawer.
- Gate: kiểm thử bàn phím/mobile, không modal chồng, xác nhận không phụ thuộc recommendation.

### Bước 3 — Backend recommendation và dữ liệu card

- Thêm contract theo giỏ, read port, batch card read, bounded context/candidate policy.
- Thêm loại toàn bộ sản phẩm trong giỏ trước top N; giữ HOME/PDP legacy.
- Gate: deterministic ranking/filter/fallback/identity/bounds tests; không N+1 HTTP.

### Bước 4 — Bán chạy và telemetry mới

- Làm sales-ranked query/adapter từ totalSold, nguồn dữ liệu và empty fallback đúng nhãn.
- Thêm migration mới cho telemetry, cập nhật token/metrics/admin filters/types.
- Gate: migration trên DB test PostgreSQL, dữ liệu HOME/PDP cũ vẫn đọc được, source/placement mới không bị constraint/validation từ chối.

### Bước 5 — Trang giỏ và các section

- Thêm banner cảnh báo giao hàng đúng nguyên văn, không “Xem thêm”, bằng HTML/CSS + SVG; không thêm thông báo giỏ chưa giữ hàng.
- Dựng layout theo thứ tự banner → giỏ/tạm tính → đã xem gần đây → gợi ý theo giỏ → bán chạy → CTA cuối trang. Bước này đặt vị trí section lịch sử; nối dữ liệu tại Bước 6.
- Chặn checkout khi empty/unavailable/pending, giữ luồng login và phản hồi merge.
- Thêm từ trang giỏ làm mới snapshot và loại món vừa thêm khỏi recommendations.
- Gate: thao tác cart không bị section lỗi/lâu chặn; background tracking bị suspend khi modal mở.

### Bước 6 — Đã xem gần đây

- Thêm local history có namespace/TTL, query server chuyên dụng và hydrate card theo lô.
- Hợp nhất local/server, xử lý repeat view dedup, login/logout/account switch.
- Gate: đúng thứ tự A→B→A, không tăng event do render lịch sử, không lẫn account.

### Bước 7 — Hồi quy, browser và bàn giao

- Chạy các bộ kiểm tra ở mục 11; sửa lỗi trong phạm vi.
- Smoke desktop/mobile và chụp ảnh bằng chứng với dữ liệu kiểm thử không nhạy cảm.
- Cập nhật docs/API/schema nếu có thay đổi; báo đúng source dữ liệu sales và giới hạn đồng bộ lịch sử.
- Bàn giao diff/file list, kết quả test mới, ảnh và các hạn chế còn lại. Không tự merge/publish/deploy.

## 11. Tiêu chí nghiệm thu và kiểm thử

Ưu tiên test hành vi nghiệp vụ và rủi ro state/identity/concurrency. Không viết test chỉ khẳng định class CSS hay chi tiết implementation có thể thay đổi.

### 11.1 Frontend và trải nghiệm

| Mã | Kịch bản | Kết quả bắt buộc |
|---|---|---|
| F01 | PDP thiếu size/màu | Không thêm sai biến thể, hướng dẫn rõ |
| F02 | Card có nhiều biến thể | Mở chọn, không tự lấy variant đầu |
| F03 | Chọn Trắng/M, số lượng 2 | Giỏ/popup đúng ảnh, màu, size và lượng thực thêm |
| F04 | Thêm lại cùng variant và khác variant | Cộng cùng dòng; khác màu/size thành dòng riêng |
| F05 | Bấm nhanh nhiều lần | Một mutation đang chạy; không event hoặc modal lặp |
| F06 | Guest ở mức 9/10 rồi thêm | Phản hồi đúng tăng thực tế/đạt giới hạn |
| F07 | Mutation lỗi hoặc storage không ghi được | Không báo thành công, không ADD_TO_CART |
| F08 | Recommendation chậm/lỗi/rỗng | Popup xác nhận và hai CTA vẫn hoạt động |
| F09 | Đóng popup, request cũ mới trả | Không tự mở lại/ghi đè lần thêm sau |
| F10 | Escape/Tab/Shift+Tab/backdrop | Focus và scroll đúng, không chồng dialog |
| F11 | Thêm hàng khi đang ở /cart | Dòng hàng, tổng và badge cập nhật cùng snapshot |
| F12 | V2 localStorage trước nâng cấp | Giỏ cũ còn nguyên, vẫn merge được |
| F13 | Login merge có skippedItems | Giữ quy tắc max, thông báo món bị bỏ qua |
| F14 | Giỏ rỗng hoặc unavailable/đang mutate | Không checkout từ trạng thái sai |
| F15 | Đổi account/logout khi request đang bay | Không lộ giỏ/lịch sử account trước |
| F16 | Mobile 360/390px và desktop | Không tràn ngang toàn trang, CTA dùng được |
| F17 | Banner cảnh báo giao hàng | Đúng nguyên văn mục 3.5, viền/icon đỏ/nền trắng, HTML text đọc được, không ảnh raster hoặc CTA “Xem thêm” |
| F18 | Popup và trang giỏ sau nâng cấp | Không hiển thị banner/dòng “giỏ chưa giữ hàng”; kiểm tra tồn backend và lỗi thực tế vẫn giữ nguyên |
| F19 | Trang giỏ đủ dữ liệu | Thứ tự đúng banner → giỏ/tạm tính → đã xem → gợi ý theo giỏ → bán chạy → tiếp tục mua sắm; không có hoàn thiện phong cách/hàng thay thế |
| F20 | Guest có giỏ nhưng không có tài khoản | Popup và hàng gợi ý theo giỏ vẫn lấy trending/fallback + context; bán chạy và lịch sử local hoạt động |
| F21 | Đối chiếu popup, giỏ và các hàng sản phẩm với storefront | Dùng chung theme/font/màu nền/nút/viền/card và spacing theo mục 3.0; chỉ banner được áp dụng ngoại lệ đỏ/trắng; không đổi global theme |

### 11.2 Recommendation và bán chạy

- Với cùng user/session, thay tập món trong giỏ có thể thay context selection trong fixture kiểm soát; không chỉ đổi tiêu đề section.
- Không kết quả nào thuộc productId trong giỏ, kể cả khác variant của cùng sản phẩm.
- Gộp context trùng; không nhân trọng số theo quantity hoặc cộng lặp ADD_TO_CART context/session.
- Nhiều món ở nhiều danh mục: augmentation có tổng giới hạn và không chỉ phục vụ món đầu tiên.
- Lọc inactive/hết tồn/đã mua theo policy hiện có; fallback không tái đưa món đã loại vào.
- Giữ equality/determinism HOME không-context và policy PDP cũ trong fixture hồi quy.
- Xóa món bỏ context cưỡng bức; event phiên lịch sử vẫn được xử lý như thiết kế.
- Bestseller đúng totalSold giảm dần và tie-break, không trùng hàng gợi ý theo giỏ, không giả sales khi tất cả =0.
- Guest payload bị giới hạn/validate; account không đọc cart/user theo ID client tùy ý.
- Guest có trending pool: giữ nguồn nền này và context giỏ ảnh hưởng selection trong fixture; thiếu trending thì dùng catalog fallback hợp lệ. Không ẩn section chỉ vì Guest, không gọi trending là bán chạy.
- Số request hydrate card được giới hạn theo lô, không tỷ lệ một request trên mỗi sản phẩm.

### 11.3 Lịch sử và telemetry

- A→B→A cho A đứng đầu trên browser hiện tại; tối đa 20 local, lọc quá 30 ngày, không trùng.
- Server lọc VIEW trước group/limit; số lượng lớn event CART/WISHLIST không đẩy mất lịch sử xem hợp lệ.
- Inactive bỏ qua; lỗi hydrate một card không làm mất cả section.
- Không tạo VIEW từ render card; không replay event khi merge local history.
- Không truy cập lịch sử user khác; account cache không hiện cho guest/account khác.
- Telemetry mới có signed placement/pool đúng và reporting filter tương ứng.
- Card chưa nhìn thấy, popup đóng, card nền bị che, ảnh chưa tải không được tính impression.
- Không gửi telemetry recommendation cho Guest/Admin; không đưa lịch sử xem vào CTR recommendation.

### 11.4 Hồi quy tồn kho và checkout

- Kế thừa test PostgreSQL hiện có cho reservation concurrency và rollback nhiều món.
- Bổ sung/điều chỉnh fixture 1 variant còn 1, hai checkout đồng thời: tối đa một đơn giữ hàng thành công, người còn lại nhận lỗi thiếu tồn hoặc lỗi tranh khóa có kiểm soát; không tồn âm.
- Nếu test fixture đang không tranh khóa tới timeout, kỳ vọng cụ thể 1 thành công/1 INSUFFICIENT_STOCK. Không coi mọi exception là kết quả đạt.
- Thất bại trước commit không xóa giỏ/giữ kho dở. Thêm giỏ không làm reservedQuantity tăng.
- Không đổi quy tắc reserve/release/consume/expiration để phục vụ popup.
- Trong phạm vi task này không cần test gateway ZaloPay thật. Nếu chủ động mở rộng tới payment sandbox/browser, đọc docs/testing/payment-sandbox-fixtures.md trước và tuân thủ fixture local, không ghi dữ liệu thẻ vào log/ảnh/source.

### 11.5 Lệnh kiểm tra và bằng chứng

Chạy từ thư mục tương ứng, ghi exit code và test skip thực tế:

```powershell
# frontend
npm run test
npm run lint
npm run build

# backend
.\mvnw.cmd test
```

Trong khi phát triển chạy targeted tests theo phần thay đổi trước; khi tích hợp chạy bộ hồi quy đầy đủ phù hợp khả năng môi trường. PostgreSQL/Redis Testcontainers cần Docker; không thay chúng bằng H2 rồi tuyên bố đã chứng minh khóa cạnh tranh trên PostgreSQL. Có blocker hạ tầng thì ghi rõ test chưa chạy, không tự reset DB dev để vượt gate.

Bằng chứng browser tối thiểu: PDP thêm đúng biến thể → popup; card → chọn size → popup; /cart đầy đủ section; guest → login → merge; cart update từ recommendation; mobile; empty/error; history repeat view; telemetry overlay/scroll. Ưu tiên browser automation sẵn có trong repo nếu phù hợp, không bắt buộc thêm dependency mới.

## 12. Ngoài phạm vi và điều kiện hoàn thành

Ngoài phạm vi:

- Thuật toán mua cùng, outfit/style engine, ảnh phong cách từ review. Chốt bỏ hẳn section “Hoàn thiện phong cách”, kể cả bản phụ kiện chọn sẵn hoặc rule-based và mọi section thay thế tương đương.
- Đổi công thức năm trọng số, thay hệ thống cache hoặc viết mô hình ML.
- Giữ kho khi thêm giỏ, flash-sale queue, thanh toán mới hoặc sửa business order states.
- Bộ đếm sales mới theo đơn/hoàn hàng hoặc lịch sử xem đồng bộ chính xác tuyệt đối mọi thiết bị.
- Refactor toàn bộ Auth/Catalog, đổi design system hoặc tạo ảnh marketing.
- Seed/reset dữ liệu, push/merge/deploy khi chưa có yêu cầu tương ứng.

Hoàn thành khi:

1. Các luồng và tiêu chí trong phạm vi được đáp ứng, có bằng chứng source/test/browser phù hợp.
2. Giỏ cũ không mất, đúng màu/size, không phản hồi thành công giả, không lẫn identity.
3. Gợi ý theo giỏ dùng ngữ cảnh thật, không còn món đã trong giỏ; sales và history đúng semantics.
4. HOME/PDP, checkout và kiểm soát tồn không bị hồi quy.
5. Telemetry mới đồng bộ từ schema tới admin UI; không tăng impression giả do overlay.
6. Có báo cáo cuối nêu file thay đổi, API/migration, cách chạy, kết quả mới, test chưa chạy và giới hạn còn lại.
7. Banner cảnh báo giao hàng đúng mục 3.5, không CTA “Xem thêm”, không thông báo tĩnh giỏ chưa giữ hàng; thứ tự trang đúng mục 3.4 và không có “Hoàn thiện phong cách”. Guest vẫn kế thừa trending để gợi ý theo giỏ.
8. Toàn bộ giao diện mới đồng bộ HCL Fashion theo mục 3.0, có bằng chứng đối chiếu desktop/mobile; không sao theme UNIQLO hoặc thay đổi theme chung ngoài phạm vi.

## 13. Nội dung bàn giao để giao agent

Sau khi chủ dự án duyệt, có thể dùng yêu cầu sau:

> Triển khai theo D:\Docs thực tập\2026-11-04-cart-recommendation-upgrade.md và các điều chỉnh đã được chủ dự án chốt. Bắt đầu bằng kiểm tra source/AGENTS/Git hiện tại, giữ thay đổi người dùng. Thực hiện theo thứ tự phụ thuộc và tiêu chí nghiệm thu, giữ nghiệp vụ giỏ/checkout/recommendation cũ ngoài phạm vi. Không seed/reset DB hoặc tự merge/deploy. Chủ động hoàn thành triển khai, kiểm thử và tài liệu trong phạm vi đã duyệt; báo rõ mọi giới hạn kiểm chứng và không coi test lịch sử là kết quả mới.
