# M8 — Scheduled publishing

## Scope
M8 adds revision-bound scheduling for approved content and a bounded due-publication worker operation. It does not add an HTTP framework or assume a particular host application's authorization model.

## State and concurrency rules
- Only APPROVED content can be scheduled.
- Scheduling uses tenant ID, content ID, and expected current revision in one compare-and-set update.
- Publication time must be strictly later than the injected application clock.
- Cancellation is allowed only while the content remains SCHEDULED.
- Due work is claimed with PostgreSQL row locks and SKIP LOCKED, so concurrent workers do not publish the same row.
- The content status transition to PUBLISHED and the immutable CONTENT_PUBLISHED outbox insert commit in one database transaction.
- The event identifies the exact content revision. Downstream delivery must be idempotent by event ID.

## Host integration
The host must derive TenantId from its authenticated tenant context and authorize scheduling/cancellation before calling the application service. A scheduler invokes publishDue with a bounded batch size. A separate relay can deliver content_publishing_outbox records to the platform event bus after commit. Public read endpoints must resolve tenant/site scope before querying published content; draft and scheduled content must never be exposed by a public adapter.

## Operational notes
The outbox is durable dispatch intent, not proof of downstream delivery. Delivery retries, leases, dead-letter inspection and metrics are follow-up relay work. Do not call an external event bus inside the publication database transaction.

## Verification
Application tests cover tenant and revision propagation, future-time validation, stale scheduling rejection, and batch limits. Full Maven/PostgreSQL execution remains unverified in this extracted repository because the root build depends on the sibling framework parent and the separately built Document application artifact.
