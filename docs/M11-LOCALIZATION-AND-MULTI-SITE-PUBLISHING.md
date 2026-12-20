# M11 — Localization and multi-site publishing foundation

## Scope

M11 introduces the persistence model needed for one content item to be published to multiple sites and locales without overloading the legacy M9 `content_entry.public_slug` projection.

The V11 migration is additive and introduces:

- `content_site`: tenant-owned site identity, key, default locale, and activation state.
- `content_site_domain`: verified host aliases with globally unique normalized hostnames. A host must resolve to exactly one tenant/site.
- `content_revision_translation`: locale-specific title/body content bound to an immutable content revision.
- `content_publication_target`: one pinned published revision and slug per tenant/content/site/locale.
- Optional site/locale scope on preview-token records. Existing preview grants remain valid with both fields NULL.

## Invariants

1. Every new table includes tenant identity in its primary/foreign keys.
2. A site belongs to exactly one tenant. Site keys are unique within that tenant.
3. A hostname is globally unique; unverified hostnames must not be used for public routing.
4. Locale tags are stored in lowercase normalized BCP-47-like syntax. The application must canonicalize input before persistence and should validate full BCP-47 semantics at its boundary.
5. Translation rows are tied to an exact immutable content revision. Updating a translation means inserting a new content revision and its translations, not mutating an existing revision's translation.
6. A publication target is unique per content/site/locale and pins one exact revision.
7. A public route is unique within tenant/site/locale. The same slug may be used by another site or locale.
8. Published route identity is immutable. Moving a slug or revision requires an explicit route replacement so the old route can be invalidated.
9. Preview site and locale are either both absent (legacy generic preview) or both present. A site-scoped preview must still be authorized by the host's trusted tenant/site routing context.

## Locale fallback contract

The public route itself is resolved by the requested locale's publication target (the route slug is locale/site-specific). Once that target is found, the application resolves its content payload in this order:

1. Exact requested locale (for example `id-id`).
2. Parent language (for example `id`).
3. The site's configured default locale.
4. The base revision title/body only when no translation exists for any candidate.

Do not silently mix title and body from different locale rows. A translation is a complete title/body pair. Return the resolved locale in delivery metadata so clients can distinguish an exact match from fallback.

## Trusted site routing

The host adapter must normalize the incoming hostname, resolve only a verified `content_site_domain` row, and derive tenant/site IDs from that trusted result. Never accept tenant ID or site ID from an untrusted query parameter, request body, or forwarded host header without a trusted proxy boundary.

A site being active is not equivalent to a domain being verified. Public delivery must require both an active site and a verified hostname.

## Public delivery and cache keys

The intended public lookup key is:

`(tenant_id, site_id, locale_tag, public_slug)`

A cache key must include all four dimensions. Locale fallback must not collapse cache keys: cache the requested locale separately and include the resolved locale/revision in the cached representation or validator.

The M11 runtime adds verified-host resolution and a site/locale-aware public read port. Tenant and site IDs are derived from the verified hostname lookup, not caller parameters. The repository requires a publication target for the requested route locale, then resolves the translated payload through exact locale, parent language, and site default before falling back to the base revision. The resolved locale is returned with the response and included in its strong ETag. The legacy M9 tenant/slug endpoint remains supported. Cursor-paginated collections, site/domain administration use cases, target-aware cache outbox delivery, and site/locale-bound preview resolution remain follow-up work.

## Migration / rollout

- V11 is additive; it does not rewrite V1–V10.
- Existing M9 publications remain available through `content_entry.public_slug`.
- Create sites and verify their domains before creating publication targets.
- Backfill/seed site-specific targets explicitly; do not infer a site's identity from a tenant alone.
- If V10 preview-token storage has already been deployed, V11 adds nullable scope columns without invalidating existing token rows.
- Apply V11 only after V9 and V10 have been applied successfully.

## Verification

The migration must be validated against PostgreSQL as part of the composed Numou build. This extracted repository still relies on the sibling framework parent and the separately built Document artifact; a standalone Maven/PostgreSQL test result must not be claimed until those dependencies are available.
