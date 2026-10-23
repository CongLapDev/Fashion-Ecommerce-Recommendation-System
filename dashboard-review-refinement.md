# Dashboard refinement during user acceptance

User review remains open; this work does not close Phase 11 or publish changes.

- [x] Inspect existing SVG charts and Recharts examples in D:/WebServices.
- [x] Replace revenue/orders with a readable chart, visual legend and hover values; add payment donut.
- [x] Add daily/cumulative customer registration growth with zero-filled dates.
- [x] Connect low/out-of-stock alerts through URL/UI/API using the dashboard's available-stock and active-catalog definitions.
- [x] Verify frontend gates and backend regression, then real Chrome charts, hover, mobile and stock links on isolated data.
- [x] Publish updated screenshots and explain remaining limits for user acceptance.

Results: backend457 passed/3 opt-in skipped; frontend116/116 + clean lint/build; real Chrome10/10 groups PASS. Dev backend restarted with the verified JAR; health200 and existing row counts unchanged. [Report and screenshots](docs/progress/2026-10-21-dashboard-ux-refinement.md). User acceptance remains OPEN.
