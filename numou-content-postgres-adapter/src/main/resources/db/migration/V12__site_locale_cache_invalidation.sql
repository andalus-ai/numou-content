-- M12: make cache invalidation addressable by the full public route key.
-- Legacy M9 events retain NULL site/locale and continue to invalidate legacy keys.
ALTER TABLE content_delivery_cache_outbox
    ADD COLUMN site_id UUID,
    ADD COLUMN locale_tag VARCHAR(35),
    ADD CONSTRAINT fk_content_delivery_cache_site
        FOREIGN KEY (tenant_id, site_id)
        REFERENCES content_site (tenant_id, site_id) ON DELETE RESTRICT,
    ADD CONSTRAINT ck_content_delivery_cache_site_locale_pair
        CHECK ((site_id IS NULL) = (locale_tag IS NULL)),
    ADD CONSTRAINT ck_content_delivery_cache_locale
        CHECK (locale_tag IS NULL OR (
            locale_tag = lower(locale_tag)
            AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
        ));

CREATE INDEX ix_content_delivery_cache_site_route
    ON content_delivery_cache_outbox (tenant_id, site_id, locale_tag, created_at, event_id)
    WHERE site_id IS NOT NULL AND delivered_at IS NULL AND dead_lettered_at IS NULL;

-- Extend the immutable event guard to cover the new route dimensions.
CREATE OR REPLACE FUNCTION content_guard_delivery_cache_outbox_update()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.tenant_id IS DISTINCT FROM OLD.tenant_id
       OR NEW.event_id IS DISTINCT FROM OLD.event_id
       OR NEW.content_id IS DISTINCT FROM OLD.content_id
       OR NEW.old_slug IS DISTINCT FROM OLD.old_slug
       OR NEW.new_slug IS DISTINCT FROM OLD.new_slug
       OR NEW.old_revision_number IS DISTINCT FROM OLD.old_revision_number
       OR NEW.new_revision_number IS DISTINCT FROM OLD.new_revision_number
       OR NEW.reason IS DISTINCT FROM OLD.reason
       OR NEW.created_at IS DISTINCT FROM OLD.created_at
       OR NEW.site_id IS DISTINCT FROM OLD.site_id
       OR NEW.locale_tag IS DISTINCT FROM OLD.locale_tag THEN
        RAISE EXCEPTION 'cache invalidation event identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF OLD.delivered_at IS NOT NULL OR OLD.dead_lettered_at IS NOT NULL OR NEW.attempts < OLD.attempts THEN
        RAISE EXCEPTION 'delivered cache invalidation events are terminal' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;

-- Publication targets have immutable route identity. Insert and delete therefore
-- represent publish and unpublish operations; emit one event per target operation.
CREATE OR REPLACE FUNCTION content_enqueue_site_delivery_cache_invalidation()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    target RECORD;
    reason_value VARCHAR(32);
BEGIN
    IF TG_OP = 'INSERT' THEN
        target := NEW;
        reason_value := 'PUBLISHED';
    ELSE
        target := OLD;
        reason_value := 'UNPUBLISHED';
    END IF;

    INSERT INTO content_delivery_cache_outbox
        (tenant_id,event_id,content_id,old_slug,new_slug,
         old_revision_number,new_revision_number,reason,created_at,site_id,locale_tag)
    VALUES
        (target.tenant_id,gen_random_uuid(),target.content_id,
         CASE WHEN TG_OP = 'DELETE' THEN target.public_slug ELSE NULL END,
         CASE WHEN TG_OP = 'INSERT' THEN target.public_slug ELSE NULL END,
         CASE WHEN TG_OP = 'DELETE' THEN target.published_revision_number ELSE NULL END,
         CASE WHEN TG_OP = 'INSERT' THEN target.published_revision_number ELSE NULL END,
         reason_value,clock_timestamp(),target.site_id,target.locale_tag);

    IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_site_delivery_cache_insert
    AFTER INSERT ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION content_enqueue_site_delivery_cache_invalidation();
CREATE TRIGGER trg_content_site_delivery_cache_delete
    AFTER DELETE ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION content_enqueue_site_delivery_cache_invalidation();
