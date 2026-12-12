-- M8: schedule approved content and record publication intent transactionally.
ALTER TABLE content_entry
    ADD COLUMN scheduled_at TIMESTAMPTZ,
    ADD COLUMN published_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_content_entry_schedule_state
        CHECK ((status = 'SCHEDULED') = (scheduled_at IS NOT NULL));

CREATE INDEX ix_content_entry_due_publication
    ON content_entry (scheduled_at, tenant_id, content_id)
    WHERE status = 'SCHEDULED';

CREATE TABLE content_publishing_outbox (
    tenant_id UUID NOT NULL,
    event_id UUID NOT NULL,
    content_id UUID NOT NULL,
    revision_number INTEGER NOT NULL,
    event_type VARCHAR(48) NOT NULL,
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    delivered_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(2000),
    PRIMARY KEY (tenant_id, event_id),
    CONSTRAINT fk_content_publishing_outbox_revision
        FOREIGN KEY (tenant_id, content_id, revision_number)
        REFERENCES content_revision (tenant_id, content_id, revision_number) ON DELETE RESTRICT,
    CONSTRAINT uq_content_publishing_event
        UNIQUE (tenant_id, content_id, revision_number, event_type),
    CONSTRAINT ck_content_publishing_event_type
        CHECK (event_type IN ('CONTENT_PUBLISHED')),
    CONSTRAINT ck_content_publishing_attempts CHECK (attempts >= 0)
);

CREATE INDEX ix_content_publishing_outbox_pending
    ON content_publishing_outbox (created_at, event_id)
    WHERE delivered_at IS NULL;

CREATE OR REPLACE FUNCTION content_reject_publishing_outbox_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.tenant_id IS DISTINCT FROM OLD.tenant_id
       OR NEW.event_id IS DISTINCT FROM OLD.event_id
       OR NEW.content_id IS DISTINCT FROM OLD.content_id
       OR NEW.revision_number IS DISTINCT FROM OLD.revision_number
       OR NEW.event_type IS DISTINCT FROM OLD.event_type
       OR NEW.payload IS DISTINCT FROM OLD.payload
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'publishing outbox event identity and payload are immutable'
            USING ERRCODE = '55000';
    END IF;
    IF OLD.delivered_at IS NOT NULL OR NEW.attempts < OLD.attempts THEN
        RAISE EXCEPTION 'delivered publishing events are terminal and attempts cannot decrease'
            USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_publishing_outbox_guard
BEFORE UPDATE ON content_publishing_outbox
FOR EACH ROW EXECUTE FUNCTION content_reject_publishing_outbox_mutation();
