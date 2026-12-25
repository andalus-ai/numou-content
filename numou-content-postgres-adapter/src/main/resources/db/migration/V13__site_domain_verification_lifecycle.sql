-- M15: operational lifecycle for globally reserved custom hostnames.
-- Existing verified domains remain active. Existing unverified rows remain pending
-- and can receive a fresh challenge through the rotatePending administration operation.
ALTER TABLE content_site_domain
    ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN verification_token_digest VARCHAR(44),
    ADD COLUMN verification_expires_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_content_site_domain_challenge_pair
        CHECK ((verification_token_digest IS NULL) = (verification_expires_at IS NULL)),
    ADD CONSTRAINT ck_content_site_domain_challenge_digest
        CHECK (verification_token_digest IS NULL OR verification_token_digest ~ '^[A-Za-z0-9+/]{43}=$');

CREATE INDEX ix_content_site_domain_pending
    ON content_site_domain (tenant_id, site_id, hostname, verification_expires_at)
    WHERE verified_at IS NULL AND active = TRUE;

-- A verified hostname is usable only while its binding and owning site are active.
-- The existing verified_at timestamp is retained as proof/audit history when deactivated.
CREATE OR REPLACE FUNCTION content_guard_site_domain_identity()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.tenant_id IS DISTINCT FROM OLD.tenant_id
       OR NEW.site_id IS DISTINCT FROM OLD.site_id
       OR NEW.hostname IS DISTINCT FROM OLD.hostname
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'site domain ownership identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF OLD.verified_at IS NOT NULL AND NEW.verified_at IS DISTINCT FROM OLD.verified_at THEN
        RAISE EXCEPTION 'site domain verification timestamp is immutable' USING ERRCODE = '55000';
    END IF;
    IF OLD.active = FALSE AND NEW.active = TRUE THEN
        RAISE EXCEPTION 'deactivated site domain bindings cannot be reactivated' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_site_domain_identity
    BEFORE UPDATE ON content_site_domain
    FOR EACH ROW EXECUTE FUNCTION content_guard_site_domain_identity();
