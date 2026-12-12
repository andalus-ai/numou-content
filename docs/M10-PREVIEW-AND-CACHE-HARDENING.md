# M10 — Preview Tokens and Delivery Cache Hardening

## Preview access
- Tokens are 256-bit random opaque credentials encoded as base64url.
- Only a SHA-256 digest is persisted; plaintext is returned once at issuance.
- Tokens are tenant-bound, revision-bound, expire within 24 hours, and can be revoked.
- Lookup requires tenant, digest, unexpired timestamp and no revocation.
- A preview token is an authorization credential, not a public-content lookup bypass. The host must still apply its preview authorization policy and load only the token's exact revision.
- Never log tokens or include them in analytics/referrer URLs. Prefer secure, short-lived transport and redact query strings.

## Cache invalidation
V10 adds a transactional outbox. A database trigger emits invalidation intent whenever publication state, public slug, or published revision changes. This captures publish, unpublish, and replacement transitions in the same transaction as the content mutation. Consumers must process at least once, be idempotent by (tenant_id,event_id), invalidate both old and new slug keys, and tolerate duplicate or out-of-order delivery by re-reading current published state before repopulating cache.

The outbox is tenant-scoped and contains no body content. The PostgreSQL adapter provides tenant-scoped leased claims, acknowledgements, retry scheduling, and a bounded ten-attempt dead-letter transition. Consumers must be idempotent by (tenant_id,event_id). Metrics and CDN-specific purge adapters remain host/runtime integration responsibilities.

## Rollout
Apply V9 before V10. Resolve duplicate published slugs before V9. Keep preview token secrets out of logs and never store plaintext credentials. Full database integration and composed Maven verification are still required in the Numou workspace.
