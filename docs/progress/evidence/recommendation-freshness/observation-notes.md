# Local freshness observations

Quantity-only observation (10 seconds): served set changed = false; pool publication changed = false; successful-compute delta = 0.0. Pending work from the view burst can confound this observation.

Real random-port HTTP, Spring, PostgreSQL and Redis DB 14. Rabbit/SMTP/Google are test doubles; coordinator and scorer are real. Existing local account; no seed/reset/migration. Test-added cart line is removed in finally; original cart is compared. Recorded behavior and preference snapshots remain in local DB. No credentials, tokens or account identifiers are written here.

Freshness defaults: 3 views, cooldown 60s (new user 10s), pending sweep 60s. Shared global context TTL 300s. An eligible immediate event is measured after cooldown; this is not a guarantee of <90s for every event during cooldown. RAM dirty state/context disappear on restart. One account and six requests cannot predict Azure saturation or CTR. Top-N changes alone may be online reranking; Redis computedAt proves pool publication. Unchanged top-N can coexist with successful recompute.
