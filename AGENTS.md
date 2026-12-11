# Repository guidance

## Scope
- Keep this repository a deployment-neutral Content/CMS capability.
- Do not introduce application-specific website, commerce, support, or marketing policy into the content domain.
- Preserve tenant isolation, immutable content revisions, schema-version binding, and exact-revision editorial decisions.
- Keep Gamelan orchestration behind the workflow SPI; CMS remains authoritative for editorial decisions.

## Engineering rules
- Follow the existing Maven module boundaries: domain, SPI, application, PostgreSQL adapter, and document adapter.
- Put business invariants in the domain and enforce critical persistence invariants in PostgreSQL.
- Every tenant-owned query and key must include tenant identity.
- External calls must happen outside database transactions and use durable outbox delivery.
- Migrations are append-only once released. Never renumber a migration that may have been applied in an environment.
- Migration versions must be unique and monotonically increasing. CI must reject duplicate versions.
- Add focused unit and PostgreSQL integration tests for behavior changes.
- Do not claim a build or test passed unless its workflow result is available.

## Verification
- Check migration filename/version uniqueness.
- Run the relevant Maven module tests in the composed Numou build until this repository has a self-contained parent and dependency resolution.
- Keep PRs milestone-sized; do not split one milestone into many tiny PRs.
