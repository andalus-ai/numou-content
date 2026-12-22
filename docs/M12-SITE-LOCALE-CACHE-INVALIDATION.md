# M12 — Site/locale-aware cache invalidation

## Problem

M10's cache outbox invalidates the legacy M9 tenant/slug projection. M11 adds independent publication routes keyed by tenant, site, locale, and slug, so a tenant-only event cannot safely identify which localized route must be evicted.

## Contract

- V12 adds nullable `site_id` and `locale_tag` to cache-outbox events. Both are NULL for legacy M9 events and both are populated for M11 publication-target events.
- Inserting a publication target emits one `PUBLISHED` event containing the new site/locale/slug/revision.
- Deleting a publication target emits one `UNPUBLISHED` event containing the old site/locale/slug/revision.
- Publication-target identity remains immutable. A route replacement is represented by delete + insert, yielding invalidations for both the old and new route.
- The event's tenant, site, locale, slug, revision, reason, and creation time are immutable. Lease, retry, delivery, and dead-letter fields remain mutable under the existing outbox state machine.
- Claims remain tenant-scoped, bounded, and concurrent-worker safe through `FOR UPDATE SKIP LOCKED`.

## Consumer requirements

For legacy events, invalidate the legacy tenant/slug key. For site-scoped events, invalidate both old and new route keys using:

`(tenant_id, site_id, locale_tag, slug)`

The consumer must treat an event with both slugs NULL as a no-op only if the event contract is deliberately extended to allow it; V12's target events always carry exactly one slug. Consumers should deduplicate by `event_id` because delivery is at-least-once.

## Migration

V12 is additive and preserves existing outbox rows as legacy events with NULL site/locale. Apply after V11. No backfill is attempted because legacy publications do not identify a site/locale target unambiguously.

## Verification

Validate V12 against PostgreSQL in the composed Numou build. Specifically test target insert/delete event creation, route replacement invalidating both keys, tenant isolation, immutable event identity, lease/retry behavior, and legacy M9 compatibility.
