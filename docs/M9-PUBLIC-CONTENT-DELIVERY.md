# M9 — Public Content Delivery

Public lookup is tenant-scoped and returns only entries in PUBLISHED state. Reads join the exact published_revision_number; current_revision is never used as a public fallback, so later draft edits cannot leak into public delivery. Active public slugs are unique within a tenant.

The host derives TenantId from trusted hostname/domain routing or authenticated context. Do not accept tenant identity from an arbitrary query parameter or request body. Responses expose only content identity, published revision, slug, title, body and publication timestamp. The application computes a strong SHA-256 ETag over length-prefixed UTF-8 fields.

The host owns HTTP conditional request handling, cache-control policy, HTML sanitization/rendering, locale negotiation, rate limiting and access logging. Treat body as untrusted; never render raw HTML without an explicit sanitizer and rendering policy.

V9 backfills existing PUBLISHED rows from current_revision. Resolve duplicate published slugs per tenant before applying the migration. Scheduled publication must set published_revision_number and public_slug from the exact revision in the same transaction as the PUBLISHED transition and durable publication event.
