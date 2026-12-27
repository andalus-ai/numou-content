-- M20: append-only publication history for site/locale routes.
-- Actor and correlation metadata are supplied by trusted request/job middleware using
-- transaction-local PostgreSQL settings app.actor_id and app.correlation_id.
CREATE TABLE content_publication_history (
    tenant_id UUID NOT NULL,
    event_id UUID NOT NULL,
    content_id UUID NOT NULL,
    site_id UUID NOT NULL,
    locale_tag VARCHAR(35) NOT NULL,
    action VARCHAR(16) NOT NULL,
    published_revision_number INTEGER NOT NULL,
    public_slug VARCHAR(500) NOT NULL,
    actor_id VARCHAR(200),
    correlation_id VARCHAR(128),
    occurred_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (tenant_id, event_id),
    CONSTRAINT fk_content_publication_history_entry
        FOREIGN KEY (tenant_id, content_id) REFERENCES content_entry(tenant_id, content_id) ON DELETE RESTRICT,
    CONSTRAINT fk_content_publication_history_site
        FOREIGN KEY (tenant_id, site_id) REFERENCES content_site(tenant_id, site_id) ON DELETE RESTRICT,
    CONSTRAINT ck_content_publication_history_action CHECK (action IN ('PUBLISHED', 'UNPUBLISHED')),
    CONSTRAINT ck_content_publication_history_revision CHECK (published_revision_number > 0),
    CONSTRAINT ck_content_publication_history_locale CHECK (
        locale_tag = lower(locale_tag) AND locale_tag ~ '^[a-z0-9]{2,8}(-[a-z0-9]{1,8})*$'
    ),
    CONSTRAINT ck_content_publication_history_actor CHECK (actor_id IS NULL OR length(btrim(actor_id)) > 0),
    CONSTRAINT ck_content_publication_history_correlation CHECK (correlation_id IS NULL OR length(btrim(correlation_id)) > 0)
);

CREATE INDEX ix_content_publication_history_target
    ON content_publication_history
       (tenant_id, site_id, content_id, locale_tag, occurred_at DESC, event_id DESC);
CREATE INDEX ix_content_publication_history_site
    ON content_publication_history
       (tenant_id, site_id, occurred_at DESC, event_id DESC);

CREATE FUNCTION content_record_publication_history()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE target RECORD;
DECLARE action_value VARCHAR(16);
BEGIN
    IF TG_OP = 'INSERT' THEN
        target := NEW;
        action_value := 'PUBLISHED';
    ELSE
        target := OLD;
        action_value := 'UNPUBLISHED';
    END IF;

    INSERT INTO content_publication_history
        (tenant_id, event_id, content_id, site_id, locale_tag, action,
         published_revision_number, public_slug, actor_id, correlation_id, occurred_at)
    VALUES
        (target.tenant_id, gen_random_uuid(), target.content_id, target.site_id,
         target.locale_tag, action_value, target.published_revision_number,
         target.public_slug,
         NULLIF(current_setting('app.actor_id', TRUE), ''),
         NULLIF(current_setting('app.correlation_id', TRUE), ''),
         clock_timestamp());

    IF TG_OP = 'DELETE' THEN RETURN OLD; END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_publication_history_insert
    AFTER INSERT ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION content_record_publication_history();
CREATE TRIGGER trg_content_publication_history_delete
    AFTER DELETE ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION content_record_publication_history();

CREATE FUNCTION content_reject_publication_history_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'publication history is append-only' USING ERRCODE = '55000';
END;
$$;
CREATE TRIGGER trg_content_publication_history_no_update
    BEFORE UPDATE ON content_publication_history
    FOR EACH ROW EXECUTE FUNCTION content_reject_publication_history_mutation();
CREATE TRIGGER trg_content_publication_history_no_delete
    BEFORE DELETE ON content_publication_history
    FOR EACH ROW EXECUTE FUNCTION content_reject_publication_history_mutation();
