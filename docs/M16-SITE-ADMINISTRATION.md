# M16 — Site administration and lifecycle

## Scope

M16 makes the site model introduced in M11 administrable without introducing website-specific policy. A site is a tenant-owned publishing boundary with a stable key and a mutable display name/default locale.

## Operations

- **Create:** authenticated host code supplies TenantId; the service validates a stable lowercase site key, display name, and normalized locale. The database enforces tenant/site identity and per-tenant site-key uniqueness.
- **Find/list:** all reads require TenantId. Listing is bounded to 1–100 rows and ordered by stable site key.
- **Update configuration:** only display name and default locale are mutable. Site ID, tenant ID, key, and creation timestamp remain immutable.
- **Deactivate:** terminal lifecycle transition. Deactivated sites cannot be reactivated. Existing publication targets, domain bindings, and editorial history are retained; public host resolution already requires the owning site to be active, so deactivation immediately stops delivery for all its hostnames.

## Security and adapter boundary

The application service does not accept a tenant from request payload policy; the HTTP/host adapter must derive TenantId from authenticated authorization context. Repository operations always include tenant_id, including reads, updates, and deactivation. Site keys are not authorization credentials and must not be treated as such.

## Migration

V14 adds database guards for immutable site identity, monotonic updated_at, and terminal deactivation. No existing site rows are rewritten. This migration is additive and follows V13's domain lifecycle migration.

## Verification

Focused tests cover tenant isolation, uniqueness, validation, configuration updates, bounded listing, and terminal deactivation. PostgreSQL integration and composed Maven verification remain required before release.
