# Storefront UX Bugfix Round 2

## Goal
Fix misleading quick-add availability, product-card text overflow, route/filter scroll position, Vietnamese order history, authenticated avatar display, and parent-category filtering.

## Tasks
- [x] Resolve a quick-add variant lazily from product detail instead of treating list DTO variants as out of stock.
- [x] Constrain long product names to a stable two-line card title.
- [x] Reset scroll on pathname navigation and reliably align product filters to the result heading.
- [x] Localize system order-history notes and payment labels while preserving custom notes.
- [x] Load and display the authenticated customer's avatar or initial in the storefront header.
- [x] Make parent category filters include direct child categories and add a PostgreSQL regression test.
- [x] Add frontend regression tests and run frontend/backend automated gates.

## Done When
- [x] In-stock list items never show "Tạm hết hàng" merely because summary variants are omitted.
- [x] Product detail opens at the top and filter changes align to the results heading.
- [x] Customer-facing order text is Vietnamese.
- [x] Quần and Phụ kiện parent categories return their child products.
