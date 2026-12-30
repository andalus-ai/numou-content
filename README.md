# Numou Content

Deployment-neutral Content Management capability for the Numou platform.

## Modules
- Domain — content identity, immutable revisions, schema-bound authoring, lifecycle, media and editorial invariants.
- SPI — persistence, authorization, document storage and optional workflow ports.
- Application — use cases, editorial review orchestration and durable outbox dispatch.
- PostgreSQL adapter — tenant-scoped persistence, Flyway migrations and outbox delivery.
- Document adapter — integration with the separately maintained Numou Document capability.

## Operational guarantees
- Tenant identity is part of persistence keys and repository operations.
- Content revisions and editorial history are immutable; editorial decisions are bound to an exact revision.
- External workflow calls are dispatched after commit through a lease-based outbox. Delivery is at-least-once; workflow adapters must deduplicate by event identity.
- The editorial outbox exposes a tenant-scoped health summary (due pending, leased, dead-lettered and oldest pending age) without returning event payloads.
- Approved content can be scheduled against an exact revision; due publication, its published-revision snapshot, and durable `CONTENT_PUBLISHED` event creation commit atomically.
- Public content lookup is tenant-scoped, published-only, revision-pinned, and returns a strong ETag.
- Preview tokens are short-lived, revocable, tenant/revision-bound credentials; only token digests are persisted.
- Site-scoped preview reads additionally require an active verified host, an exact site/locale-bound grant, and the exact immutable revision authorized by that grant. Generic preview grants cannot authorize site-scoped reads.
- Custom domains are globally reserved, verified through a short-lived DNS TXT challenge, and deactivated without releasing hostname ownership. Only active verified bindings on active sites resolve for public delivery.
- Sites are tenant-scoped publishing boundaries with stable keys, configurable display names/default locales, bounded discovery, and terminal deactivation. Deactivating a site disables public resolution for all its hostnames while retaining publication and domain history.
- Each site has an explicit supported-locale set. Its default locale is always enabled; locale retirement is blocked for the default locale and any locale with retained publication targets. Supported locales remain distinct from immutable revision translations and locale-specific publication routes.
- Site publication targets are explicitly published, replaced with an expected-revision check, and unpublished with a compare-and-set revision guard. Publication requires an active site, enabled locale, and approved/current content revision; route changes and cache invalidation events commit atomically.
- Publication-state and public-snapshot changes append tenant-scoped cache invalidation events transactionally; delivery uses leased, retryable outbox claims.
- Gamelan remains an optional orchestration adapter; the CMS remains authoritative for editorial decisions.

## Build topology
The root Maven project currently inherits tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT from the sibling ../core/framework/pom.xml. The Document adapter also consumes the separately built numou-document-application artifact. Build this repository from the composed Numou checkout until the parent and cross-capability artifacts are available from a versioned artifact repository. Do not treat a standalone build as verified until that dependency topology is resolved.

Site deactivation also emits route-scoped cache invalidations transactionally while retaining publication targets; see [docs/M19-PUBLICATION-LIFECYCLE-INTEGRATION.md](docs/M19-PUBLICATION-LIFECYCLE-INTEGRATION.md). Publication-target inserts, replacements, and removals additionally create immutable tenant-scoped history facts with optional trusted actor/correlation context; see [docs/M20-PUBLICATION-HISTORY-AUDIT.md](docs/M20-PUBLICATION-HISTORY-AUDIT.md), [docs/M21-PUBLICATION-ACTOR-CONTEXT.md](docs/M21-PUBLICATION-ACTOR-CONTEXT.md), and [docs/M22-POSTGRES-PUBLICATION-AUDIT-TESTS.md](docs/M22-POSTGRES-PUBLICATION-AUDIT-TESTS.md). The PostgreSQL adapter sets both attribution values transaction-locally on the same connection as the target mutation.

See AGENTS.md for repository engineering rules and docs/ for milestone decisions. M11's schema and rollout contract is documented in [docs/M11-LOCALIZATION-AND-MULTI-SITE-PUBLISHING.md](docs/M11-LOCALIZATION-AND-MULTI-SITE-PUBLISHING.md). M14's scoped preview contract is documented in [docs/M14-SCOPED-PREVIEW-RESOLUTION.md](docs/M14-SCOPED-PREVIEW-RESOLUTION.md). M15's domain administration contract is documented in [docs/M15-SITE-DOMAIN-ADMINISTRATION.md](docs/M15-SITE-DOMAIN-ADMINISTRATION.md). M16's site administration contract is documented in [docs/M16-SITE-ADMINISTRATION.md](docs/M16-SITE-ADMINISTRATION.md). M17's supported-locale lifecycle is documented in [docs/M17-SITE-LOCALE-CONFIGURATION.md](docs/M17-SITE-LOCALE-CONFIGURATION.md). M18's publication target administration contract is documented in [docs/M18-PUBLICATION-TARGET-ADMINISTRATION.md](docs/M18-PUBLICATION-TARGET-ADMINISTRATION.md).
