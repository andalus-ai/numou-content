# M7 — Editorial outbox observability

## Scope
M7 adds a read-only operational summary for the editorial workflow outbox. The summary is tenant-scoped and intentionally excludes event payloads, reviewer identities, and content bodies.

## Contract
- pending: available, non-terminal events without an active lease at the supplied instant.
- leased: non-terminal events whose lease is still active at the supplied instant.
- deadLettered: terminal events retained for operator inspection.
- oldestPendingAt: creation time of the oldest non-terminal event, including delayed or currently leased work, so operators can detect queue age.

The PostgreSQL adapter always filters by tenant_id; callers must supply the tenant derived from their authenticated request context. Do not add an unscoped/global endpoint to this capability.

## Integration
EditorialOutboxHealthService accepts a TenantId and uses an injected Clock, making snapshots deterministic in tests. Runtime/API adapters should authorize operational visibility before invoking the service and may expose these fields as metrics or a protected health endpoint. Do not expose raw last_error or payload values in a general metrics endpoint.

## Verification
- Application unit tests cover tenant propagation, deterministic time, and count validation.
- PostgreSQL implementation uses one aggregate query and a mandatory tenant predicate.
- Full composed Maven/PostgreSQL verification remains dependent on the Numou framework parent and separately built Document application artifact; this PR does not claim those tests ran.
