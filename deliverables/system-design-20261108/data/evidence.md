# Internal evidence (excluded from academic report)

- Full physical definitions: docs/diagrams/architecture/04-erd.puml (36 tables), compared with SQL migrations V1 through V24.
- Added V23 admin_notifications and admin_notification_recipients; V24 placement is varchar(32), no new table.
- Relations preserve real FK constraints; no FK for telemetry product_id, coupon_code or order line category snapshots.
- Unique payment order_id in V13 enforces maximum one payment_transactions row per order, not arbitrary N attempts.
- V19 return constraints and receipt tables are retained; V20 status history; V21 three reporting line fields and paid_at.
- V22 schema_version in user_preference_snapshots; composite telemetry self-FK retained.
- Navigation checked against frontend/src/App.tsx and existing navigation diagrams; no invoice/carrier integration added.
- Deployment checked against infrastructure/production/compose.yml and Caddyfile; Vercel / Azure design only, no live provider inspection.
- No secrets, .env files, database values or live database were accessed.
