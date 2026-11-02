# Local payment sandbox fixtures

When a task includes payment sandbox/browser tests, read `docs/testing/payment-sandbox-fixtures.md` first.
User-supplied reusable test cards are stored in the gitignored `.local/payment-sandbox-cards.json`.
Load that file locally when needed; do not copy card numbers/CVV into source, docs, logs, screenshots, commits or memory notes.
These fixtures are for sandbox only. Preserve the supplied values; verify provider acceptance when running tests, especially the supplied expiry `01/25`.
