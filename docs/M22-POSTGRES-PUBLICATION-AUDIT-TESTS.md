# M22 — PostgreSQL Publication Audit Integration Tests

## Scope

M22 adds opt-in PostgreSQL integration coverage for the M20 append-only publication history and M21 transaction-local actor attribution. It extends the existing `CONTENT_TEST_JDBC_URL` integration fixture to apply the complete V1–V18 migration chain before exercising site publication behavior.

## Covered behavior

- Publish and unpublish triggers persist the expected action, actor ID, and correlation ID.
- System-job attribution can carry a correlation ID while leaving actor ID null.
- Publication-history reads remain tenant/content/site/locale scoped through `PostgresPublicationHistoryRepository`.
- UPDATE and DELETE attempts against publication history are rejected by the database append-only triggers.
- A deliberately failing history trigger aborts publication; the route and history fact both roll back.
- `set_config(..., true)` audit values do not survive transaction commit or rollback on a reused JDBC connection.

## Running

Use an isolated PostgreSQL database and set:

- `CONTENT_TEST_JDBC_URL`
- `CONTENT_TEST_DB_USER` (optional; defaults to `postgres`)
- `CONTENT_TEST_DB_PASSWORD` (optional; defaults to `postgres`)

The integration test class skips when `CONTENT_TEST_JDBC_URL` is absent. The database must be empty because the fixture applies migrations directly rather than using Flyway's schema history table. Do not point this test at a shared or production database.

## Remaining verification

The connection-local test verifies PostgreSQL transaction-local setting reset on the same JDBC connection. A production pool-specific test should additionally run the adapter through the actual configured pool implementation and assert that a connection reused after an attributed operation cannot expose stale audit context. Full Maven execution also requires the composed Numou workspace and separately built Document artifact described in the repository build topology.
