# M13 — Cursor-paginated public content collections

## Contract
Collections use the same verified-host boundary as single-item delivery. Tenant and site identifiers are never accepted from callers. A requested locale must have publication targets; translation payloads use exact locale → progressively less-specific locale → site default → base revision fallback.

## Ordering and cursor
- Stable order: `published_at DESC, content_id DESC`.
- Cursor is a versioned, opaque Base64url encoding of the exclusive tuple `(published_at, content_id)`.
- SQL applies the tuple boundary in the tenant/site/locale-scoped query. Offset pagination is not used.
- Host, tenant, site, and locale are re-resolved for every page; cursor contents are not authorization.
- Cursor version, timestamp, UUID, and maximum encoded length are validated.

## Bounds
- Page size is 1–100.
- Repository fetches at most page size + 1.
- Exclusive tuple comparison prevents duplicates across pages when publication timestamps collide.

## Compatibility
The SPI method has a fail-closed default implementation. Adapters that only support single-item delivery remain source-compatible but must implement the collection method before exposing it.

## Verification
Unit tests cover cursor round-trip/rejection, bounded page size, verified-host site derivation, and exclusive cursor propagation. PostgreSQL integration tests should verify tuple ordering for equal timestamps, tenant/site/locale isolation, and translation fallback in the composed Numou build.
