-- M10: revocable, expiring preview credentials and transactional cache invalidation intent.
CREATE TABLE content_preview_token (
    tenant_id UUID NOT NULL,
    token_id UUID NOT NULL,
    token_digest VARCHAR(64) NOT NULL,
    content_id UUID NOT NULL,
    revision_number INTEGER NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    PRIMARY KEY (tenant_id, token_id),
    CONSTRAINT uq_content_preview_token_digest UNIQUE (tenant_id, token_digest),
    CONSTRAINT fk_content_preview_token_revision
        FOREIGN KEY (tenant_id, content_id, revision_number)
        REFERENCES content_revision (tenant_id, content_id, revision_number) ON DELETE RESTRICT,
    CONSTRAINT ck_content_preview_token_expiry CHECK (expires_at > created_at),
    CONSTRAINT ck_content_preview_token_revocation CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);
CREATE INDEX ix_content_preview_token_active
    ON content_preview_token (tenant_id, token_digest, expires_at)
    WHERE revoked_at IS NULL;

CREATE OR REPLACE FUNCTION content_reject_preview_token_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.tenant_id IS DISTINCT FROM OLD.tenant_id
       OR NEW.token_id IS DISTINCT FROM OLD.token_id
       OR NEW.token_digest IS DISTINCT FROM OLD.token_digest
       OR NEW.content_id IS DISTINCT FROM OLD.content_id
       OR NEW.revision_number IS DISTINCT FROM OLD.revision_number
       OR NEW.expires_at IS DISTINCT FROM OLD.expires_at
       OR NEW.created_at IS DISTINCT FROM OLD.created_at
       OR (OLD.revoked_at IS NOT NULL AND NEW.revoked_at IS DISTINCT FROM OLD.revoked_at) THEN
        RAISE EXCEPTION 'preview token identity is immutable and revocation is terminal'
            USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_content_preview_token_guard
BEFORE UPDATE ON content_preview_token
FOR EACH ROW EXECUTE FUNCTION content_reject_preview_token_mutation();

CREATE TABLE content_delivery_cache_outbox (
    tenant_id UUID NOT NULL,
    event_id UUID NOT NULL,
    content_id UUID NOT NULL,
    old_slug VARCHAR(500),
    new_slug VARCHAR(500),
    old_revision_number INTEGER,
    new_revision_number INTEGER,
    reason VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    delivered_at TIMESTAMPTZ,
    available_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    lease_owner UUID,
    lease_until TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(2000),
    dead_lettered_at TIMESTAMPTZ,
    PRIMARY KEY (tenant_id, event_id),
    CONSTRAINT fk_content_delivery_cache_entry
        FOREIGN KEY (tenant_id, content_id)
        REFERENCES content_entry (tenant_id, content_id) ON DELETE RESTRICT,
    CONSTRAINT ck_content_delivery_cache_reason
        CHECK (reason IN ('PUBLISHED', 'UNPUBLISHED', 'SNAPSHOT_CHANGED')),
    CONSTRAINT ck_content_delivery_cache_attempts CHECK (attempts >= 0),
    CONSTRAINT ck_content_delivery_cache_lease_pair CHECK ((lease_owner IS NULL) = (lease_until IS NULL)),
    CONSTRAINT ck_content_delivery_cache_terminal CHECK ((delivered_at IS NULL AND dead_lettered_at IS NULL) OR lease_owner IS NULL),
    CONSTRAINT ck_content_delivery_cache_outcome CHECK (delivered_at IS NULL OR dead_lettered_at IS NULL)
);
CREATE INDEX ix_content_delivery_cache_pending
    ON content_delivery_cache_outbox (available_at, created_at, event_id)
    WHERE delivered_at IS NULL AND dead_lettered_at IS NULL;

CREATE OR REPLACE FUNCTION content_enqueue_delivery_cache_invalidation()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    reason_value VARCHAR(32);
BEGIN
    IF (OLD.status = 'PUBLISHED' OR NEW.status = 'PUBLISHED')
       AND (OLD.status IS DISTINCT FROM NEW.status
            OR OLD.public_slug IS DISTINCT FROM NEW.public_slug
            OR OLD.published_revision_number IS DISTINCT FROM NEW.published_revision_number) THEN
        reason_value := CASE
            WHEN NEW.status = 'PUBLISHED' THEN
                CASE WHEN OLD.status = 'PUBLISHED' THEN 'SNAPSHOT_CHANGED' ELSE 'PUBLISHED' END
            WHEN OLD.status = 'PUBLISHED' THEN 'UNPUBLISHED'
            ELSE 'SNAPSHOT_CHANGED'
        END;
        INSERT INTO content_delivery_cache_outbox
            (tenant_id,event_id,content_id,old_slug,new_slug,old_revision_number,new_revision_number,reason,created_at)
        VALUES
            (NEW.tenant_id,gen_random_uuid(),NEW.content_id,OLD.public_slug,NEW.public_slug,
             OLD.published_revision_number,NEW.published_revision_number,reason_value,now());
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_content_delivery_cache_invalidation
AFTER UPDATE ON content_entry
FOR EACH ROW EXECUTE FUNCTION content_enqueue_delivery_cache_invalidation();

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
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'cache invalidation event identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF OLD.delivered_at IS NOT NULL OR OLD.dead_lettered_at IS NOT NULL OR NEW.attempts < OLD.attempts THEN
        RAISE EXCEPTION 'delivered cache invalidation events are terminal' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_content_delivery_cache_outbox_guard
BEFORE UPDATE ON content_delivery_cache_outbox
FOR EACH ROW EXECUTE FUNCTION content_guard_delivery_cache_outbox_update();
