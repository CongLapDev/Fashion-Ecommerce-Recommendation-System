# AI sales chatbot

Scope: Gemini without internet tools; backend renders Vietnamese controlled responses and current variant cards. Guest and authenticated sessions live in Redis for two hours, bounded to 50 messages. No order lookup or cart mutations.

- [x] Define shared read contracts, typed chat output and controlled advice/action codes.
- [x] Add catalog variant search and inventory batch availability adapters; validate activity, actual variant price and explicit constraints.
- [x] Add official Gemini SDK with bounded function calls and schema output; recommendation adapter for open discovery only.
- [x] Render approved templates and actions; never render model prose or unverified selections.
- [x] Add Redis session ownership, per-session lock, idempotent turns and fail-closed rate limits.
- [x] Implement per-turn POST SSE and storefront chat, cancellation, errors and intentional retry.
- [x] Run backend compile/tests, frontend tests/lint/build, integration checks and report actual limits.

Acceptance: out-of-shop brands, wrong variants, variant-price budgets, inactive owners, stock changes, malformed model output, injection, duplicate turns, session isolation and disconnected streams. Product advice never reserves inventory. Live Gemini contract and full HTTP/database/Redis smoke checks passed using the supplied local key and disposable data; these checks do not establish a universal latency guarantee. See docs/testing/ai-sales-chatbot.md for measured verification results and limits.
