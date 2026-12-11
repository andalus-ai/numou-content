# M6 — Migration Integrity and Repository Guardrails

## Problem
The extracted repository contained two Flyway migrations at version V4: schema-bound content revisions and media management. Flyway requires a unique version for each migration; a duplicate prevents migration validation and application.

## Changes
- Preserve the existing schema-binding migration as V4.
- Sequence media management as V5, database invariant hardening as V6, and editorial workflow as V7.
- Add a CI guard that rejects duplicate Flyway versions and malformed migration filenames.
- Add repository-level engineering guidance for tenant isolation, immutable revisions, append-only migrations, and workflow ownership.

## Migration ordering
1. V1 content core
2. V2 content type schemas
3. V3 content lifecycle
4. V4 bind content revisions to schema
5. V5 content media management
6. V6 database invariant hardening
7. V7 editorial workflow

## Compatibility warning
This correction is appropriate before the extracted capability has been deployed against a persistent database. If any environment has already recorded either conflicting V4 migration in its Flyway schema history, do not rename applied migrations there. Reconcile the environment's migration history with a forward-only repair migration and a controlled release plan first.

## Verification
The workflow runs a migration filename/version uniqueness check on pushes and pull requests. Full Maven integration verification remains part of the composed Numou build while the parent and Document capability artifacts are external to this repository.
