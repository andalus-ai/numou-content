# M20: Publication history and auditability

## Scope

M20 adds a durable, append-only history of site/locale publication-target transitions. It deliberately records publication route changes rather than duplicating editorial review history or the delivery outbox.

## Event semantics

- Inserting a publication target emits `PUBLISHED`.
- Deleting a publication target emits `UNPUBLISHED`.
- Replacing a target is already an atomic delete plus insert; it therefore records the old route/revision as `UNPUBLISHED` and the new route/revision as `PUBLISHED` in the same transaction.
- Site deactivation retains targets, so it does not fabricate per-target unpublish actions. Its cache invalidations remain in the existing cache outbox (M19).
- Every event records tenant, content, site, locale, exact published revision, slug, occurrence timestamp, and optional actor/correlation metadata.

## Actor and correlation propagation

The database trigger reads `app.actor_id` and `app.correlation_id` from PostgreSQL transaction-local settings (`current_setting(..., true)`). Trusted HTTP/job middleware should set them with `SET LOCAL` or `set_config(..., true)` on the same transaction/connection that performs publication-target mutations. Never accept these values directly from untrusted request payload fields. When no trusted principal context exists (for example, a system migration), actor/correlation remain NULL; do not invent a user identity.

The current publication-target adapter owns its transaction boundary. Therefore deployments that need attribution must integrate context propagation at the transaction/connection boundary (or extend the adapter's transaction context in a later integration milestone). This migration provides safe nullable attribution rather than incorrectly attributing actions to a pooled connection's previous borrower.

## Read contract

`PublicationHistoryService` exposes history for one exact tenant/content/site/locale target. The repository always predicates on tenant ID and uses a stable descending `(occurred_at,event_id)` keyset cursor. Page size is bounded to 1–100. Callers must pass both cursor fields or neither. History is read-only through this SPI; database triggers reject UPDATE and DELETE.

## Retention and privacy

History stores stable actor principal identifiers, not names, email addresses, tokens, request bodies, or arbitrary metadata. Correlation IDs are operational references only. Retention/archival policy should be defined at the platform governance layer; this module does not silently purge audit evidence.

## Verification

Application tests cover tenant/route query propagation, locale normalization, cursor pairing, and page bounds. PostgreSQL integration tests should verify trigger behavior for insert/delete/replace, append-only enforcement, transaction rollback, GUC attribution, tenant isolation, and ordering under timestamp ties. No test pass is claimed unless CI reports it.
