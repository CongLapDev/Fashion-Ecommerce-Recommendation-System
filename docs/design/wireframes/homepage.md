# Wireframe chức năng Home hiện tại

Đối chiếu [HomePage.tsx](../../../frontend/src/pages/HomePage.tsx), [RecommendationSection](../../../frontend/src/components/RecommendationSection.tsx), [sitemap](../sitemap.md), ngày 17/10/2026. Thay thế wireframe đề xuất cũ; không phải ảnh chụp browser mới.

~~~text
StoreLayout: announcement/header/navigation
  Hero editorial (ảnh responsive + CTA tới catalog)
  Benefit/marketing strip
  Featured categories (6 slug được chọn; chỉ hiện slug có trong catalog)
  Newest product grid (catalog request size=8, sort=newest)
  RecommendationSection (Guest/Customer đều có thể nhận kết quả)
  Feature/brand/marketing content
  Testimonials tĩnh (không phải review API)
Footer
~~~

## Recommendation UX

- Chờ Auth ready để tránh request sai identity lúc bootstrap; request key chứa userId, sessionId, context và exclusion.
- Trending/fallback heading “Xu hướng”; personalized heading “Gợi ý cho bạn”. Không ẩn mọi gợi ý chỉ vì chưa có snapshot.
- Loading có skeleton; error/empty ẩn widget. Không có tracking impression/click hiện hành.
- Không tự polling hay refetch khi vừa ghi event. Remount/đổi route/identity làm request tương ứng; session boost xử lý mỗi request backend.
- Home không dùng context blending. PDP truyền product.id thật ở contextProductId và excludeProductId, title “Có thể bạn sẽ thích”; backend có interleaving 1:2.
- Widget chưa lọc item có trong cart state; chỉ dedup ID/exclude PDP ở hook, cộng hard filters backend. Đây là tồn đọng, không mô tả mitigation cart đã có.

## Danh mục và assets

Home ưu tiên 6 slug: ao-thun-nam, ao-so-mi-nam, quan-dai-nam, dam-nu, chan-vay, phu-kien-thoi-trang-nam. Chọn ảnh cutout theo slug trước, rồi imageUrl, rồi fallback. Không còn quy tắc grid 8 ô tự bù như wireframe cũ.

Bố cục/token là ý định thiết kế; độ mượt/a11y/các kích thước màn hình cần browser kiểm chứng riêng, không suy từ sơ đồ.
