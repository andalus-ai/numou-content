# M19: Public delivery and publication lifecycle integration

## Decision

A site deactivation is an immediate public-delivery shutdown, not a destructive unpublish operation. Publication targets remain retained as operational history, while hostname resolution rejects the inactive site. M19 closes the cache-consistency gap by enqueueing one route-scoped invalidation for every retained target in the same transaction as deactivation.

## Database behavior

- V17 adds an AFTER UPDATE OF active trigger on content_site.
- Only the terminal active=true to active=false transition emits events.
- Each target produces a cache outbox event containing tenant, site, locale, content, old slug, and old published revision.
- The existing UNPUBLISHED reason is reused; no new consumer enum or reason migration is required.
- Events are inserted transactionally with the site update. A failed insert aborts deactivation rather than leaving an un-invalidated site.
- Publication targets are not deleted. Re-activation is already prohibited by the site lifecycle guard.

## Delivery contract

The cache consumer must process the complete site route key (tenant_id, site_id, locale_tag, slug). It should treat duplicate deliveries idempotently using event_id; delivery remains at-least-once. Legacy events with NULL site/locale continue to invalidate their legacy tenant/slug key.

Public HTTP adapters should independently reject inactive/unverified host bindings on every request. Cache invalidation is convergence, not an authorization boundary.

## Concurrency and operations

The trigger executes inside the transaction that changes the site state. Concurrent publication-target inserts are serialized by the existing publication-target locale guard, which locks the site row and requires it to remain active. Therefore, a target cannot be added after the deactivation transition commits. A target committed before the transition is included by the deactivation query.

Large sites may produce a correspondingly large outbox insert in the deactivation transaction. This is deliberately fail-closed and atomic for this milestone. If production scale demonstrates unacceptable transaction duration, replace it with an explicit deactivation state plus a durable, resumable route-invalidation job; do not silently make invalidation best-effort.

## Verification

- Migration integrity workflow should confirm V17 is the next unique migration.
- PostgreSQL integration coverage should verify: active-to-inactive emits one event per target; repeated inactive updates emit none; targets remain retained; event route dimensions and old revision/slug are correct; rollback leaves neither deactivation nor events committed; and a concurrent target insert cannot slip past site deactivation.
- Application tests and composed PostgreSQL/Maven verification require the full Numou workspace and Document artifact. No test pass is claimed by this change.
