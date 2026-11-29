# AI sales chatbot

The storefront chat uses Gemini for typed intent/criteria extraction and candidate selection. It has no internet tools, order lookup, cart mutation or payment tools. Catalog and inventory remain authoritative; model prose is never rendered. All cross-module chat access uses `shared/read` contracts.

## v4 behavior (2026-11-29)

The current implementation separates shop overview, fashion availability, non-catalog goods and outside-store requests. An overview is composed from active, stocked category groups. Optional size/color/budget questions cannot block an already understood shopping need. Customer replies use short controlled sentences; internal category lists, filter reports and repeated stock disclaimers are removed. A size-chart caveat appears only for an actual fit/size question. SSE emits one friendly status before the verified result; it does not expose raw model tokens or internal tool steps.

`UserNeed.preferences` stores weather, fit/style, negatives, recipient, fit-question flag, outfit pieces and per-item versus total-outfit budget. Explicit changes override previous values; a new search clears product filters/preferences, a budget refinement retains product/purpose, and switching recipient clears the previous person's measurements. Previously displayed views support references, comparison and restoration, always rereading price/stock. Saved recipient views can restore that person's body profile. Comparisons use verified prices, sizes and material only. Outfit suggestions require complementary pieces and validate the actual total price; an explicitly referenced anchor must survive verification and remain in the outfit.

Search first enforces product family, gender, variants, price, negatives and supported contextual relevance, then ranks relevance before sales/rating. Workwear cannot turn into a tank top when the budget changes. Weather/title/tag/description signals are retrieval evidence, not verified fabric/fit/warmth claims. A title advertising unisex permits retrieval across gender branches while preserving the original DB gender. Missing cold-weather evidence is explained without inventing warmth. No structured size chart or material enrichment is introduced.

Within a turn, subsequent reads exclude inspected candidates to reach beyond the first 12 products. Across turns, “more” excludes displayed products, leaving inspected-but-unshown alternatives available. Exhaustion requires completed broad-search evidence. Misses distinguish unsupported goods, absent product types, unavailable variants, missing attribute evidence and conflicting requirements. Provider/quota/storage failures remain service errors. Windows client-disconnect IO exceptions do not trigger a JSON response inside a closed SSE stream.

Experience references: [Amazon's shopping assistant examples](https://www.aboutamazon.com/news/retail/how-to-use-amazon-rufus) illustrate follow-up suggestions, contextual discovery and comparison; [Amazon Science's architecture discussion](https://www.amazon.science/blog/the-technology-behind-amazons-genai-powered-shopping-assistant-rufus) discusses grounding and answer relevance. These informed the interaction patterns. This chatbot retains the stricter shop-only boundary and does not enable web retrieval.

The benchmark corpus has 100 three-turn dialogue variants across 10 scenario families, split into 80 development and 20 held-out phrasings. `tools/build_chat_v4_benchmark.py` generates test resources only; application code never reads the corpus. `ChatV4ConversationEvaluationTest` uses a fixed structured model oracle and separately labelled catalog fixtures to assess state/retrieval/response controls. It measures backend behavior with idealized intent extraction, not live-Gemini language understanding or user satisfaction. Held-out phrasings share the scenario families; they are not a statistically independent user study. Separate real-provider tests are required and reported independently.

### v4 verification and interpretation

The same version-neutral evaluator and resources were copied into the frozen v3 snapshot without modifying its production code. The results below assess the newly required v4 behaviors, so they must not be described as overall production accuracy or a measured increase in conversion.

| Automated criterion | Frozen v3 | v4 |
| --- | ---: | ---: |
| Dialogue goals passed | 10/100 | 100/100 |
| Development phrasing goals | 8/80 | 80/80 |
| Held-out phrasing goals | 2/20 | 20/20 |
| Turns passing the explicit wording/length checks | 0/300 | 300/300 |
| Hard-constraint violations observed by this evaluator | 10 | 0 |

The old replies fail the new wording checks because the benchmark specifically prohibits the old filter/category/stock-disclaimer language. The v3 constraint violations are exact-price-boundary selections after “trên 1 triệu”; v4 excludes the equal-price item. Zero observed violations is limited to these fixtures and assertions, not a guarantee about every possible input. The fixed oracle deliberately supplies structured intents; real model errors must be assessed separately.

Full backend regression receipt: `backend/target/chat-verification-v4-20261129/full-tests.log`, **637 tests, 0 failures/errors, 12 conditional skips**. This full run precedes the last chat-only corrections found with the real provider. The complete affected chat group was rerun afterward: **123 tests, 0 failures/errors, 4 opt-in skips**, with receipt `release-chat-tests.log` in the same directory. It includes the 100-dialogue evaluator, actual PostgreSQL/Flyway/Redis/HTTP-SSE checks, premature-model-finish recovery, recipient reset, negative variant aggregation, outfit anchor/sum checks and formatted VND budget cases. Frontend: **284 tests passed**, lint and build passed (`frontend/chatbot-v4-{test,lint,build}.log`). Headless Chrome passed at **1440/390/320px**, using mocked HTTP (`.local/chat-v4-browser.log`). Mock browser checks are not real-provider checks.

`ChatV4RealCatalogLiveTest` is separately opt-in via `CHAT_V4_LIVE_TESTS=true`. It uses the real Gemini API and the actual local catalog through a PostgreSQL connection with `default_transaction_read_only=on`; it never starts application jobs, runs migrations or changes ordinary catalog data. Four independent three-turn dialogues cover officewear and exclusions, shop overview/availability/fabric, male body input/budget/winter, and references/comparison/recipient switching. Requests are paced to respect the observed free-provider quota. Transcripts contain synthetic test messages and public product DTOs only. Final receipt and transcript: `backend/target/chat-v4-live-20261129/live-release-tests.log` and `target/chat-v4-live.json`.

During testing the provider returned HTTP 503 (high demand). This is an external availability failure, distinct from no matching inventory. The application preserves its fail-closed service-error behavior and does not silently retry the provider, drop customer conditions or invent fallback products. Provider availability and sparse catalog metadata remain practical limits. Product-family/occasion matching combines model interpretation and conservative text rules; it is not a trained semantic search index.

Final real-provider acceptance completed **12 turns across all four dialogues**, in two manual batches of **6 + 6** because a 503 interrupted the contiguous run. The first six completed turns are retained in `.local/chat-v4-live-first6.json`; the remaining two independent dialogues were selected with `CHAT_V4_LIVE_START=2` and passed (`live-remaining-tests.log`, `BUILD SUCCESS`). `target/chat-v4-live-combined.json` contains all 12 completed turns with their original dialogue numbers. This is not a claim that the interrupted contiguous run passed. The interrupted run also included a test-spy harness error, corrected and passed in the final 123-test chat regression; it did not affect the completed provider transcripts. The final 6-turn batch additionally uses the completed formatted-budget parser. No provider failure is counted as a successful turn.

All **574** backend source/config/test files match the isolated regression snapshot by SHA-256 after final source synchronization; production source was not changed after the final chat regression. The final live-test change only adds a manual start index for independent dialogues. The supplied API key was absent from reviewable repository text files, and `git diff --check` passed.

Restart the local backend and choose “Bắt đầu lại” before testing v4, so the running process and conversation use the new code. No ordinary database reset, merge, push or deployment is part of this change.

## v3 behavior (2026-11-29)

This section describes the current implementation; v1/v2 sections below retain historical behavior and verification receipts. Design and the mandatory READ ONLY catalog survey are in [ai-sales-chatbot-v3.md](../../ai-sales-chatbot-v3.md). The live local catalog has 303 products, 100% gender coverage, only 3 nonempty style/material values, 212 tagged products, and separate male/female category branches. V3 therefore treats inferred categories/styles as temporary search options, rather than persistent customer requirements.

`Session.userNeed` persists product type, purpose, explicit audience (`ALL` is distinct from `UNISEX`), size/color/brand, variant-price bounds, body profile and exclusions. Compatibility `criteria` contains no inferred categories/styles. Gender quick replies, refinements and more-results regenerate search plans; fresh search resets product filters and shown-product history while preserving known audience/body. A new broad request for “đồ nữ” can replace a previous tops-only need.

Gemini now calls real read tools in a bounded loop: `inspect_catalog_facets`, `search_shop_variants`, `get_candidate_details`, followed by typed `finish_consultation`. At most three read-tool executions are allowed. Each model response must contain exactly one whitelisted function. After the third read tool only the finish function is exposed. This means up to five provider requests including initial intent extraction, rather than v2's two requests. Turn deadline remains 50 seconds, provider HTTP timeout 18 seconds, SDK attempts=1; rate limit is unchanged. No latency figure is guaranteed.

Tools cannot change `UserNeed`. Search plans contain only inferred category slugs/styles/keywords; server attaches all hard constraints and checks ACTIVE owners/variants plus available inventory. A narrow result with fewer than four products asks for expansion; premature finish is converted into a broad constrained search when a read step remains. Candidate groups are balanced across genders for ALL. Specific product family checks prevent a dress mentioning an áo collar from satisfying a tops request; workwear excludes tanks, underwear and nightwear. Sparse style fields are not mandatory office-wear evidence; Gemini compares relevance before popularity and can reject every candidate.

Each rendered choice has a verified variant ID and at least one verified fact; final verification reads DB again and checks IDs, price, stock, category/style/material/gender/tags. Invalid AI facts are discarded; if none survive, the backend supplies the actual DB price as minimal evidence. Invalid/non-candidate IDs still fail closed. Description excerpts are limited to 600 characters, marked unverified for the detail tool, never emitted in result cards, and cannot establish functional or fit claims. The controlled renderer displays only approved templates and verified DB values. Measurements never imply a size; available sizes remain stock information.

The provider schema retains strict object fields, types and enums. Nested list-length/string-length counters are enforced by the backend instead of the provider grammar: real Gemini rejected the original nested bounded response schema with `400 INVALID_ARGUMENT` (too many grammar states). The simplified schema passed both real-provider tests. Backend returns 1–8 verified facts per choice, at most 5 choices, at most 2 distinct approved reason codes per choice, and at most 5 allowed action IDs. Invalid/overlong facts are omitted, never displayed. WITHIN_BUDGET is omitted if no budget exists. Accentless Vietnamese colors are compared using the same normalization as the SQL read adapter.

Results additionally expose `outcome` and `unknowns`. Shopping outcomes are FOUND, NEED_CLARIFICATION, NO_EXACT_MATCH or EXHAUSTED. EXHAUSTED requires a more-results request plus a completed broad search with zero remaining eligible products. Narrow emptiness, a scan cap, or AI rejecting offered candidates cannot prove exhaustion. Query scans are capped at 20,000 variants; reaching that cap prevents exhaustive claims. Recommendation remains an independent read port for open discovery.

`ChatV3AcceptanceIntegrationTest` runs actual HTTP/SSE + PostgreSQL/Flyway + Redis with mock Gemini and separate Nam/Nữ branches, deliberately sparse metadata, misleading tanks, sold-out and over-budget variants. It covers ALL, male→female replan, scarce-result expansion, hard gender/budget retention, more-results exclusion/proven exhaustion, measurements without fit claims, fabricated facts, all-rejected candidates, tool cap, provider failures and IP quota. `ChatV3LoopTest` verifies cancellation and deadline before any further tool/model execution. SDK fake-HTTP tests verify actual function declarations, strict parsing, finish-only tool budget and no retry after 429.

## v2 behavior (2026-11-29)

The planner now receives active category slugs/names/parent slugs and actual active-product styles through the catalog read port. It maps synonyms and use cases to those values. Backend checks the values against the same DB metadata and expands selected category descendants. It uses separate gender, category, style, size, color, brand, variant-price and excluded-product filters. MALE/FEMALE also include UNISEX; explicit UNISEX matches only UNISEX. Unknown gender and an explicit “Tất cả” choice are distinct states.

Search keywords match literal **whole words** in product name, category name, style and tag names. PostgreSQL uses `~*` with `\m`/`\M` against unaccented text; H2 tests use its corresponding word-boundary regex. Regex syntax from users/model output is escaped. Consequently `áo`/`ao` cannot match only `dạo`/`dao`. Context phrases such as “đi làm” are removed from mandatory name keywords and represented as typed purpose instead. Workwear also has a backend guard: it requires office/formal/shirt/polo/blouse evidence and excludes tank tops / áo ba lỗ / áo 3 lỗ, even when a misleading title/style contains office wording. No search condition is loosened to fill the result list.

Typed conversation operations:

| Operation | Behavior |
| --- | --- |
| `NEW_SEARCH` | Reset query/category/style/color/size/brand/budget/exclusions; retain explicitly known gender and body profile. Clear old product references if the new search has no results. |
| `REFINE` | Update the newly stated fields and keep the current product type/purpose. “Cho nam 1m75” refines the current need. |
| `CLEAR_FILTER` | Remove only requested `clearFields` (`SIZE`, `COLOR`, `BRAND`, `BUDGET`, `CATEGORY`, `QUERY`, with optional `STYLES`/`PURPOSE`). Budget clears both bounds. |
| `EXPAND_MORE` | Keep the core need and exclude completed-turn product IDs from the whole session. Never repeat those products to fill the page. A new search starts without exclusions; an explicit later “more” again uses session-wide history. |

The server recognizes common fresh-search/more/clear phrases defensively and prevents stale, unstated color/size/brand/budget/style conditions from a model plan being reapplied to a fresh request. The model cannot turn a missing-gender request into a female/male recommendation by guessing. A pending gender answer resumes the original need, and unknown gender is asked before other shopping clarification for a known clothing need.

`ASK_GENDER` returns only the controlled question and actions `GENDER_MALE` → `Nam`, `GENDER_FEMALE` → `Nữ`, `GENDER_ALL` → `Tất cả`. Positive results add `EXPAND_MORE` → `Xem thêm mẫu khác`. Every action still has to match the last issued ID/label; there is no client-side authority to modify filters.

`bodyProfile.heightCm/weightKg`, gender confirmation, pending question, original need and shown product IDs live in the existing Redis session with its unchanged two-hour TTL and 50-message cap. Structured size charts have **not** been added. Numeric body input is recorded and validated, but cannot manufacture a size constraint. A customer must explicitly supply the size. Without a selected size, product `size` is null and `availableSizes` contains distinct, actually available sizes under the current color/price/etc. constraints. The frontend shows `Còn size: M, L, XL`; with an explicit size it shows `Size L`. Cards use an actual available representative variant (the cheapest eligible variant for that product); changing size can change the price. The controlled reply explicitly says body measurements do not establish a fit recommendation. Existing Redis JSON and frontend v1 card payloads remain readable with safe defaults.

Selection receives the original user need plus the latest update, and each candidate's DB category/style/gender and available sizes. It can return an empty selection if none are suitable; that produces no-match, not a fabricated recommendation or tool failure. Both whitelisted planner function names return typed plans; backend state controls whether to ask or search, so a gender clarification returned through the search function is valid. Unknown function names remain rejected.

Production Caddy routes both `/api/v1/admin/notifications/stream` and `/api/v1/chat/stream` through `@sse_streams`, bypassing compression and using `flush_interval -1`. The production env example includes only `GEMINI_API_KEY=` and `GEMINI_MODEL=gemini-3.5-flash-lite`; compose already passes its whole env file to the backend. No deployment was performed.

## Local setup

Set `GEMINI_API_KEY` in the backend environment or the ignored root `.env`. `GEMINI_MODEL` defaults to `gemini-3.5-flash-lite`. The dev profile also reads `.local/chatbot-secrets.properties` from the repository or backend working directory; this ignored file can contain `GEMINI_API_KEY=...`. Do not add a `VITE_` key or commit the local file.

The supplied key was accepted by Google on 2026-11-27. Google returned `404 NOT_FOUND` for both 2.5 Flash and 2.5 Flash Lite because they were no longer available to new users. The replacement 3.5 Flash Lite accepted a structured JSON request. See [official model documentation](https://aistudio.google.com/docs/models/gemini-3.5-flash-lite). Model selection remains configurable; verify account availability before changing it. Thinking uses budget zero for 2.5 models and MINIMAL for Flash Lite / LOW for other newer models.

PostgreSQL and Redis must be available. Missing provider configuration, Redis failures and tool/provider failures return controlled errors; they never become an out-of-stock answer. A dev backend started from `backend` uses `mvn spring-boot:run`; use the existing project environment for database, JWT and other settings.

## HTTP and SSE contract

`POST /api/v1/chat/stream` (`/api` is the configured servlet context). JSON body:

```json
{"sessionId":"client UUID","turnId":"client UUID","message":"Áo trắng size L dưới 500 nghìn","actionId":null}
```

Send `Accept: text/event-stream`, `Content-Type: application/json` and `X-Chat-Token` with a separate random UUID secret. Logged-in requests also send the normal bearer token. User identity comes from JWT, never a body field. Guest ownership derives from the secret plus session ID, not session ID alone. Secrets are not sent to Gemini.

Events:

| Event | Data |
| --- | --- |
| `status` | Backend-owned `{message}` for actual processing stages |
| `result` | `{sessionId,turnId,reply,products,suggestedActions,outcome,unknowns}` (the last two fields are additive in v3) |
| `done` | `{turnId}`; client commits the staged result only now |
| `error` | `{code,message}`; client maps the code to Vietnamese text |

Products include DB-sourced `variantId`, `productId`, `name`, `slug`, `imageUrl`, `size`, `color`, `price`, `material`, `avgRating`, plus v2 `categorySlug`, `categoryName`, `style`, `gender` and `availableSizes`. Links are constructed as `/products/{slug}`. Actions are `{id,label}`. Submit an action with its exact last server-issued ID and label; fabricated/stale actions are rejected. `ASK_NEED` explicitly clears product search criteria while retaining known gender/body context. `ASK_SIZE`, `ASK_COLOR` and `ASK_BUDGET` request replacement information and do not silently remove constraints. The full “Bắt đầu lại” control creates a fresh session.

## Controls and limits

- Every selected variant must belong to that turn's candidates. Catalog rechecks product/category/brand/variant activity and exact constraints using **variant price**, then inventory rechecks `quantity - reserved_quantity > 0`. Matching size/color/brand uses case/accent-insensitive equality; keyword tokens are literal, escaped and combined with AND. Price bounds are inclusive.
- Searches paginate 200 catalog variants at a time, filtering inventory before selecting up to 12 diverse product candidates. Gemini selects at most five. Open discovery uses the recommendation port, with catalog fallback if that pool yields no available choices. Concrete criteria bypass recommendation.
- Redis stores at most 50 messages, for two hours after the latest successful turn. Frontend retains only session credentials across reloads, not a transcript; the UI displays up to 20 turns. Auth identity changes clear the visible conversation. Referenced products are retained across clarification and checked again on use.
- A Redis lease allows one processing turn per conversation. Atomic Lua commits session/result together and verifies lease ownership. Completed turn replays revalidate cards without invoking Gemini. Reusing a turn ID for different content is rejected. Failed/abandoned turn IDs do not invoke Gemini again.
- Client delivery recovery reuses the same turn ID. An explicit retry after a terminal provider error creates a new turn. There is no automatic reconnect of an accepted POST.
- Rate limit: 12 requests/minute per resolved IP, using the existing trusted-proxy resolver through a shared port. Redis failure blocks requests. Four provider workers per application instance; excess concurrent work is rejected. Input: 2,000 characters. At most five model requests in v3 (intent plus three read-tool decisions and finish), 18-second provider HTTP timeout, no SDK retries, 50-second turn deadline, 60-second SSE lifetime, heartbeat every 10 seconds. Disconnect cancellation is best effort for the current HTTP call and prevents later processing stages.
- General knowledge currently covers size guidance, color pairing and fabric care using approved templates. Unsupported attributes are never inferred. Natural-language extraction remains probabilistic; verified cards and controlled response rendering enforce the shop-only boundary. “No match” does not prove the shop never sells that category. Chat does not reserve inventory or guarantee fit.

V2 regressions are in `ChatV2IntegrationTest` and `ChatV2PostgresIntegrationTest` (H2 and PostgreSQL), plus `ChatConversationStateTest`, SDK wire tests, Redis state round-trip tests and frontend card/action tests. They cover all six requested cases, unknown versus all genders, literal regex metacharacters, tag boundaries, unavailable/over-budget sizes, rejected selections and keeping unsupported requests out of shopping even if they contain “more”/“clear” words.

## Verification

From `backend`: `mvn test-compile`, `mvn test`. Tests exercise mocked Gemini, SDK HTTP serialization/parsing against a local fake server, actual PostgreSQL/H2 variant queries, Redis container Lua/ownership/idempotency, SSE MVC events and guest endpoint validation. Containers use isolated disposable databases, not the application database.

The opt-in `GeminiChatLiveTest` requires `CHAT_LIVE_TESTS=true` and `GEMINI_API_KEY`; run `mvn test -Dtest=GeminiChatLiveTest`. It makes real provider requests using synthetic candidate fixtures, verifies unsupported goods, an absent brand constraint, size/color/budget extraction and candidate IDs. It does not establish availability of fixtures in the shop.

`ChatLiveHttpIntegrationTest` is also opt-in. It starts the full HTTP application against PostgreSQL (with actual Flyway migrations and the inventory trigger) and Redis containers, and calls real Gemini. Its v3 scenario uses separate male/female category branches: unknown audience, ALL quick reply, a new female request with size/budget, correct versus over-budget/wrong-size variants, completed-turn replay without more model calls, stock changing to zero during replay, and unsupported goods. Messaging and mail are mocked; its primary Redis template connects to the disposable Redis container. This test never uses the application's normal database.

The historical v2 live receipt below also covered body-profile display, more-results exhaustion and changing from blue shirts to white underwear. V3 keeps those cases in deterministic database acceptance tests and shortens the opt-in provider scenario to respect quota. Run live classes separately with a pause between them: the supplied key/model reported 15 generation requests/minute during earlier verification. This is an observed account quota, not guaranteed throughput. Standard regression runs do not enable live API calls.

From `frontend`: `npm run test`, `npm run lint`, `npm run build`. `node tools/chatbot-browser-smoke.cjs` starts a separate Vite server and headless Chrome with mocked catalog/chat HTTP. It checks 1440/390/320px, product navigation, price, Escape/focus and no additional horizontal overflow. Screenshots go to ignored `.local/chatbot-*.png`. `CHAT_SMOKE_BROWSER` can override the Chrome executable path. Browser tests require the root `puppeteer-core` dependency already used by local tooling.

Demo: laptop/external link; Gucci absent from catalog; L unavailable while S remains; variant price above budget despite lower base price; inactive owners; stock changed after selection; malformed JSON/invented ID; tool failure; duplicate input; different guest secret; stopped/disconnected stream. Never use production payment/card fixtures for these tests.

## v3 verification on 2026-11-29

### Stability follow-up: reported “tìm áo đi làm” → “cho nam 70kg”

The exact two messages were reproduced through the running local HTTP endpoint using a separate test session. First response asked gender; the second reached the evidence-verification status then returned CHAT_UNAVAILABLE (`.local/chat-runtime-repro.json`). This establishes the failing stage; the original controller swallowed the specific cause, so it does not establish that the provider quota caused the reported failures.

Fixes: explicit shopping semantics override an erroneous GREETING classification; invalid evidence/budget labels no longer abort otherwise verified product cards; repeated category evidence is summarized without duplicating long product names; successful replies omit unrelated searched categories. Provider 429, provider unavailable and timeout now have separate public codes/messages. Server warnings include turnId, public code and failure class only, without prompts, credentials or raw provider error messages. Infrastructure failures still produce errors rather than no-match answers.

`ChatRealCatalogLiveTest` is explicitly opt-in (`CHAT_REAL_CATALOG_TESTS=true`). It builds only SELECT adapters and the chat service, uses PostgreSQL `default_transaction_read_only=on`, and never starts application jobs, Flyway, ORM migrations or Redis writes. It replays the exact two messages with real Gemini against the ordinary local catalog and passed. Database credentials remain local; only the catalog candidate DTO authorized in the v3 brief is sent to Gemini. Receipt: `backend/target/chat-verification-v3-20261129/chat-stability-real-catalog.log`.

Stability regression: 96 tests, zero failures/errors, two conditional live-test skips; receipt `chat-stability-final.log`. The real-catalog opt-in was exercised separately and passed. A final focused state/controller/render/fact regression also covers a known product request misclassified as ASK with no question code (`chat-stability-state-final.log`). Frontend: 41 files / 284 tests passed, lint and build passed. The baseline full-suite numbers below predate this targeted bug fix.

### Budget and SSE follow-up

Budget/SSE follow-up: READ ONLY catalog queries found two stocked male shirts above 1,000,000 VND (1,060,000 and 1,440,000). Budget-only replies now preserve product type/purpose/gender and replace the previous price interval instead of retaining an incompatible opposite bound. Explicit Vietnamese above/below amounts (including repeated whitespace and decimal triệu amounts) are normalized before applying criteria. A no-match reply shows the actual customer filters, omits unrelated catalog branches, and does not repeat the body-profile notice. Asking for budget also omits that notice.

SSE read-tool limits remain internal; shopper statuses describe finding products, finding additional matches, and rechecking price/stock, without an `x/3` counter. The opt-in real-catalog budget scenario starts with male work tops capped at 500k, submits “trên 1  triệu”, and verifies available results at/above one million with no retained upper bound. It passed with real Gemini and SELECT-only local catalog access; the 23-case focused receipt is `chat-budget-real-catalog.log`. Final complete chat-group receipt is `chat-budget-sse-final.log`: 99 tests, zero failures/errors, three opt-in live-test skips, BUILD SUCCESS / exit 0. The budget live method was exercised separately as described above. Frontend source was unchanged in this follow-up.

### Baseline v3 delivery receipts

| Check | Actual result |
| --- | --- |
| Full `mvn test` | 123 classes, 621 tests, zero failures/errors, 10 conditional skips; `BUILD SUCCESS`, exit 0 |
| Final chat regression, including real-provider HTTP | 90 tests, zero failures/errors, zero skips; `BUILD SUCCESS`, exit 0 |
| Real Gemini SDK/function contract | Passed within a 14-test SDK/loop run (13 mocked/unit cases plus one real-provider case), zero failures/errors/skips |
| Real Gemini + HTTP/SSE + PostgreSQL/Flyway + Redis | Passed: unknown gender → ALL returns both branches; female/size/budget refinement; replay makes no more model calls; stock-zero replay removes the card; unsupported goods never introduce outside products |
| v3 database acceptance | 10 scenarios passed over real HTTP/SSE, PostgreSQL/Flyway and Redis with mocked Gemini |
| Additional v3 regressions | Deadline/cancellation, final tool slot reserved for broadening, scoped search cannot prove global exhaustion, recommendation fallback/ranking, explicit detailed types versus inferred subtypes, general “quần áo” versus pants-only |
| `npm run test` | 41 files, 282 tests passed |
| `npm run lint` / `npm run build` | Passed |
| Headless Chrome | Passed at 1440/390/320px with mocked HTTP |
| Key hygiene | Supplied key absent from reviewable tracked/untracked text files; only ignored local configuration used |

Backend verification uses `backend/target/chat-verification-v3-20261129`, isolated from IDE build writes. Full receipt: `chat-v3-full-final.log`. Subsequent chat-only adjustments cover typed clarification/unsupported outcomes, the provider-compatible response schema, and retaining explicit jacket details. The complete chat group was rerun on the final source with the live HTTP test enabled (`chat-v3-final-chat-live.log`, 90/90 passed). The separate real SDK receipt is `chat-v3-live-sdk.log`. All 560 backend source/config files are hash-compared against the final workspace snapshot; other backend modules were unchanged after the full run. The standard suite's 10 conditional skips include both opt-in provider classes, exercised separately afterward, and eight existing conditional tests.

Frontend logs are ignored `.local/chat-v3-frontend-{tests,lint,build}.log`; browser receipt is `.local/chat-v3-browser.log`, with screenshots `.local/chatbot-{1440,390,320}.png`. Browser HTTP is mocked and is separate from provider integration checks. The ordinary shop database was inspected READ ONLY; all test fixtures/migrations use disposable databases.

Restart the local backend and use “Bắt đầu lại” for a clean v3 demo. No merge, push or deployment was performed.

## v2 verification on 2026-11-29

| Check | Actual result |
| --- | --- |
| `mvn test-compile` | Passed on v2 sources |
| Full `mvn test` | 120 classes, 597 tests, zero failures/errors, 10 conditional skips |
| `ChatV2IntegrationTest` / `ChatV2PostgresIntegrationTest` | All requested six cases passed on H2 and PostgreSQL, alongside inherited v1 checks |
| Live Gemini SDK / full HTTP integration | Each test passed separately after the quota window recovered; HTTP covers v2 intent/gender/body/more/new-search behavior with real Gemini and disposable PostgreSQL/Redis |
| `npm run test` | 41 files, 282 tests passed |
| `npm run lint` / `npm run build` | Passed |
| Headless Chrome | Passed at 1440/390/320px, including available sizes versus explicit size, action response, focus and Escape |
| Caddy | `validate` returned `Valid configuration` in an isolated container with networking disabled; existing XFF warnings only |

Full backend verification ran from `backend/target/chat-verification-v2-20261129`; all **556** backend source/config files matched SHA-256 hashes against current `backend/src` and `backend/pom.xml`. This avoids IDE writes to the shared build directory. Reports are in that directory's `target/surefire-reports`; live receipts are in `backend/target/chat-v2-live.log` (full HTTP passed; combined SDK run reached provider quota) and `backend/target/chat-v2-live-sdk.log` (separate SDK retry passed). The 10 standard-suite skips include the two live classes, both exercised separately, and eight existing conditional tests.

Frontend command logs are ignored `.local/chat-v2-frontend-tests.log`, `.local/chat-v2-frontend-lint.log` and `.local/chat-v2-frontend-build.log`. Browser artifacts remain `.local/chatbot-{1440,390,320}.png`. Browser HTTP is mocked; the separate live HTTP test is the real-provider/database check.

The production configuration was validated with:

```powershell
docker run --rm --network none --entrypoint caddy -e API_DOMAIN=api.example.test -e ACME_EMAIL=validation@example.test -v D:/hcl-fashion-ecommerce/infrastructure/production/Caddyfile:/etc/caddy/Caddyfile:ro caddy:2-alpine validate --config /etc/caddy/Caddyfile --adapter caddyfile
```

No ordinary application database was reset; all live test fixtures used disposable containers. After restarting the local backend, use “Bắt đầu lại” in the widget for a clean v2 conversation. Schema compatibility still allows older Redis sessions to load safely. Production configuration changes are prepared for deployment; no deployment was run.

## v1 verification snapshot on 2026-11-27

| Check | Actual result |
| --- | --- |
| Backend `mvn test-compile` | Passed, including official Google SDK 2.6.0 with Boot 3.5.16 / Java 21 |
| Full backend `mvn test` | 117 classes, 566 tests, zero failures/errors, 10 conditional skips |
| Opt-in `GeminiChatLiveTest` | Passed against real Gemini 3.5 Flash Lite |
| Opt-in `ChatLiveHttpIntegrationTest` | Passed: real Gemini + HTTP SSE + PostgreSQL/Flyway + Redis; duplicate delivery did not call Gemini again |
| `npm run test` | 41 files, 273 tests passed |
| `npm run lint` / `npm run build` | Passed |
| Chrome browser smoke | Passed at 1440, 390 and 320px; product links/prices, suggested action focus and Escape |
| Key hygiene | Key absent from reviewable files and test logs; only ignored local configuration contains it |

The final full backend suite ran from `backend/target/chat-verification-20261127` with its own build output. All 552 source/config files had matching SHA-256 hashes against `backend/src` and `backend/pom.xml`. A previous run using the shared workspace build output failed when compiled classes changed/disappeared during execution (including missing classes and class-redefinition errors); the isolated run avoids that interference without changing source. Its reports are in `backend/target/chat-verification-20261127/target/surefire-reports`. The 10 skips include both opt-in live tests, which were exercised separately with the supplied key, and eight other conditional tests already in the repository.

The storefront Chrome smoke uses mocked HTTP; the separate HTTP integration test exercises the real provider and disposable database. These are separate checks, not a claim that the Chrome run used real Gemini. No normal application database was reset or migrated by the chatbot implementation; the full HTTP integration test applied migrations only to its disposable PostgreSQL container. Changes are left for review on `feature/ai-sales-chatbot`.
