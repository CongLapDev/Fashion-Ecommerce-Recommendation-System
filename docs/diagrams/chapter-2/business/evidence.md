# Căn cứ kiểm tra

- `docs/requirements/07-use-case-catalog.md`: mã UC01–UC35 và phạm vi mục tiêu.
- `deliverables/system-design-20261108/behavior/09-checkout-activity.puml`: kiểm tra, giữ hàng, tạo đơn, khởi tạo thanh toán và bù trừ.
- `deliverables/system-design-20261108/behavior/11-fulfillment-activity.puml`: trạng thái đơn, điều kiện thanh toán, tiêu thụ kho khi giao thành công.
- `deliverables/system-design-20261108/behavior/13-checkout-sequence.puml`: ranh giới các giao dịch cục bộ và gọi cổng thanh toán.
- `deliverables/system-design-20261108/behavior/17-return-state.puml` và `docs/diagrams/sequence/09-order-return-flow.puml`: điều kiện trả toàn bộ đơn, khóa theo thứ tự, phiên bản, hoàn kho và lượt mã; không suy diễn hoàn tiền tự động.

Kiểm tra khi sinh: 11 tệp Draw.io có XML hợp lệ, ID nội bộ duy nhất, hình nằm trong trang; SVG chứa đúng XML của bản gốc. Kiểm tra riêng đường nối hoạt động: không có đoạn thẳng đi xuyên hộp khác. Có xem trước các hình Use Case đơn hàng, hoạt động xử lý đơn và trình tự thanh toán để kiểm tra bố cục; tính đúng của nét đứt và mũi tên kiểm tra trực tiếp trên XML Draw.io và SVG.
