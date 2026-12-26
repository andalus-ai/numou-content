-- M18: publication target insertion must pin the currently approved revision.
-- Existing publication targets are immutable and remain deliverable after later editorial changes.
CREATE FUNCTION guard_content_publication_target_revision()
RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE entry_status VARCHAR(32);
DECLARE entry_revision INTEGER;
BEGIN
    SELECT e.status, e.current_revision INTO entry_status, entry_revision
      FROM content_entry e
     WHERE tenant_id=NEW.tenant_id AND content_id=NEW.content_id
     FOR UPDATE;
    IF entry_status IS NULL THEN
        RAISE EXCEPTION 'publication target content entry does not exist';
    END IF;
    IF entry_status NOT IN ('APPROVED','PUBLISHED') THEN
        RAISE EXCEPTION 'publication requires approved or already published content';
    END IF;
    IF entry_revision IS DISTINCT FROM NEW.published_revision_number THEN
        RAISE EXCEPTION 'publication target must pin the current approved revision';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_content_publication_target_revision
    BEFORE INSERT ON content_publication_target
    FOR EACH ROW EXECUTE FUNCTION guard_content_publication_target_revision();
