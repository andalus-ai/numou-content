-- M19: site shutdown must invalidate every site-scoped public route.
-- Retain publication targets and history; stop hostname resolution and enqueue route invalidations.
CREATE FUNCTION content_enqueue_site_deactivation_cache_invalidation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.active = TRUE AND NEW.active = FALSE THEN
        INSERT INTO content_delivery_cache_outbox
            (tenant_id, event_id, content_id, old_slug, new_slug,
             old_revision_number, new_revision_number, reason, created_at,
             site_id, locale_tag)
        SELECT target.tenant_id, gen_random_uuid(), target.content_id,
               target.public_slug, NULL, target.published_revision_number, NULL,
               'UNPUBLISHED', clock_timestamp(), target.site_id, target.locale_tag
          FROM content_publication_target target
         WHERE target.tenant_id = NEW.tenant_id AND target.site_id = NEW.site_id;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_site_deactivation_cache_invalidation
AFTER UPDATE OF active ON content_site
FOR EACH ROW
WHEN (OLD.active = TRUE AND NEW.active = FALSE)
EXECUTE FUNCTION content_enqueue_site_deactivation_cache_invalidation();
