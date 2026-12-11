# Numou Content

Deployment-neutral content management and editorial foundation for the Numou platform.

## Capabilities
- Tenant-scoped content items with immutable, schema-bound revisions.
- Versioned content-type schemas and lifecycle transitions.
- Revision-bound media references and document-service integration.
- Editorial review policies, immutable decisions/comments, and durable workflow outbox.

CMS owns content and editorial policy. External workflow engines such as Gamelan coordinate work but do not authorize reviewers or approve content.

## Modules
| Module | Responsibility |
| --- | --- |
| `numou-content-domain` | Content, revision, schema, lifecycle, editorial, and media domain |
| `numou-content-spi` | Persistence, authorization, document, and workflow ports |
| `numou-content-application` | Use cases and outbox dispatch |
| `numou-content-postgres-adapter` | PostgreSQL persistence and Flyway migrations |
| `numou-content-document-adapter` | Integration with the separate Document capability |

## Repository status
The module POM currently inherits the Numou framework parent through a sibling checkout at `../core/framework/pom.xml`, and the document adapter consumes the separately built `numou-document-application` artifact. Use the composed Numou build until standalone dependency publication is completed.

## Engineering guidance
See [AGENTS.md](AGENTS.md) and the milestone notes in [docs](docs/).
