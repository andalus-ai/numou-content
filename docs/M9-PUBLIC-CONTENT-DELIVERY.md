# M9 — Public Content Delivery

## Contract
- Public lookup is tenant-scoped and resolves a slug only when the owning entry is in `PUBLISHED` state.
- The lookup joins the exact `published_revision_number`; it never reads `current_revision` as a substitute. A later draft therefore cannot silently replace the public snapshot.
- Slugs are unique among currently published entries within one tenant. Draft and historical revisions may reuse a slug.
- The response contains only the content identity, published revision, slug, title, body, and publication timestamp. Editorial reviews, author identity, workflow state, outbox payloads, and operational errors are not exposed.
- The application service returns a strong SHA-256 ETag derived from the immutable published snapshot. HTTP adapters may use it for conditional GET/304 handling and use `publishedAt` for Last-Modified.

## Host integration
The host must derive `TenantId` from a trusted hostname/domain mapping or authenticated routing context. Never accept an arbitrary tenant identifier from an untrusted query parameter or request body. This milestone does not introduce a global slug namespace or a site/domain model; those belong in a future site/tenant routing capability.

The host HTTP layer remains responsible for cache-control policy, conditional request parsing, HTML sanitization/rendering, locale negotiation, access logging, and rate limiting. Treat stored body content as untrusted input: do not render it as raw HTML without a separately configured sanitizer and rendering policy.

## Publication integration
The V9 migration adds `published_revision_number` and `public_slug`. The scheduled-publication worker sets both from the exact current revision in the same transaction that transitions the entry to `PUBLISHED` and appends the publication outbox event. A partial unique index prevents two currently published entries in one tenant from claiming the same slug.

For an already-published entry, V9 backfills the current revision as the published snapshot. Review production rollout ordering and existing duplicate published slugs before applying the migration; resolve collisions with an explicit editorial decision rather than silently choosing a winner.

## Limitations
This is a tenant-scoped delivery port and application service, not a complete HTTP server or CDN integration. Full PostgreSQL integration tests and Maven verification must run in the composed Numou build, because this extracted repository inherits its framework parent from the sibling checkout.
