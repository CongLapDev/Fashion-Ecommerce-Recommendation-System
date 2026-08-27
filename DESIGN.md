---
version: alpha
name: HCL Fashion Commerce
description: Hệ thống thị giác ưu tiên sản phẩm cho storefront thời trang và giao diện quản trị thương mại cô đọng.
colors:
  primary: "#145C5A"
  primary-hover: "#0F4746"
  accent: "#B54835"
  accent-hover: "#913929"
  surface: "#FFFFFF"
  surface-subtle: "#F4F5F3"
  surface-strong: "#E8ECE9"
  text: "#1C2321"
  text-muted: "#59635F"
  border: "#D8DEDB"
  focus: "#1D6FD6"
  success: "#247A4B"
  warning: "#8A5A00"
  error: "#B42318"
  on-primary: "#FFFFFF"
  on-accent: "#FFFFFF"
typography:
  display:
    fontFamily: Manrope
    fontSize: 48px
    fontWeight: 700
    lineHeight: 1.12
    letterSpacing: 0em
  headline-lg:
    fontFamily: Manrope
    fontSize: 32px
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: 0em
  headline-md:
    fontFamily: Manrope
    fontSize: 24px
    fontWeight: 650
    lineHeight: 1.25
    letterSpacing: 0em
  headline-sm:
    fontFamily: Manrope
    fontSize: 20px
    fontWeight: 650
    lineHeight: 1.3
    letterSpacing: 0em
  body-lg:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: 400
    lineHeight: 1.55
    letterSpacing: 0em
  body-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: 400
    lineHeight: 1.5
    letterSpacing: 0em
  body-sm:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: 400
    lineHeight: 1.45
    letterSpacing: 0em
  label-md:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: 0em
  label-sm:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: 0em
rounded:
  none: 0px
  sm: 4px
  md: 6px
  lg: 8px
  full: 999px
spacing:
  xs: 4px
  sm: 8px
  md: 16px
  lg: 24px
  xl: 32px
  xxl: 48px
  section: 72px
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.label-md}"
    rounded: "{rounded.md}"
    height: 44px
    padding: 12px
  button-primary-hover:
    backgroundColor: "{colors.primary-hover}"
    textColor: "{colors.on-primary}"
    rounded: "{rounded.md}"
  button-secondary:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.label-md}"
    rounded: "{rounded.md}"
    height: 44px
    padding: 12px
  input:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    typography: "{typography.body-md}"
    rounded: "{rounded.md}"
    height: 44px
    padding: 12px
  card-product:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    rounded: "{rounded.sm}"
    padding: 0px
  panel-admin:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.text}"
    rounded: "{rounded.md}"
    padding: 16px
  badge-status:
    backgroundColor: "{colors.surface-strong}"
    textColor: "{colors.text}"
    typography: "{typography.label-sm}"
    rounded: "{rounded.full}"
    padding: 8px
---

# HCL Fashion Commerce

## Overview

Ngôn ngữ thị giác ưu tiên sản phẩm, điềm tĩnh và đáng tin cậy trong vận hành. Màn hình storefront lấy ảnh trang phục, phom dáng, màu sắc, giá và tình trạng hàng làm trọng tâm; phần khung giao diện được tiết chế để Customer so sánh sản phẩm nhanh. Màn hình Admin dùng cùng hệ token nhưng có mật độ thông tin cao hơn, ưu tiên khả năng quét dữ liệu, trạng thái và thao tác lặp lại thay vì trình bày theo kiểu tạp chí.

Hệ thống phục vụ Guest, Customer và Admin trên responsive web layout. Giao diện cần mang cảm giác hiện đại, chính xác thay vì xa xỉ, quá vui nhộn hoặc phụ thuộc nặng vào template. Ảnh sản phẩm phải thể hiện rõ sản phẩm thật, có aspect ratio nhất quán và đủ chi tiết để xem chất liệu, phom dáng và màu sắc.

## Colors

- `primary` là teal đậm, dùng để nhấn mạnh navigation, control đang chọn và action chính trên màn hình.
- `accent` là đỏ gạch tiết chế, dùng cho promotion và điểm nhấn thương mại được chọn; không phủ toàn bộ trang.
- `surface`, `surface-subtle` và `surface-strong` tạo phân cấp bằng tonal layer và border thay vì gradient trang trí.
- `text` và `text-muted` tạo phân cấp đọc mặc định. Màu trạng thái mang ý nghĩa semantic nhưng không được là tín hiệu duy nhất.
- `focus` chỉ dùng cho keyboard focus hiển thị rõ. Text và control phải đạt độ tương phản WCAG AA.

Lựa chọn màu Product dùng swatch thực tế kèm tên màu dễ tiếp cận. Ảnh Catalog không bị phủ màu để chạy theo UI palette.

## Typography

Manrope tạo đặc trưng thời trang bán lẻ gọn gàng cho heading; Inter hỗ trợ product detail, form, table và dữ liệu Admin có mật độ cao. `display` chỉ dành cho storefront hero thực sự hoặc campaign title, không dùng trong card hay tool panel. Tên Product dùng `headline-sm` hoặc `body-lg`; giá dùng label/body semibold và tabular numeral nếu font hỗ trợ.

Cỡ chữ được điều khiển bằng token và không scale liên tục theo chiều rộng viewport. Tên Product dài phải xuống dòng trong số dòng được kiểm soát; label và value không được chồng lên control liền kề.

## Layout

Dùng grid 12 cột cho desktop, 8 cột cho tablet và 4 cột cho mobile. Nội dung storefront có chiều rộng đọc tối đa 1280px, gutter 24px trên desktop và 16px trên mobile. Product grid dùng aspect ratio ảnh ổn định, card track nhất quán và khoảng cách theo spacing scale để loading, hover hoặc thay đổi giá không làm dịch chuyển layout.

Trên trang danh sách Product, filter chuyển thành drawer ở màn hình nhỏ và sidebar ổn định trên desktop. Trang Product detail ưu tiên image gallery và purchase control trong viewport đầu tiên; specification và Review nằm phía dưới. Checkout dùng main column tuyến tính và giữ order summary cố định khi không gian viewport cho phép.

Layout Admin dùng navigation rail/sidebar cố định, page header cô đọng, vùng dữ liệu full-width và table cho thông tin cần so sánh nhiều. Page section không đặt trong frame nổi; card chỉ dành cho Product item lặp lại, summary metric và tool có ranh giới thực sự.

## Elevation & Depth

Hệ thống chủ yếu dùng thiết kế phẳng. Border, surface tone, spacing và typography tạo phân cấp; shadow chỉ dùng cho overlay, menu, sticky header và modal. Product card không nổi như tile trang trí và không thay đổi elevation đến mức làm dịch chuyển layout khi hover.

Các state focus, selected, disabled, loading, empty, error và success phải phân biệt rõ về thị giác. Overlay dùng scrim trung tính trong suốt và giữ focus order rõ ràng.

## Shapes

Bo góc được tiết chế: 4px cho Product card và image frame, 6px cho control, tối đa 8px cho panel/modal. Pill chỉ dùng cho status, filter cô đọng và lựa chọn màu/size khi hình dạng giúp truyền đạt trạng thái chọn. Ảnh dùng khung chữ nhật ổn định; avatar và color swatch có thể dùng hình tròn.

Icon lấy từ một thư viện thống nhất và đi kèm tool action khi giúp nhận biết nhanh hơn. Action chỉ có icon quen thuộc vẫn cần accessible name và tooltip; command như checkout, lưu địa chỉ và gửi Review phải giữ text label rõ ràng.

## Components

**Navigation.** Navigation trên desktop cho phép truy cập trực tiếp category, search, account, wishlist và cart. Navigation trên mobile dùng header cô đọng cùng drawer/bottom navigation mà không che giấu shopping path chính.

**Product card.** Hiển thị một ảnh, tên Product, giá, original price tùy chọn, rating và tín hiệu availability cần thiết. Quick action không được che ảnh hoặc gây reflow. Không lồng card bên trong card khác.

**Gallery và variant.** Ảnh giữ aspect ratio nhất quán và hiển thị thumbnail mà không crop mất phần quan trọng của sản phẩm. Size dùng segmented/selectable control; color dùng swatch hiển thị rõ kèm tên chữ; variant không khả dụng phải có disabled state rõ ràng.

**Form.** Label luôn hiển thị phía trên field. Validation xuất hiện cạnh control liên quan và được tổng hợp khi submit nếu cần. Field địa chỉ và checkout dùng input type phù hợp, tab order có thể dự đoán và touch target tối thiểu 44px.

**Table và status.** Table Admin hỗ trợ quét dữ liệu, sort/filter, pagination và row action. Status badge kết hợp text với semantic color. Action phá hủy hoặc không thể đảo ngược cần xác nhận rõ; cập nhật status thông thường chỉ hiển thị các transition kế tiếp hợp lệ.

**Feedback.** Skeleton phải khớp geometry cuối cùng. Empty state nêu rõ điều kiện của domain và đưa ra một action phù hợp. Toast xác nhận side effect chạy nền; transaction failure hiển thị inline và giữ nguyên cho đến khi được xử lý.

## Do's and Don'ts

- Nên để ảnh sản phẩm rõ ràng chiếm ưu thế trên storefront.
- Chỉ giữ một action chính nổi bật về thị giác trong mỗi vùng quyết định.
- Dùng chính xác spacing, radius, color và typography token trong file này.
- Thiết kế mọi control để hỗ trợ keyboard, visible focus và touch target trên mobile.
- Giữ màn hình Admin cô đọng, dễ dự đoán và ưu tiên table.
- Không dùng gradient, blob trang trí, glass effect hoặc palette bị một hue chi phối.
- Không đặt page section trong floating card hoặc lồng card trong card.
- Không dùng cỡ chữ hero trong dashboard, sidebar, Product card hoặc modal.
- Không truyền đạt stock, payment, Review hoặc Order status chỉ bằng màu sắc.
- Không tạo visual state hoặc component variant mới nếu chưa cập nhật source of truth này.

---

*Baseline thiết kế: 2026-08-27*
