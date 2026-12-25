# M14 — Scoped preview resolution

## Contract

M14 adds the site-scoped preview read path. A request supplies a host, requested locale and opaque preview token; it does not supply tenant, site, content or revision identifiers.

1. Resolve the host only through an active site with a verified hostname binding.
2. Resolve the token digest under the tenant derived from that host. The token repository persists only SHA-256 digests and excludes revoked or expired tokens.
3. Require a site-scoped grant. Generic tenant/revision grants (NULL site and locale) remain valid only for the legacy generic preview flow and are rejected here.
4. Require exact site and normalized locale equality between the grant and request.
5. Read the exact content ID and revision number carried by the grant. Never substitute the current revision or a published revision.
6. Resolve immutable translation rows in requested-locale, progressively less-specific, site-default order. If no translation exists, return the base revision's title/body; resolvedLocale is null for that base-revision fallback.

Invalid host, token, locale or scope mismatch returns an empty result so the endpoint need not disclose which credential check failed.

## Persistence

SitePreviewContentRepository is a read port. The PostgreSQL adapter joins the active tenant-owned site to the exact immutable content_revision row and uses a lateral ordered lookup for content_revision_translation. It does not require a publication target: preview is intended to inspect an unpublished revision.

## Security boundary

The application service assumes the host value passed to SiteDomainResolutionService has been obtained from a trusted HTTP adapter. Reverse-proxy forwarded-host headers must be validated by that adapter; callers must not be allowed to choose arbitrary tenant/site IDs. The raw token must not be logged. Token lookup is tenant-scoped and scope mismatch is intentionally indistinguishable from an invalid token.

## Compatibility

The existing generic PreviewTokenService.resolve(TenantId, token) contract remains unchanged. This new site-scoped service does not upgrade generic grants into site authority. Existing preview-token issuance, expiry, revocation and digest storage behavior are unchanged.

## Verification

Unit tests cover host-derived tenant resolution, exact revision selection, locale candidate propagation, generic-token rejection, site/locale mismatch and invalid host/token handling. PostgreSQL integration tests and the composed Numou Maven build remain required in the full workspace.
