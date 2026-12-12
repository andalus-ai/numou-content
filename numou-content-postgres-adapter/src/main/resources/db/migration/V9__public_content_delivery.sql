-- M9: pin public reads to the exact revision that was published.
ALTER TABLE content_entry
    ADD COLUMN published_revision_number INTEGER,
    ADD COLUMN public_slug VARCHAR(500);

-- Preserve existing published rows. Resolve duplicate published slugs before rollout.
UPDATE content_entry entry
   SET published_revision_number = entry.current_revision,
       public_slug = revision.slug,
       published_at = COALESCE(entry.published_at, entry.updated_at)
  FROM content_revision revision
 WHERE entry.tenant_id = revision.tenant_id
   AND entry.content_id = revision.content_id
   AND entry.current_revision = revision.revision_number
   AND entry.status = 'PUBLISHED';

ALTER TABLE content_entry
    ADD CONSTRAINT fk_content_entry_published_revision
        FOREIGN KEY (tenant_id, content_id, published_revision_number)
        REFERENCES content_revision (tenant_id, content_id, revision_number) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_content_entry_published_snapshot
        CHECK ((published_revision_number IS NULL) = (public_slug IS NULL)),
    ADD CONSTRAINT ck_content_entry_publication_timestamp
        CHECK (published_revision_number IS NULL OR published_at IS NOT NULL),
    ADD CONSTRAINT ck_content_entry_published_has_snapshot
        CHECK (status <> 'PUBLISHED' OR published_revision_number IS NOT NULL);

CREATE UNIQUE INDEX uq_content_entry_tenant_public_slug
    ON content_entry (tenant_id, public_slug)
    WHERE status = 'PUBLISHED' AND public_slug IS NOT NULL;
CREATE INDEX ix_content_entry_public_lookup
    ON content_entry (tenant_id, public_slug)
    WHERE status = 'PUBLISHED' AND published_revision_number IS NOT NULL;
