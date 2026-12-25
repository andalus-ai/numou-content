# M15 — Site domain administration and verification

## Scope

M15 adds the operational lifecycle needed to safely bind custom hostnames to a tenant-owned content site. It does not add website-specific policy, HTTP routing, TLS provisioning, or DNS-provider integrations.

## Registration and proof of control

1. An authenticated host adapter supplies the tenant identity and site ID from its authorization context.
2. The application normalizes the hostname and reserves it globally in `content_site_domain`.
3. It generates a 256-bit random challenge and returns the one-time TXT value and record name:
   `_numou-content-challenge.<hostname>`.
4. Only the SHA-256 digest and expiry are persisted. The plaintext challenge is returned once and must not be logged.
5. Verification reads the current unexpired challenge, resolves TXT records through the injected DNS resolver outside a database transaction, and compares candidate values using a constant-time digest comparison.
6. A compare-and-set update marks the binding verified only if the same challenge is still current and unexpired. Time is checked again after DNS resolution so slow DNS lookups cannot extend the challenge lifetime.

Challenge TTL is bounded to 60 seconds–24 hours. Pending challenges can be rotated without releasing the globally reserved hostname; a rotated challenge invalidates the previous TXT value. A hostname remains reserved even after deactivation to prevent another tenant from claiming a hostname while an old binding is merely disabled. Ownership transfer requires a separate explicit administrative process.

## Deactivation and public routing

Deactivation is tenant/site/hostname-scoped, clears any pending challenge, and retains the row and `verified_at` audit timestamp. Public host resolution requires both `domain.active = TRUE` and `domain.verified_at IS NOT NULL`; it also requires `site.active = TRUE`.

## Adapter boundaries

- DNS TXT resolution is an SPI port. The application performs the network lookup before the compare-and-set write; it does not hold a database transaction open during DNS.
- The HTTP adapter must derive TenantId from authenticated authorization context and must validate trusted proxy/forwarded-host headers before calling site services.
- The persistence adapter must enforce the global hostname unique constraint and tenant/site foreign key.
- A DNS resolver should return TXT character strings after protocol-level chunk concatenation and should use bounded timeouts.

## Migration and compatibility

V13 is additive. Existing verified domain bindings remain active. Existing unverified bindings have no challenge digest and can be issued a challenge through `rotateChallenge`; they remain reserved to their existing tenant/site. Deactivated bindings also remain reserved and cannot be silently reassigned.

## Verification

Focused application tests cover challenge generation, normalized hostnames, DNS mismatch, successful proof, challenge rotation, expiry, deactivation, and stale-challenge rejection. PostgreSQL integration verification must exercise uniqueness, tenant/site scoping, and the active/verified resolver predicate in the composed Numou build.
