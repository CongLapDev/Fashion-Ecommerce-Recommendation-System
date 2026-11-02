# Phase 11F — Integrated acceptance

Goal: verify Phase 11 on real Chrome, Spring Boot, PostgreSQL 16 and Redis 7 before merge.

- [x] Preserve existing changes and switch to `feature/phase-11-admin-dashboard`.
- [x] Build one continuous browser scenario covering returns, user security, recompute, dashboard CSV and recommendation telemetry with database reconciliation.
- [x] Audit V1–V22 continuity, unchanged V1–V18 and changed/untracked files for credential leaks.
- [x] Resolve reproducible QA failures and rerun affected checks.
- [x] Synchronize project documentation and write acceptance evidence plus merge/migration instructions.
- [x] Run final backend clean verify, frontend tests/lint/build and real browser smoke; publish accurate outcomes and any remaining limits.

No merge, push, deployment or development database reset is part of this gate. Runtime fixtures and raw logs stay in ignored `backups/phase11f`; only sanitized evidence is published.

Result: backend455 passed/3 opt-in skipped, frontend111/111 + clean lint/build, real browser7/7 groups PASS. [Acceptance report](docs/progress/2026-10-21-phase-11f-acceptance.md).
