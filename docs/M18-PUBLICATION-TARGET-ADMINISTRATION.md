# M18 — Publication target administration

## Scope and ownership

Publication targets are explicit site/locale routes pinned to an exact content revision. Editorial approval remains owned by the content lifecycle; this capability does not approve, edit, or mutate content revisions.

## Operations

- **Publish** inserts a new target only when the content entry is APPROVED or already PUBLISHED at the expected current revision, the site is active, and the locale is enabled.
- **Replace** requires the caller's expected existing published revision. It deletes the old immutable target and inserts the new target in one transaction. A stale revision or route uniqueness conflict rolls back the entire replacement.
- **Unpublish** deletes only the target still pinned to the caller's expected revision. This is a compare-and-set operation, preventing stale admin requests from removing a newer publication.
- **Find/list** are tenant-scoped; site listing is bounded to 100 results.

## Consistency and cache behavior

The M11 target identity guard keeps published route identity immutable. M12 insert/delete triggers append route-keyed cache invalidation events in the same database transaction. Therefore publish emits PUBLISHED, unpublish emits UNPUBLISHED, and replacement emits both old-route invalidation and new-route invalidation atomically.

V16 adds a database guard so direct target inserts cannot bypass the approved/current-revision requirement. Existing targets remain immutable and deliverable even if editorial state later changes; this preserves the exact published snapshot until an explicit unpublish or replacement.

The existing V15 locale guard continues to require an active site and enabled locale. The adapter additionally locks the content entry and site while validating a publish/replace operation. The target route uniqueness constraint prevents two content entries from claiming the same tenant/site/locale/slug.

## API validation

Locale tags use the shared LocaleFallbackPolicy. Slugs are trimmed, bounded to 500 characters, and reject whitespace and path/query separators. Revision numbers must be positive. All repository operations carry tenant identity and site identity.

## Verification

Focused application tests are added but not executed here. PostgreSQL migration, transaction rollback, concurrent stale-revision requests, and cache-outbox behavior require integration verification in the composed Numou workspace. No test pass is claimed.
