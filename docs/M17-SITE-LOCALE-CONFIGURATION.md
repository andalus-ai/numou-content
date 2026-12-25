# M17 — Site locale and publishing configuration

## Boundary
M17 makes the enabled locale set explicit site configuration. It does not conflate:
- Supported locales (content_site_locale): which locales a site is configured to serve.
- Translations (content_revision_translation): immutable localized content attached to an exact revision.
- Publication targets (content_publication_target): locale-specific public routes pinned to a revision.

A locale can be enabled before translations or publication routes exist.

## Lifecycle
- A site's configured default locale is automatically enabled when the site is created.
- Existing sites are backfilled with their current default locale.
- Additional locales can be enabled without creating translations or routes.
- The default locale can only be changed to an enabled locale.
- A locale cannot be retired while it is the default or has any publication target. Published routes and history are not silently removed.
- Locale rows are retained and retired (active=false); they are never deleted or silently re-enabled. A retired locale requires a separate explicit reactivation workflow.
- New publication targets require an active site and enabled locale at the database boundary.

All repository operations include tenant and site identity. Locale input is normalized through the existing locale policy. The database checks normalized locale syntax; full BCP-47 validation remains an application-boundary concern.

## Concurrency and integrity
Database triggers serialize locale retirement and publication-target creation on the owning content_site row. This closes the race where a locale could be retired between an application pre-check and target insertion. The default-locale guard prevents switching a site to an unsupported locale. Retirement checks both the current default and retained publication targets.

## Rollout
V15 is additive. Existing sites are backfilled before triggers are installed. New site creation seeds its default locale through a trigger, so the M16 site creation API remains compatible. No existing translations or publication targets are rewritten.

## Verification
Focused application tests and PostgreSQL migration/integration verification should run in the composed Numou workspace. The extracted repository depends on the sibling framework parent and the separately built Document artifact; no standalone build or database test pass is claimed here.
