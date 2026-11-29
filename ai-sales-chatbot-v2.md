# AI sales chatbot v2

Preserve v1 shop-only verification, controlled responses, shared read ports, per-turn SSE and Redis ownership/TTL.

- [x] Extend catalog contracts with active facets, gender/category/style/word-boundary filters and product exclusions.
- [x] Model NEW_SEARCH/REFINE/EXPAND_MORE/CLEAR_FILTER, confirmed gender, body profile and shown product IDs explicitly.
- [x] Add deterministic gender clarification, contextual workwear safeguards and truthful available-size aggregation.
- [x] Supply real catalog facets and original user need to Gemini; allow empty selections and render checked filter explanations.
- [x] Update storefront sizes/actions and production SSE/Gemini configuration.
- [x] Add all six v2 regressions plus v1 controls, run full backend/frontend checks and update testing documentation.

Verification uses isolated builds if the IDE writes to target during tests. No normal application data reset or deployment.

Verified 2026-11-29: source-identical isolated backend test-compile/full suite (120 classes, 597 tests, zero failures/errors, 10 opt-in skips); both live Gemini tests passed separately; frontend 282 tests, lint/build, three browser widths and isolated Caddy validation passed. Full details: docs/testing/ai-sales-chatbot.md.
