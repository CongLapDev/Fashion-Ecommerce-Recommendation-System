# Nghiệm thu UX Catalog — một trang tạo sản phẩm và ảnh theo màu

Worktree `feature/admin-catalog-refactor`, sau HEAD `aea8ea4`. Bao gồm form SKU trực quan đã làm trước và hai đề xuất được duyệt sau đó. **Đã được người dùng yêu cầu commit/push lên nhánh feature; chưa merge dev.** Không đổi backend implementation/test Java, Entity/DTO/DB/migration hoặc API contract; không sửa/backfill/reupload dữ liệu catalog đang dùng.

## Kết quả

- Create hiển thị đủ Thông tin cơ bản, Hình ảnh, Biến thể, Xuất bản ngay khi mở. Chọn nhiều file, preview, ảnh chính, gán ảnh cho màu và chuẩn bị các SKU ngay trên trang; chưa gọi POST trước nút lưu.
- Lưu bản nháp / Lưu và mở bán: POST DRAFT lấy ID → upload ảnh → thay object URL bằng URL server → lưu SKU → GET đối soát → PUT ACTIVE nếu yêu cầu và đủ điều kiện. Hoàn tất mới sang edit, không còn bắt Lưu và tiếp tục trước khi thấy phần ảnh/SKU.
- SKU gợi ý theo tên rút gọn +6 ký tự ID thật + màu +size; mã tự sửa giữ nguyên. Size chữ/số/Freesize/tùy chỉnh/không phân size; giữ màu/giá sau khi thêm, chặn trùng tổ hợp active/inactive.
- Bổ sung sau duyệt: khối **Màu sắc & ảnh đại diện** tách khỏi form từng SKU. Bấm Thêm màu → chọn trực tiếp thumbnail trong lưới ảnh → đặt tên hoặc chọn gợi ý → Áp dụng màu. Form SKU chỉ chọn thẻ ảnh+tên đã thiết lập rồi chọn size; bỏ dropdown ảnh và bảng12 chấm màu khỏi luồng chính. Color picker/HEX nằm trong Thiết lập màu dự phòng, không bắt buộc nhập HEX khi có ảnh. Có lựa chọn Không phân màu.
- Màu chưa có SKU ghi rõ chưa lưu, có thể đổi tên/ảnh hoặc bỏ; chặn tên trùng không phân biệt hoa/thường/khoảng trắng. Tên/HEX của màu đã gắn SKU giữ nguyên; đổi ảnh áp dụng cho mọi size. Không cho bỏ màu đã có SKU bằng một nút gây mất dữ liệu. Màu đang chuẩn bị tham gia cảnh báo rời trang; ảnh của màu chưa có SKU cũng được bảo vệ khỏi xóa.
- Checkpoint kết quả đã nhận của product/images/variants trong RAM: retry không POST lại product/ảnh/SKU đã xác nhận, dùng PUT khi thay payload đã lưu. SKU mất response được đối soát theo mã + toàn bộ payload trên đúng product trước khi tạo. Lỗi cạnh field/section, dữ liệu chưa lưu giữ tại form và có link mở bản nháp đã tạo.
- Ảnh màu dùng `variant.imageUrl` vốn có. Màu đã dùng có thumbnail/tên và giữ chính xác HEX/ảnh cũ; chọn ảnh chung cho mọi size, gồm inactive. Nếu URL giữa các size không thống nhất, hiện lựa chọn yêu cầu admin gán lại; không tự đoán.
- PDP thumbnail+tên màu; chọn màu đổi ảnh đầu gallery ngay trước khi chọn size. Hỗ trợ ảnh SKU nằm ngoài gallery; ảnh thiếu/hỏng có tên/chấm màu và gallery dự phòng. Chọn size vẫn resolve đúng variantId cho cart/giá.
- Tối ưu chất lượng ảnh sau duyệt: URL legacy `https://salt.tikicdn.com/cache/280x280/ts/product/...` (hoặc resize nhỏ hơn1200px) được thử bằng `/cache/w1200/` cho **cùng asset** trong gallery/popup. Không sửa DB, URL ô chọn màu, Cloudinary hay domain/path khác; không giảm ảnh nguồn vốn lớn hơn1200px. Ảnh lớn lỗi thì thử URL gốc đúng màu trước; chỉ khi URL gốc cũng lỗi mới dùng gallery chung. Ảnh tải được nhưng rộng dưới600px có thông báo và giới hạn kích thước trong popup theo pixel gốc, tránh kéo giãn thumbnail.
- Theo yêu cầu nghiệm thu sau đó, gallery trả về design ban đầu: object-cover, tỷ lệ2:3, lưới full/pair và chữ Phóng to hiện khi hover; bỏ link/badge mới và khoảng trống do contain. Popup vẫn object-contain. Chọn màu chỉ đổi ảnh chính; bấm ảnh mở popup. Popup portal có nhãn dialog, focus trap/khôi phục focus, khóa/khôi phục scroll, Escape, phím trái/phải, nút trước/sau, vừa màn hình và phóng to1:1 bằng pixel nguồn với vùng cuộn trên điện thoại. Không dùng thuật toán upscale để giả tăng chi tiết.
- Xóa ảnh được SKU tham chiếu bị chặn ở giao diện, kể cả SKU inactive. Không có FK/server guard mới.

## Bằng chứng

```powershell
cd frontend
npm run test
npm run lint
npm run build
cd ../backend
.\mvnw.cmd "-Dtest=CatalogBrowserSmokeTest" "-Dcatalog.browserSmoke=true" test
```

- Frontend sau thay đổi cấu hình màu theo ảnh: **173/173 tests,25 files**; sau tối ưu gallery/popup: **178/178 tests,26 files**, lint/build đạt. Bundle chính **523.57kB**, gzip146.89kB; cảnh báo >500kB không bị ẩn bằng cách tăng ngưỡng.
- Tests `catalog-unified-create.test.tsx`: thứ tự DRAFT/assets/SKU/ACTIVE; không publish khi readback thiếu tài nguyên; retry ảnh/SKU/publish không lặp phần đã xác nhận; giữ mã thủ công; thay blob URL bằng URL thật; đối soát SKU mất response; staging không gọi API; revoke previews; gán ảnh chung cho active/inactive và lỗi một phần; chặn xóa ảnh đang dùng.
- `admin-catalog-pages.test.tsx`: form đầy đủ ngay từ đầu, SKU/color/size, manual override, duplicate active/inactive, sticky color/price và các regression edit/list.
- `behavior-tracking-ui.test.tsx`: đổi ảnh trước chọn size, ảnh ngoài gallery, ảnh hỏng quay về gallery, SKU/cart đúng và behavior tracking giữ nguyên.
- Chrome qua HTTP backend thật: **PASS**, thực hiện một lần lưu từ form đã chuẩn bị ảnh +hai size cùng màu → product ACTIVE, URL ảnh chung và SKU theo ID thật; public catalog có sản phẩm; refresh edit giữ dữ liệu; PDP đổi ảnh theo màu với URL legacy ngoài gallery. Giữ kiểm chứng Link/Back dirty guard, reference drawer và mobile390px; không gọi Inventory API, `errors: []`.
- Smoke dùng Spring test server/H2 riêng, ImageStorage/Redis/RabbitMQ/mail là test doubles. **Chưa kiểm chứng Cloudinary thật hoặc ghi DB người dùng**. Java test harness có sẵn không sửa; script Node điều khiển browser được cập nhật để chạy luồng mới.

Logs local ignored: `backups/catalog-unified-full-tests.log`, `catalog-unified-lint.log`, `catalog-unified-build.log`, `catalog-unified-browser.log`; browser JSON/screenshots ở `backups/admin-catalog-refactor/` (`02-create-complete-form.png`, `03-saved-product.png`, `result.json`).

Kiểm chứng chất lượng ảnh/popup cuối: `backups/catalog-image-quality-tests.log`, `catalog-image-quality-lint.log`, `catalog-image-quality-build.log`, `catalog-image-quality-browser.log`. Chrome BUILD SUCCESS (1 test,0 failures/errors/skips), **8 nhóm**, `errors: []`; ảnh CDN thật tải hoàn tất1200px, popup desktop và zoom1:1 trên390px, phím chuyển ảnh/Escape và khôi phục scroll. Screenshot `06-high-resolution-viewer.png`, `07-mobile-photo-zoom.png` trong thư mục browser artifacts phía trên. Product fixture nằm trong H2 riêng; ImageStorage/messaging vẫn là test doubles, riêng URL ảnh legacy được đọc từ CDN thật. Không ghi DB người dùng hoặc upload Cloudinary. Smoke chọn riêng dialog ảnh, không nhầm drawer giỏ hàng ẩn luôn tồn tại trong DOM.

Lượt kiểm chứng mới cho form màu theo ảnh: `backups/catalog-color-full-tests.log`, `catalog-color-lint.log`, `catalog-color-build.log`, `catalog-color-browser.log`. Chrome smoke cuối BUILD SUCCESS (1 test, 0 failures/errors/skips),7 nhóm kiểm chứng và `errors: []`; ảnh `02a-image-first-color.png` ghi thẻ màu trước khi có SKU, `02b-color-setup-mobile.png` ghi form màu390px không tràn nội dung. Script smoke cuộn nút vào giữa viewport trước click để tránh sticky header che sau đổi kích thước. Tests bổ sung cover ảnh+custom name không HEX, trùng tên màu, sửa/bỏ màu chưa dùng, tham chiếu ảnh và navigation guard khi chưa có SKU.

## Giới hạn cần giữ đúng

Điều chỉnh design theo nghiệm thu: trả gallery về lưới và object-cover/aspect2:3 ban đầu, bỏ khoảng trống contain và link/badge bổ sung; popup giữ object-contain, ảnh1200px và các thao tác xem ảnh. Kiểm chứng lại20 test gallery/behavior, lint/build đạt; Chrome smoke BUILD SUCCESS,8 nhóm và không có lỗi JavaScript. Logs `backups/catalog-image-design-build.log`, `catalog-image-design-browser.log`; screenshot `08-restored-product-gallery.png` trong browser artifacts. Giới hạn pixel ảnh nhỏ chỉ áp dụng trong popup, gallery giữ thiết kế phủ khung cũ.

- Chuỗi lưu gồm nhiều transaction/API và provider, không atomic toàn bộ. Retry bảo toàn các bước **đã nhận phản hồi xác nhận** trên cùng trang; chưa có idempotency key phía server cho create/upload. Mất phản hồi tạo product/upload là trường hợp không thể chứng minh thành công chỉ bằng checkpoint frontend; không tuyên bố exactly-once cho mọi lỗi mạng.
- File/object URL/checkpoint đang ở RAM, không lưu localStorage/IndexedDB. Rời/refresh có cảnh báo; bản nháp và phần đã lưu còn trên server nhưng các file chưa upload không tự khôi phục sau reload.
- Thay ảnh cho nhiều SKU là các PUT tuần tự. Lỗi một phần báo x/y và reload; chọn lại để tiếp tục. Không giả định rollback cả màu.
- Chỉ một ảnh đại diện/màu, không có gallery nhiều ảnh riêng cho từng màu. Dữ liệu cũ được giữ nguyên cho đến khi admin chủ động chọn ảnh; không nhận diện màu tự động từ nội dung ảnh.
- Không bảo đảm mọi ảnh legacy có bản lớn. Nếu server/CDN chỉ còn ảnh nhỏ, popup không thể khôi phục chi tiết bị mất; admin cần gán ảnh nguồn rõ hơn. Không tự thay bằng ảnh màu khác. Đã đọc thử một asset thật: bản280×280 (31,364 bytes), cùng đường dẫn asset `/w1200/` tải được1200×1803 (271,914 bytes); đây là bằng chứng mẫu, không phải audit toàn bộ ảnh.
- Màu chưa có SKU không có bản ghi riêng phía server. Lưu sản phẩm chỉ lưu những màu đã có trong SKU; ghi chú trên khối màu giải thích điều này. Muốn lưu màu cần thêm size/biến thể (có thể chọn Không phân kích cỡ). Tên/HEX đã dùng trong SKU chưa có thao tác đổi hàng loạt; chỉ ảnh được đổi theo nhóm.
- Guard xuất bản, chặn trùng tổ hợp và chặn xóa ảnh đang dùng thuộc frontend; không thêm constraint/guard backend. Nhập tồn kho vẫn ở Inventory riêng.

## File chính

Frontend: `AdminProductCreatePage`, `useProductCreation`, `DraftImagesEditor`, `ProductVariantsEditor`, `ColorImageManager`, `variantHelpers`, `variantImageHelpers`, `ProductImagesEditor`, `AdminProductEditPage`, `ProductDetailPage`, `ProductGallery`, `ProductPhoto`, `productImageSource`; các test Catalog/behavior và `product-gallery.test.tsx` (nguồn ảnh lớn, fallback, giới hạn ảnh nhỏ, focus/scroll/keyboard, zoom). Browser script: `scripts/admin-catalog-browser-smoke.cjs`. Tài liệu/sitemap và source sơ đồ14/16/activity05/state07/class04/use-case Admin được đồng bộ; không sinh ảnh sơ đồ mới.

Kiểm tra source PlantUML bằng `-checkonly`: **48/48 đạt**, không thay hash của42 ảnh cũ. Kiểm tra376 liên kết/anchor nội bộ trong tài liệu đã sửa: không có lỗi; manifest local tại `backups/catalog-unified-docs/validation.json`.
