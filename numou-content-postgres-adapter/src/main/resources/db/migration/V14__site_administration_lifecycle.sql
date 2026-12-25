-- M16: make site identity immutable and deactivation terminal.
CREATE OR REPLACE FUNCTION content_guard_site_identity()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.tenant_id IS DISTINCT FROM OLD.tenant_id
       OR NEW.site_id IS DISTINCT FROM OLD.site_id
       OR NEW.site_key IS DISTINCT FROM OLD.site_key
       OR NEW.created_at IS DISTINCT FROM OLD.created_at THEN
        RAISE EXCEPTION 'content site identity is immutable' USING ERRCODE = '55000';
    END IF;
    IF OLD.active = FALSE AND NEW.active = TRUE THEN
        RAISE EXCEPTION 'deactivated content sites cannot be reactivated' USING ERRCODE = '55000';
    END IF;
    IF NEW.updated_at < OLD.updated_at THEN
        RAISE EXCEPTION 'content site updated_at cannot move backwards' USING ERRCODE = '55000';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_content_site_identity
    BEFORE UPDATE ON content_site
    FOR EACH ROW EXECUTE FUNCTION content_guard_site_identity();
