# M21 — Publication Actor Context and Audit Integration

## Purpose

M20 introduced immutable publication-history facts whose actor and correlation fields are read by PostgreSQL triggers from transaction-local settings. M21 wires the publication-target write boundary to those settings.

## Application contract

`PublicationActorContext` carries an optional actor identifier (maximum 200 characters) and correlation identifier (maximum 128 characters). The application service exposes attribution-aware overloads for publish, replace, and unpublish. Existing overloads remain source-compatible and intentionally execute with empty audit attribution.

The context is trusted infrastructure data. HTTP/API adapters must derive actor identity from the authenticated principal and correlation identity from trusted tracing/request middleware. Never bind either value directly from an untrusted request body or query parameter. Scheduled/system jobs may omit the actor and provide a trusted job correlation identifier.

## PostgreSQL transaction contract

Each publish, replace, and unpublish operation sets both `app.actor_id` and `app.correlation_id` with `set_config(..., true)` immediately after opening its transaction and before any target mutation. Missing values are written as empty strings, not left untouched. The `true` argument makes each setting transaction-local; commit/rollback restores the prior session state and prevents pooled-connection attribution leakage.

The existing target mutation, M20 history triggers, and cache invalidation triggers execute on the same connection and transaction. A failed mutation or trigger therefore rolls back the route, audit fact, and outbox effects together.

## Compatibility and limits

- Existing repository implementations continue to compile through default attribution-aware SPI methods.
- The PostgreSQL adapter overrides those methods and persists the context transactionally.
- Calls through legacy overloads deliberately clear both audit settings for that transaction.
- Other writers of `content_publication_target` must establish their own trusted transaction-local context if attribution is required; absent context remains nullable in history.
- This does not authenticate actors. Authentication and trusted context construction remain the responsibility of the application/API integration boundary.

## Verification

Application tests cover context propagation through publish/replace/unpublish and reject blank or oversized identifiers. PostgreSQL integration tests should additionally assert trigger attribution, rollback atomicity, and connection-pool reuse with distinct contexts followed by an unattributed write. Full Maven/PostgreSQL execution requires the composed Numou workspace and its separately built Document artifact.
