# Recommendation freshness execution — 08/11/2026

Approved brief: attached execution request, branch feature/recommendation-freshness from feature/cart-recommendation-upgrade at cfd1935. Preserve existing branding/diagram/deliverable worktree changes; stage only this task's files. Keep Hybrid Scoring, scoring signatures, scheduler opt-in and Admin button unchanged. No state persistence, new endpoint, merge or deployment.

- [x] Read AGENTS, project memory, current source/config and config history; create requested branch. Baseline: 28 tests, exit 0.
- [x] Enable freshness defaults in base/prod config; verify override and tracker scenarios with deterministic clocks.
- [x] Shared in-memory context cache, TTL five minutes; coalesce construction without waiting on another worker, fresh independent batch context; test TTL/concurrency/failure.
- [x] Opt-in real HTTP evidence using existing local account, process environment only. Final observed publication 2239ms, cart median 47.45ms/max 83.42ms, quantity-only no compute in 10s; original cart restored. No reset/seed/migration.
- [x] Full backend regression: isolated build 529 tests, 521 passed, 8 opt-in skips, exit 0; source/config invariants and sanitized evidence/docs verified. Commit/push only task files as final delivery, with hash reported in the handoff response.

Evidence interpretation: a changed top-N response alone does not prove pool recompute (online session reranking can change it). Require published candidate computedAt after the event, record response-ID set changes separately. A compute can also succeed without changing top-N. TTL context reuse intentionally allows global context age under five minutes while user history uses its job evaluationTime; formulas remain unchanged. Batch always builds an independent context. Existing dirty-state/lock limitations remain documented, not expanded into a general queue redesign.

The brief has conflicting A gate language (<90s assertion versus reporting later completion without failure). Record measured facts and gate status separately; never label >90s a passed latency gate. Missing credentials/data skips evidence explicitly, not success. No credentials in any report/log/source.
