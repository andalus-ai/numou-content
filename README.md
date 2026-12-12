# Numou Content

Deployment-neutral Content Management capability for the Numou platform.

## Modules
- Domain — content identity, immutable revisions, schema-bound authoring, lifecycle, media and editorial invariants.
- SPI — persistence, authorization, document storage and optional workflow ports.
- Application — use cases, editorial review orchestration and durable outbox dispatch.
- PostgreSQL adapter — tenant-scoped persistence, Flyway migrations and outbox delivery.
- Document adapter — integration with the separately maintained Numou Document capability.

## Operational guarantees
- Tenant identity is part of persistence keys and repository operations.
- Content revisions and editorial history are immutable; editorial decisions are bound to an exact revision.
- External workflow calls are dispatched after commit through a lease-based outbox. Delivery is at-least-once; workflow adapters must deduplicate by event identity.
- The editorial outbox exposes a tenant-scoped health summary (due pending, leased, dead-lettered and oldest pending age) without returning event payloads.
- Approved content can be scheduled against an exact revision; due publication and durable `CONTENT_PUBLISHED` event creation commit atomically.
- Public delivery resolves tenant-scoped slugs only for published entries and reads the exact revision captured at publication; draft revisions cannot leak into public responses.
- Public responses expose a stable SHA-256 ETag for conditional HTTP caching; rendering and HTML sanitization remain host responsibilities.
- Gamelan remains an optional orchestration adapter; the CMS remains authoritative for editorial decisions.

## Build topology
The root Maven project currently inherits tech.kayys.numou:numou-framework:0.1.0-SNAPSHOT from the sibling ../core/framework/pom.xml. The Document adapter also consumes the separately built numou-document-application artifact. Build this repository from the composed Numou checkout until the parent and cross-capability artifacts are available from a versioned artifact repository. Do not treat a standalone build as verified until that dependency topology is resolved.

See AGENTS.md for repository engineering rules and docs/ for milestone decisions.
