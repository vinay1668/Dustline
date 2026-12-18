# Working on Dustline

Read README.md, docs/product.md, docs/architecture.md and docs/status.md before changes. Consult docs/decisions.md for significant tradeoffs. Check Git status and preserve unrelated work.

Keep product rules separate from UI. Introduce persistence migrations deliberately. Never replace stored user records with sample content. Treat generated scaffold text as starter content, not a finished product.

Verification: Run `./scripts/check.sh`. Use meaningful tests for calculations, state transitions and navigation. Verify rendered UI before making visual claims.

Update docs/status.md with what changed, actual checks, limits and next action. Update architecture/product/decisions only when their facts change. Keep SDK paths, credentials and personal records out of Git.
