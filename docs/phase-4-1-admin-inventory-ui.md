# Phase 4.1 Admin Inventory UI

## Goal

Expose variant attributes through the existing Inventory contract and add the scoped Admin inventory management page without changing stock semantics.

## Tasks

- [x] Add failing backend contract tests for nullable `size` and `color` fields.
- [x] Extend the Catalog read projection and Inventory response, then run the full backend suite.
- [x] Commit the backend contract change by itself.
- [x] Add typed Inventory API access, route, sidebar navigation, table states, server-side filters, pagination, and update dialog.
- [x] Handle validation and stale-version reload through the existing error mapping pattern.
- [x] Update only the Phase 4/4.1 and Phase 11 roadmap wording plus the existing Inventory API design entry.
- [x] Run frontend lint/build and complete the authorized runtime smoke without retaining data changes.
- [x] Commit the UI and documentation separately, then verify commit boundaries and no push.

## Done When

- [x] Two scoped commits exist on `feature/phase-4-inventory`, all automated gates pass, manual results are recorded, and test inventory values are restored.

## Notes

- No Cart, Order, reservation UI, new endpoint, migration, cache, bulk edit, or import/export work.
- Existing untracked `deliverables/` and `tools/` remain untouched.
